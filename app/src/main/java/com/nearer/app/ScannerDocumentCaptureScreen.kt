package com.nearer.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

@Composable
internal fun ScannerDocumentCaptureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraAllowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var status by remember { mutableStateOf("Place one page on a flat surface, then keep the whole page inside the frame.") }
    var busy by remember { mutableStateOf(false) }
    var savedPath by remember { mutableStateOf<String?>(null) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FIT_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val providerFuture = remember { ProcessCameraProvider.getInstance(context) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        cameraAllowed = it
        if (!it) status = "Camera permission was not given. You can allow it in Android settings and try again."
    }

    LaunchedEffect(cameraAllowed) {
        if (cameraAllowed) {
            providerFuture.addListener({
                try {
                    val provider = providerFuture.get()
                    val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
                    imageCapture = capture
                } catch (_: Exception) {
                    status = "The camera could not start on this phone. Please close other camera apps and try again."
                }
            }, ContextCompat.getMainExecutor(context))
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try { providerFuture.get().unbindAll() } catch (_: Exception) { }
            executor.shutdown()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("DOCUMENT SCANNER", color = NeaRerPalette.Gold, fontSize = 12.sp)
        Text("Turn a page into a PDF", color = NeaRerPalette.TextPrimary, fontSize = 24.sp)
        Text("Use good light. Keep the page flat and fit all four edges inside the view.", color = NeaRerPalette.TextMuted, fontSize = 13.sp)
        if (cameraAllowed) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                Surface(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    color = androidx.compose.ui.graphics.Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(2.dp, NeaRerPalette.Gold.copy(alpha = 0.85f))
                ) {}
            }
        } else {
            Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("NeaRer needs the camera to photograph your page.", color = NeaRerPalette.TextPrimary)
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text("ALLOW CAMERA")
                    }
                }
            }
        }
        Text(status, color = NeaRerPalette.TextMuted, fontSize = 12.sp)
        savedPath?.let {
            Text("Saved privately on this phone as a PDF.", color = NeaRerPalette.Mint, fontSize = 12.sp)
            Text(it.substringAfterLast('/'), color = NeaRerPalette.TextPrimary, fontSize = 11.sp)
        }
        Button(
            onClick = {
                val capture = imageCapture ?: return@Button
                busy = true
                status = "Taking the picture and making your PDF…"
                savedPath = null
                val folder = File(context.filesDir, "scanner/documents").apply { mkdirs() }
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val photo = File(folder, "page_$stamp.jpg")
                val pdf = File(folder, "document_$stamp.pdf")
                val options = ImageCapture.OutputFileOptions.Builder(photo).build()
                capture.takePicture(options, executor, object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                        try {
                            val bitmap = BitmapFactory.decodeFile(photo.absolutePath)
                                ?: throw IllegalStateException("The captured page could not be opened.")
                            val document = PdfDocument()
                            try {
                                val pageInfo = PdfDocument.PageInfo.Builder(bitmap.width.coerceAtLeast(1), bitmap.height.coerceAtLeast(1), 1).create()
                                val page = document.startPage(pageInfo)
                                page.canvas.drawBitmap(bitmap, 0f, 0f, null)
                                document.finishPage(page)
                                FileOutputStream(pdf).use { document.writeTo(it) }
                            } finally {
                                document.close()
                                bitmap.recycle()
                                photo.delete()
                            }
                            ContextCompat.getMainExecutor(context).execute {
                                savedPath = pdf.absolutePath
                                status = "Your one-page PDF is ready. It is saved inside NeaRer on this phone."
                                busy = false
                            }
                        } catch (error: Exception) {
                            photo.delete()
                            ContextCompat.getMainExecutor(context).execute {
                                status = "We could not make the PDF. Please try again with a clearer picture."
                                busy = false
                            }
                        }
                    }
                    override fun onError(exception: ImageCaptureException) {
                        ContextCompat.getMainExecutor(context).execute {
                            status = "The picture was not captured. Please try again."
                            busy = false
                        }
                    }
                })
            },
            enabled = cameraAllowed && imageCapture != null && !busy,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
        ) { Text(if (busy) "PLEASE WAIT…" else "CAPTURE PAGE AND SAVE PDF") }
        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
        ) { Text("BACK TO DOCUMENT SCANNER") }
    }
}
