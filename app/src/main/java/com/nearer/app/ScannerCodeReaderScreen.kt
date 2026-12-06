package com.nearer.app

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.pm.PackageManager
import android.speech.tts.TextToSpeech
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.atomic.AtomicBoolean

@Composable
internal fun ScannerCodeReaderScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraAllowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var result by remember { mutableStateOf<ScannerCodeResult?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    val resultFound = remember { AtomicBoolean(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val cameraState = remember { mutableStateOf<Camera?>(null) }
    val speechEngine = remember { AtomicReference<TextToSpeech?>(null) }
    var offlineVoiceReady by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val tts = speechEngine.get()
                val voices = tts?.voices.orEmpty()
                val language = Locale.getDefault().language
                val offlineVoice = voices.firstOrNull {
                    !it.isNetworkConnectionRequired && it.locale.language == language
                } ?: voices.firstOrNull { !it.isNetworkConnectionRequired }
                if (tts != null && offlineVoice != null) {
                    tts.voice = offlineVoice
                    tts.setSpeechRate(0.94f)
                    offlineVoiceReady = true
                }
            }
        }
        speechEngine.set(engine)
        onDispose {
            speechEngine.getAndSet(null)?.let {
                it.stop()
                it.shutdown()
            }
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { cameraAllowed = it }

    LaunchedEffect(cameraAllowed) {
        if (cameraAllowed) {
            cameraProviderFuture.addListener({
                val provider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(executor) { image ->
                    try {
                        if (!resultFound.get()) {
                            val decoded = decodeFrame(image)
                            if (decoded != null && resultFound.compareAndSet(false, true)) {
                                mainHandler.post {
                                    result = decoded
                                    ScannerHistoryStore.record(context, "objects", "QR code scanned", decoded.format.replace('_', ' '))
                                }
                            }
                        }
                    } finally {
                        image.close()
                    }
                }
                try {
                    provider.unbindAll()
                    cameraState.value = provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                } catch (_: Exception) {
                    mainHandler.post { cameraAllowed = false }
                }
            }, ContextCompat.getMainExecutor(context))
        }
    }

    androidx.compose.runtime.LaunchedEffect(result, offlineVoiceReady) {
        if (result != null && offlineVoiceReady) {
            speechEngine.get()?.speak(
                "I found your code. You can read it on the screen or copy the result.",
                TextToSpeech.QUEUE_FLUSH,
                null,
                "scanner-result"
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try { cameraProviderFuture.get().unbindAll() } catch (_: Exception) { }
            executor.shutdown()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("CODE SCANNER", color = NeaRerPalette.Gold, modifier = Modifier.weight(1f), fontSize = 12.sp)
            Text("WORKS OFFLINE", color = NeaRerPalette.Mint, fontSize = 10.sp)
        }
        Text("Point at a code", color = NeaRerPalette.TextPrimary, fontSize = 25.sp)
        Text(
            "Keep the whole QR code or barcode inside the camera view. NeaRer will read it for you.",
            color = NeaRerPalette.TextMuted,
            fontSize = 13.sp
        )
        Button(
            onClick = {
                speechEngine.get()?.speak(
                    "Hello. I am NeaRer Scanner. Point your camera at a QR code or barcode. Keep the code inside the gold corners and hold your phone steady. I will tell you when I find it.",
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "scanner-guidance"
                )
            },
            enabled = offlineVoiceReady,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
        ) {
            Text(if (offlineVoiceReady) "HEAR THE INSTRUCTIONS" else "OFFLINE VOICE NOT AVAILABLE")
        }

        if (!cameraAllowed) {
            Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(18.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("NeaRer needs to use your camera to read a code.", color = NeaRerPalette.TextPrimary)
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                    ) { Text("ALLOW CAMERA") }
                }
            }
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )
                Canvas(modifier = Modifier.align(Alignment.Center).size(230.dp)) {
                    val line = 4.dp.toPx()
                    val arm = size.minDimension * 0.18f
                    val edge = NeaRerPalette.Gold
                    drawLine(edge, Offset(0f, 0f), Offset(arm, 0f), line)
                    drawLine(edge, Offset(0f, 0f), Offset(0f, arm), line)
                    drawLine(edge, Offset(size.width, 0f), Offset(size.width - arm, 0f), line)
                    drawLine(edge, Offset(size.width, 0f), Offset(size.width, arm), line)
                    drawLine(edge, Offset(0f, size.height), Offset(arm, size.height), line)
                    drawLine(edge, Offset(0f, size.height), Offset(0f, size.height - arm), line)
                    drawLine(edge, Offset(size.width, size.height), Offset(size.width - arm, size.height), line)
                    drawLine(edge, Offset(size.width, size.height), Offset(size.width, size.height - arm), line)
                }
                if (result == null) {
                    Text(
                        "Looking for a code…",
                        color = Color.White,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        torchOn = !torchOn
                        cameraState.value?.cameraControl?.enableTorch(torchOn)
                    },
                    enabled = cameraState.value?.cameraInfo?.hasFlashUnit() == true,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
                ) {
                    Text(
                        when {
                            torchOn -> "TURN LIGHT OFF"
                            cameraState.value?.cameraInfo?.hasFlashUnit() == true -> "TURN LIGHT ON"
                            else -> "NO FLASH AVAILABLE"
                        }
                    )
                }
                Button(
                    onClick = {
                        result = null
                        resultFound.set(false)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                ) { Text("SCAN AGAIN") }
            }
        }

        result?.let { found ->
            Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("CODE FOUND", color = NeaRerPalette.Mint, fontSize = 11.sp)
                    Text(found.format.replace('_', ' '), color = NeaRerPalette.Gold, fontSize = 12.sp)
                    Text(found.text, color = NeaRerPalette.TextPrimary, fontSize = 14.sp)
                    Button(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Scanned code", found.text))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                    ) { Text("COPY RESULT") }
                }
            }
        }
        Spacer(Modifier.size(2.dp))
        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
        ) { Text("BACK TO OBJECT SCANNER") }
    }
}

private fun decodeFrame(image: ImageProxy): ScannerCodeResult? {
    val plane = image.planes.firstOrNull() ?: return null
    val buffer = plane.buffer
    val start = buffer.position()
    val width = image.width
    val height = image.height
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    val pixels = ByteArray(width * height)
    for (row in 0 until height) {
        for (column in 0 until width) {
            val index = start + row * rowStride + column * pixelStride
            if (index < buffer.limit()) {
                pixels[row * width + column] = buffer.get(index)
            }
        }
    }
    return ScannerCodeDecoder.decodeLuminance(pixels, width, height)
}
