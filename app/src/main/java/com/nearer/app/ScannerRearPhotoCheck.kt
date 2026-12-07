package com.nearer.app

import android.Manifest
import android.graphics.BitmapFactory
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

@Composable
internal fun ScannerRearPhotoCheck(onClose: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var purpose by remember { mutableStateOf(ScannerRearPhotoPurpose.SKIN) }
    var permitted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var capture by remember { mutableStateOf<ImageCapture?>(null) }
    var ready by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Choose what you want to photograph. The picture is not analysed.") }
    var pendingPhoto by remember { mutableStateOf<File?>(null) }
    var savingPhoto by remember { mutableStateOf(false) }
    var capturingPhoto by remember { mutableStateOf(false) }
    var savedItems by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var previewBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var previewFile by remember { mutableStateOf<File?>(null) }
    var selectedPreviewId by remember { mutableStateOf<String?>(null) }
    val mediaStore = remember(context) { ScannerHealthPrivateMediaStore(File(context.filesDir, "health-private-media")) }
    val executor: ExecutorService = remember { Executors.newSingleThreadExecutor() }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitted = it }
    LaunchedEffect(Unit) { savedItems = mediaStore.list(); if (!permitted) permissionLauncher.launch(Manifest.permission.CAMERA) }
    DisposableEffect(permitted, previewView, owner) {
        if (!permitted || previewView == null) onDispose { }
        else {
            val future = ProcessCameraProvider.getInstance(context)
            var provider: ProcessCameraProvider? = null
            var active = true
            val preview = Preview.Builder().build()
            val imageCapture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
            capture = imageCapture
            future.addListener({
                if (!active) return@addListener
                runCatching {
                    provider = future.get()
                    preview.setSurfaceProvider(previewView?.surfaceProvider)
                    provider!!.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
                    ready = true
                }.onFailure { message = "The rear camera could not start on this phone." }
            }, ContextCompat.getMainExecutor(context))
            onDispose {
                active = false
                runCatching { provider?.unbindAll() }
                capture = null
                ready = false
            }
        }
    }
    Dialog(onDismissRequest = { if (!savingPhoto && !capturingPhoto) onClose() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("GUIDED PHOTO CHECK", color = NeaRerPalette.Gold, fontSize = 11.sp)
            Text("Take a clear photo", color = NeaRerPalette.TextPrimary, fontSize = 23.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(ScannerRearPhotoPurpose.SKIN, ScannerRearPhotoPurpose.WOUND, ScannerRearPhotoPurpose.EYE, ScannerRearPhotoPurpose.MOUTH).forEach { item ->
                    Button(onClick = { if (!savingPhoto && !capturingPhoto) { purpose = item; pendingPhoto?.delete(); pendingPhoto = null; message = item.instruction } }, enabled = !savingPhoto && !capturingPhoto, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if (purpose == item) NeaRerPalette.Gold else NeaRerPalette.Panel, contentColor = if (purpose == item) NeaRerPalette.Midnight else NeaRerPalette.TextPrimary)) {
                        Text(item.title.substringBefore(" "), fontSize = 10.sp)
                    }
                }
            }
            Text(purpose.instruction, color = NeaRerPalette.TextMuted, fontSize = 12.sp)
            if (!permitted) {
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("ALLOW CAMERA") }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                AndroidView(factory = { PreviewView(it).also { v -> v.scaleType = PreviewView.ScaleType.FILL_CENTER; previewView = v } }, modifier = Modifier.fillMaxSize())
                Surface(color = NeaRerPalette.Midnight.copy(alpha = 0.65f), shape = RoundedCornerShape(12.dp)) {
                    Text("Keep the camera steady", color = NeaRerPalette.TextPrimary, modifier = Modifier.padding(12.dp))
                }
            }
            Text(message, color = NeaRerPalette.Mint, fontSize = 12.sp)
            pendingPhoto?.let {
                Text("A photo is ready. Save it encrypted on this phone, or discard it.", color = NeaRerPalette.TextPrimary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val photo = it
                        val kind = purpose.name.lowercase()
                        savingPhoto = true
                        message = "Encrypting your photo privately on this phone…"
                        executor.execute {
                            val id = mediaStore.save(photo, kind)
                            photo.delete()
                            ContextCompat.getMainExecutor(context).execute {
                                if (pendingPhoto == photo) pendingPhoto = null
                                savedItems = mediaStore.list()
                                savingPhoto = false
                                message = if (id != null) "Photo saved encrypted on this phone. It has not been analysed." else "Could not save the photo. It was discarded."
                            }
                        }
                    }, enabled = !savingPhoto, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text(if (savingPhoto) "SAVING…" else "SAVE PRIVATELY") }
                    Button(onClick = { if (!savingPhoto) { it.delete(); pendingPhoto = null; message = "Photo discarded." } }, enabled = !savingPhoto, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("DISCARD") }
                }
            } ?: Button(onClick = {
                val useCase = capture ?: return@Button
                val file = File(context.cacheDir, "health-photo-${System.nanoTime()}.jpg")
                capturingPhoto = true
                useCase.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), executor, object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                        Handler(Looper.getMainLooper()).post { capturingPhoto = false; pendingPhoto = file; message = "Photo captured. Choose Save Privately or Discard." }
                    }
                    override fun onError(exception: ImageCaptureException) {
                        file.delete(); Handler(Looper.getMainLooper()).post { capturingPhoto = false; message = "Photo capture failed. Try again in better light." }
                    }
                })
            }, enabled = ready && !capturingPhoto && !savingPhoto, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text(if (capturingPhoto) "TAKING PHOTO…" else "TAKE PHOTO") }
            if (savedItems.isNotEmpty()) {
                Text("PRIVATE PHOTOS SAVED ON THIS PHONE", color = NeaRerPalette.Gold, fontSize = 10.sp)
                savedItems.forEach { item ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(item.second.replaceFirstChar { it.uppercase() }, color = NeaRerPalette.TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Button(onClick = {
                            selectedPreviewId = item.first
                            previewBitmap = null
                            previewFile?.delete()
                            previewFile = null
                            message = "Opening your encrypted photo privately…"
                            executor.execute {
                                val decrypted = mediaStore.decryptToCache(item.first, context.cacheDir)
                                val bitmap = decrypted?.let { file ->
                                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                                    var sample = 1
                                    while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
                                    BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                                }
                                ContextCompat.getMainExecutor(context).execute {
                                    if (selectedPreviewId == item.first && bitmap != null) {
                                        previewFile = decrypted
                                        previewBitmap = bitmap
                                        message = "This photo is decrypted only for this private preview."
                                    } else {
                                        decrypted?.delete()
                                        bitmap?.recycle()
                                        if (selectedPreviewId == item.first) message = "We could not open this saved photo. Its private key may be unavailable or the file may be damaged."
                                    }
                                }
                            }
                        }, colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("VIEW") }
                        Button(onClick = {
                            if (selectedPreviewId == item.first) {
                                            previewBitmap = null
                                previewFile?.delete()
                                previewFile = null
                                selectedPreviewId = null
                            }
                            mediaStore.delete(item.first)
                            savedItems = mediaStore.list()
                        }, colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("DELETE") }
                    }
                }
            }
            previewBitmap?.let { bitmap ->
                DisposableEffect(bitmap) { onDispose { if (!bitmap.isRecycled) bitmap.recycle() } }
                Text("PRIVATE PHOTO PREVIEW", color = NeaRerPalette.Gold, fontSize = 10.sp)
                Image(bitmap = bitmap.asImageBitmap(), contentDescription = "Privately saved health photo", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(190.dp))
                Button(onClick = {
                    previewBitmap?.recycle()
                    previewBitmap = null
                    previewFile?.delete()
                    previewFile = null
                    selectedPreviewId = null
                    message = "Private photo preview closed."
                }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("CLOSE PHOTO PREVIEW") }
            }
            Text("These photos are private observations only. NeaRer does not diagnose skin, wounds, eye or mouth conditions from them.", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
            Spacer(Modifier.weight(0.1f))
            Button(onClick = onClose, enabled = !savingPhoto && !capturingPhoto, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("CLOSE") }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            executor.shutdown()
            selectedPreviewId = null
            previewFile?.delete()
        }
    }
    DisposableEffect(pendingPhoto) { onDispose { pendingPhoto?.delete() } }
}
