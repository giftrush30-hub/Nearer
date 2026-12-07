package com.nearer.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private fun ScannerActionState.toGuidanceText(): String = when (this) {
    ScannerActionState.READY -> "Good — that action is visible"
    ScannerActionState.KEEP_GOING -> "Almost there — follow the instruction gently"
    ScannerActionState.NOT_DETECTED -> "Action not detected yet"
    ScannerActionState.NEEDS_CLEARER_VIEW -> "Move into steady light and face the camera"
}

private data class HealthCameraPrompt(val title: String, val instruction: String, val captureLabel: String)

private val healthCameraPrompts = listOf(
    HealthCameraPrompt("Look straight ahead", "Sit comfortably. Keep your whole face inside the guide and look gently towards the camera.", "CAPTURE FACE"),
    HealthCameraPrompt("Turn your head slowly", "Turn a little to your left, return to the middle, then turn a little to your right. Stop if you feel uncomfortable.", "CAPTURE POSITION"),
    HealthCameraPrompt("Smile gently", "Show a natural smile, without forcing your face.", "CAPTURE SMILE"),
    HealthCameraPrompt("Raise your eyebrows", "Lift your eyebrows gently, then relax your face.", "CAPTURE EXPRESSION"),
    HealthCameraPrompt("Close and open your eyes", "Close both eyes gently, then open them normally. Do not press on your eyes.", "CAPTURE EYES"),
    HealthCameraPrompt("Open your mouth", "Open your mouth comfortably so you can see your tongue and the inside of your mouth.", "CAPTURE MOUTH")
)

/**
 * Guided camera capture and face-framing feedback only.
 * Temporary captures are deleted immediately. No medical inference or health record is created.
 */
@Composable
internal fun ScannerHealthCameraFlow(onClose: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var permissionDenied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        permissionDenied = !granted
    }
    var promptIndex by remember { mutableIntStateOf(0) }
    val currentPromptIndex by rememberUpdatedState(promptIndex)
    var cameraReady by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var liveGuidance by remember { mutableStateOf("Position your face in the camera view.") }
    var captureBusy by remember { mutableStateOf(false) }
    var capturedCount by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var summarySaved by remember { mutableStateOf(false) }
    val healthRecordStore = remember(context) { ScannerHealthRecordStore(File(context.filesDir, "health-records")) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    val executor: ExecutorService = remember { Executors.newSingleThreadExecutor() }

    LaunchedEffect(Unit) {
        context.cacheDir.listFiles()?.filter { it.name.startsWith("health-check-") }?.forEach { it.delete() }
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    DisposableEffect(hasPermission, previewView, lifecycleOwner, finished) {
        if (!hasPermission || previewView == null || finished) {
            onDispose { }
        } else {
            val providerFuture = ProcessCameraProvider.getInstance(context)
            var provider: ProcessCameraProvider? = null
            var effectActive = true
            val previewUseCase = Preview.Builder().build()
            val captureUseCase = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
            val analysisUseCase = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            val detectorOptions = FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
                .build()
            val detector = FaceDetection.getClient(detectorOptions)

            analysisUseCase.setAnalyzer(executor) { frame ->
                val mediaImage = frame.image
                if (mediaImage == null) {
                    frame.close()
                } else {
                    detector.process(InputImage.fromMediaImage(mediaImage, frame.imageInfo.rotationDegrees))
                        .addOnSuccessListener { faces ->
                            val face = faces.singleOrNull()
                            val signals = face?.let {
                                ScannerFaceSignals(
                                    yawDegrees = it.headEulerAngleY,
                                    smileProbability = it.smilingProbability,
                                    leftEyeOpenProbability = it.leftEyeOpenProbability,
                                    rightEyeOpenProbability = it.rightEyeOpenProbability,
                                    mouthOpen = ScannerFaceMouthCheck.isOpen(
                                        it.getContour(FaceContour.UPPER_LIP_TOP)?.points?.map { point -> ScannerFacePoint(point.x, point.y) },
                                        it.getContour(FaceContour.LOWER_LIP_BOTTOM)?.points?.map { point -> ScannerFacePoint(point.x, point.y) },
                                        it.boundingBox.height().toFloat()
                                    )
                                )
                            }
                            val guidance = when {
                                faces.size != 1 -> ScannerFaceGuidance.message(faceCount = faces.size)
                                currentPromptIndex == 0 -> ScannerFaceActionCheck.evaluate(ScannerFaceAction.LOOK_FORWARD, signals).toGuidanceText()
                                currentPromptIndex == 1 -> if (kotlin.math.abs(face?.headEulerAngleY ?: 0f) >= 18f) "Head turn seen · return gently to centre" else "Turn your head a little to either side"
                                currentPromptIndex == 2 -> ScannerFaceActionCheck.evaluate(ScannerFaceAction.SMILE, signals).toGuidanceText()
                                currentPromptIndex == 4 -> {
                                    val left = face?.leftEyeOpenProbability
                                    val right = face?.rightEyeOpenProbability
                                    if (left != null && right != null && left < 0.25f && right < 0.25f) "Eyes closed — now open them gently"
                                    else ScannerFaceActionCheck.evaluate(ScannerFaceAction.OPEN_EYES, signals).toGuidanceText()
                                }
                                currentPromptIndex == 5 -> ScannerFaceActionCheck.evaluate(ScannerFaceAction.OPEN_MOUTH, signals).toGuidanceText()
                                else -> ScannerFaceGuidance.message(
                                    faceCount = faces.size,
                                    headYawDegrees = face?.headEulerAngleY ?: 0f,
                                    leftEyeOpenProbability = face?.leftEyeOpenProbability,
                                    rightEyeOpenProbability = face?.rightEyeOpenProbability
                                )
                            }
                            Handler(Looper.getMainLooper()).post { liveGuidance = guidance }
                        }
                        .addOnFailureListener {
                            Handler(Looper.getMainLooper()).post { liveGuidance = "Keep your face in view and try steady lighting" }
                        }
                        .addOnCompleteListener { frame.close() }
                }
            }
            imageCapture = captureUseCase
            providerFuture.addListener({
                if (!effectActive) return@addListener
                try {
                    provider = providerFuture.get()
                    previewUseCase.setSurfaceProvider(previewView?.surfaceProvider)
                    provider?.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_FRONT_CAMERA,
                        previewUseCase,
                        captureUseCase,
                        analysisUseCase
                    )
                    cameraReady = true
                    cameraError = null
                } catch (_: Exception) {
                    cameraReady = false
                    cameraError = "The front camera could not start on this phone. Close this check and try again."
                }
            }, ContextCompat.getMainExecutor(context))

            onDispose {
                effectActive = false
                try {
                    provider?.unbind(previewUseCase, captureUseCase, analysisUseCase)
                } catch (_: Exception) { }
                analysisUseCase.clearAnalyzer()
                detector.close()
                cameraReady = false
                imageCapture = null
            }
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text("GUIDED HEALTH CAMERA", color = NeaRerPalette.Gold, fontSize = 11.sp)
                    Text("A step at a time", color = NeaRerPalette.TextPrimary, fontSize = 23.sp)
                }
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
                ) { Text("CLOSE") }
            }

            if (!hasPermission) {
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Camera permission", color = NeaRerPalette.TextPrimary, fontSize = 18.sp)
                        Text("NeaRer needs camera access only while this guided examination is open. Nothing is uploaded.", color = NeaRerPalette.TextMuted, fontSize = 13.sp)
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                        ) { Text("ALLOW CAMERA") }
                        if (permissionDenied) Text("Camera permission was not granted. You can still use the other guided checks.", color = NeaRerPalette.TextMuted, fontSize = 12.sp)
                    }
                }
            } else if (finished) {
                Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Guided capture complete", color = NeaRerPalette.Gold, fontSize = 19.sp)
                        Text("$capturedCount guided captures were completed. Temporary camera files were deleted after capture.", color = NeaRerPalette.TextPrimary, fontSize = 14.sp)
                        Text("NeaRer has not analysed these images for illness. No diagnosis or medical measurement was made. You may save a simple note that records which guided steps you completed; no face images are included.", color = NeaRerPalette.TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
                        Button(
                            onClick = {
                                summarySaved = healthRecordStore.save(ScannerHealthRecord(
                                    examination = "Guided face movement self-check",
                                    notes = "$capturedCount of ${healthCameraPrompts.size} guided steps captured",
                                    observations = "Guidance and capture only. Temporary images were deleted. No disease analysis or diagnosis was performed."
                                ))
                            },
                            enabled = !summarySaved,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
                        ) { Text(if (summarySaved) "SESSION NOTE SAVED PRIVATELY" else "SAVE SESSION NOTE PRIVATELY") }
                        Button(
                            onClick = { promptIndex = 0; capturedCount = 0; summarySaved = false; finished = false },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                        ) { Text("START AGAIN") }
                    }
                }
            } else {
                val prompt = healthCameraPrompts[promptIndex]
                Text("STEP ${promptIndex + 1} OF ${healthCameraPrompts.size}", color = NeaRerPalette.Gold, fontSize = 11.sp)
                Text(prompt.title, color = NeaRerPalette.TextPrimary, fontSize = 20.sp)
                Text(prompt.instruction, color = NeaRerPalette.TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    AndroidView(
                        factory = { viewContext ->
                            PreviewView(viewContext).also {
                                it.scaleType = PreviewView.ScaleType.FILL_CENTER
                                previewView = it
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawOval(
                            color = NeaRerPalette.Gold,
                            topLeft = Offset(size.width * 0.20f, size.height * 0.07f),
                            size = Size(size.width * 0.60f, size.height * 0.82f),
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                    Surface(color = NeaRerPalette.Midnight.copy(alpha = 0.35f), shape = RoundedCornerShape(28.dp)) {
                        Text("Keep your face comfortably in view", color = NeaRerPalette.TextPrimary, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp), fontSize = 12.sp)
                    }
                }
                Text(
                    if (cameraReady) "$liveGuidance · $capturedCount of ${healthCameraPrompts.size} steps captured"
                    else cameraError ?: "Starting camera…",
                    color = if (cameraReady) NeaRerPalette.Mint else NeaRerPalette.TextMuted,
                    fontSize = 12.sp
                )
                Button(
                    onClick = {
                        val capture = imageCapture ?: return@Button
                        captureBusy = true
                        val temporaryFile = File(context.cacheDir, "health-check-${System.nanoTime()}.jpg")
                        val output = ImageCapture.OutputFileOptions.Builder(temporaryFile).build()
                        capture.takePicture(output, executor, object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                                temporaryFile.delete()
                                Handler(Looper.getMainLooper()).post {
                                    captureBusy = false
                                    capturedCount += 1
                                    if (promptIndex == healthCameraPrompts.lastIndex) finished = true else promptIndex += 1
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                temporaryFile.delete()
                                Handler(Looper.getMainLooper()).post {
                                    captureBusy = false
                                    cameraError = "We couldn't capture a clear image. Please try again in steady light."
                                }
                            }
                        })
                    },
                    enabled = cameraReady && !captureBusy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                ) { Text(if (captureBusy) "CAPTURING…" else prompt.captureLabel) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { if (!captureBusy) { if (promptIndex > 0) promptIndex -= 1 else onClose() } },
                        enabled = !captureBusy,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
                    ) { Text("BACK") }
                    Button(
                        onClick = { if (!captureBusy) { if (promptIndex < healthCameraPrompts.lastIndex) promptIndex += 1 else finished = true } },
                        enabled = !captureBusy,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
                    ) { Text("SKIP STEP") }
                }
            }
            Spacer(Modifier.height(2.dp))
            Text("This is a guided camera experience, not a diagnosis. Stop if any movement feels uncomfortable.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
        }
    }

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }
}
