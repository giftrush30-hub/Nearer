package com.nearer.app

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@Composable
internal fun ScannerDocumentCaptureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraAllowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var status by remember { mutableStateOf("Place the page on a flat surface. Fit all four edges inside the frame.") }
    var busy by remember { mutableStateOf(false) }
    var selectedExportPath by remember { mutableStateOf<String?>(null) }
    val savedDocuments = remember { mutableStateListOf<File>() }
    val documentFolder = remember { File(context.filesDir, "scanner/documents") }
    val pages = remember { mutableStateListOf<File>() }
    var selectedPageIndex by remember { mutableIntStateOf(-1) }
    var showCropEditor by remember { mutableStateOf(false) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FIT_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val providerFuture = remember { ProcessCameraProvider.getInstance(context) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { destination: Uri? ->
        val sourcePath = selectedExportPath
        if (destination != null && sourcePath != null) {
            busy = true
            status = "Copying your PDF to the folder you chose…"
            executor.execute {
                try {
                    File(sourcePath).inputStream().use { input ->
                        context.contentResolver.openOutputStream(destination)?.use { output -> input.copyTo(output) }
                            ?: throw IllegalStateException("The selected folder could not be opened.")
                    }
                    ContextCompat.getMainExecutor(context).execute {
                        status = "Your PDF has been copied to the place you chose."
                        busy = false
                    }
                } catch (_: Exception) {
                    ContextCompat.getMainExecutor(context).execute {
                        status = "We could not copy the PDF. Please choose another folder and try again."
                        busy = false
                    }
                }
            }
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        cameraAllowed = it
        if (!it) status = "Camera permission was not given. You can allow it in Android settings and try again."
    }

    LaunchedEffect(Unit) {
        savedDocuments.clear()
        savedDocuments.addAll(ScannerDocumentLibrary.listDocuments(documentFolder))
    }

    DisposableEffect(cameraAllowed, lifecycleOwner) {
        if (!cameraAllowed) {
            imageCapture = null
            onDispose { }
        } else {
            var active = true
            providerFuture.addListener({
                if (!active) return@addListener
                try {
                    val provider = providerFuture.get()
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
                    if (active) imageCapture = capture
                } catch (_: Exception) {
                    if (active) status = "The camera could not start. Close other camera apps and try again."
                }
            }, ContextCompat.getMainExecutor(context))
            onDispose {
                active = false
                imageCapture = null
                if (providerFuture.isDone) runCatching { providerFuture.get().unbindAll() }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try { providerFuture.get().unbindAll() } catch (_: Exception) { }
            val temporaryPages = pages.toList()
            executor.shutdown()
            Thread({
                try {
                    executor.awaitTermination(Long.MAX_VALUE, TimeUnit.NANOSECONDS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
                temporaryPages.forEach { it.delete() }
            }, "nearer-scanner-page-cleanup").start()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(14.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("DOCUMENT SCANNER", color = NeaRerPalette.Gold, fontSize = 12.sp)
        Text("Scan a whole document", color = NeaRerPalette.TextPrimary, fontSize = 24.sp)
        Text("Add pages one by one. When you finish, NeaRer will put them together in one PDF.", color = NeaRerPalette.TextMuted, fontSize = 13.sp)
        if (cameraAllowed) {
            Box(modifier = Modifier.height(300.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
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
                    Text("NeaRer needs the camera to photograph your pages.", color = NeaRerPalette.TextPrimary)
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text("ALLOW CAMERA")
                    }
                }
            }
        }
        Text("Pages added: ${pages.size}", color = NeaRerPalette.Gold, fontSize = 13.sp)
        if (pages.isNotEmpty()) {
            Text("Tap a page preview to choose which page to edit or move.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                pages.forEachIndexed { index, page ->
                    ScannerDocumentPageThumbnail(
                        file = page,
                        pageNumber = index + 1,
                        selected = selectedPageIndex == index,
                        onClick = { selectedPageIndex = index }
                    )
                }
            }
        }
        Text(status, color = NeaRerPalette.TextMuted, fontSize = 12.sp)
        Button(
            onClick = {
                val capture = imageCapture ?: return@Button
                busy = true
                status = "Taking page ${pages.size + 1}…"
                selectedExportPath = null
                val folder = File(context.filesDir, "scanner/documents").apply { mkdirs() }
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
                val photo = File(folder, "page_$stamp.jpg")
                val options = ImageCapture.OutputFileOptions.Builder(photo).build()
                capture.takePicture(options, executor, object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                        ContextCompat.getMainExecutor(context).execute {
                            pages.add(photo)
                            selectedPageIndex = pages.lastIndex
                            status = "Page ${pages.size} added. You can choose and rearrange pages before saving."
                            busy = false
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
        ) { Text(if (busy) "PLEASE WAIT…" else "ADD THIS PAGE") }

        Button(
            onClick = {
                if (pages.isEmpty()) {
                    status = "Add at least one page before saving."
                    return@Button
                }
                busy = true
                status = "Putting ${pages.size} page(s) into one PDF…"
                val folder = File(context.filesDir, "scanner/documents").apply { mkdirs() }
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
                val pdf = File(folder, "document_$stamp.pdf")
                val pageFiles = pages.toList()
                executor.execute {
                    try {
                        ScannerPdfWriter.writeImageFiles(pageFiles, pdf)
                        pageFiles.forEach { it.delete() }
                        ContextCompat.getMainExecutor(context).execute {
                            pages.clear()
                            selectedPageIndex = -1
                            savedDocuments.removeAll { it.absolutePath == pdf.absolutePath }
                            savedDocuments.add(0, pdf)
                            ScannerHistoryStore.record(context, "documents", "PDF created", "${pageFiles.size} page(s)")
                            status = "Done. Your ${pageFiles.size}-page PDF is ready and saved privately on this phone."
                            busy = false
                        }
                    } catch (_: Exception) {
                        ContextCompat.getMainExecutor(context).execute {
                            status = "We could not make the PDF. Your pages are still here. Please try again."
                            busy = false
                        }
                        pdf.delete()
                    }
                }
            },
            enabled = pages.isNotEmpty() && !busy,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Mint, contentColor = NeaRerPalette.Midnight)
        ) { Text("SAVE ALL PAGES AS ONE PDF") }


        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("MY SCANNED DOCUMENTS", color = NeaRerPalette.Gold, fontSize = 13.sp)
                Text("PDFs stay in this app until you export or delete them.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                if (savedDocuments.isEmpty()) {
                    Text("Your saved PDFs will appear here.", color = NeaRerPalette.TextMuted, fontSize = 12.sp)
                } else {
                    savedDocuments.forEach { document ->
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(document.nameWithoutExtension, color = NeaRerPalette.TextPrimary, fontSize = 13.sp)
                            Text(ScannerDocumentLibrary.describeSize(document.length()), color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Button(
                                    onClick = {
                                        selectedExportPath = document.absolutePath
                                        exportLauncher.launch(document.name)
                                    },
                                    enabled = !busy && document.isFile,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
                                ) { Text("EXPORT") }
                                Button(
                                    onClick = {
                                        if (ScannerDocumentLibrary.deleteDocument(document)) {
                                            savedDocuments.remove(document)
                                            status = "Document deleted from this phone."
                                        } else {
                                            status = "We could not delete that document. Please try again."
                                        }
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Midnight, contentColor = NeaRerPalette.TextPrimary)
                                ) { Text("DELETE") }
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = { showCropEditor = true },
            enabled = selectedPageIndex in pages.indices && !busy,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
        ) { Text("TRIM SELECTED PAGE EDGES") }

        Button(
            onClick = {
                val page = pages.getOrNull(selectedPageIndex) ?: return@Button
                val pageNumber = selectedPageIndex + 1
                busy = true
                status = "Finding the page edges and straightening page $pageNumber…"
                executor.execute {
                    val result = runCatching { ScannerDocumentPerspective.straighten(page) }
                    ContextCompat.getMainExecutor(context).execute {
                        status = if (result.isSuccess) {
                            "Page $pageNumber straightened. Please review the corners and text before making your PDF."
                        } else {
                            result.exceptionOrNull()?.message ?: "We could not find the page edges. The original page is unchanged."
                        }
                        busy = false
                    }
                }
            },
            enabled = selectedPageIndex in pages.indices && !busy,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)
        ) { Text("AUTO-FIND EDGES AND STRAIGHTEN") }

        Button(
            onClick = {
                val page = pages.getOrNull(selectedPageIndex) ?: return@Button
                val pageNumber = selectedPageIndex + 1
                busy = true
                status = "Improving text on page $pageNumber…"
                executor.execute {
                    try {
                        ScannerDocumentCleanup.improveTextContrast(page)
                        ContextCompat.getMainExecutor(context).execute {
                            status = "Text contrast improved on page $pageNumber. Review it before saving."
                            busy = false
                        }
                    } catch (_: Exception) {
                        ContextCompat.getMainExecutor(context).execute {
                            status = "We could not improve this page. The original page has been kept."
                            busy = false
                        }
                    }
                }
            },
            enabled = selectedPageIndex in pages.indices && !busy,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
        ) { Text("IMPROVE TEXT CONTRAST") }

        Button(
            onClick = {
                val page = pages.getOrNull(selectedPageIndex) ?: return@Button
                val pageNumber = selectedPageIndex + 1
                busy = true
                status = "Turning page $pageNumber…"
                executor.execute {
                    try {
                        ScannerPdfWriter.rotateImageFile(page)
                        ContextCompat.getMainExecutor(context).execute {
                            status = "Page $pageNumber turned. It will appear this way in your PDF."
                            busy = false
                        }
                    } catch (_: Exception) {
                        ContextCompat.getMainExecutor(context).execute {
                            status = "We could not turn that page. It has been left unchanged."
                            busy = false
                        }
                    }
                }
            },
            enabled = selectedPageIndex in pages.indices && !busy,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
        ) { Text("ROTATE SELECTED PAGE") }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val index = selectedPageIndex
                    if (index > 0 && index < pages.size) {
                        selectedPageIndex = ScannerPageOrder.moveEarlier(pages, index)
                        status = "Page ${selectedPageIndex + 1} moved earlier."
                    }
                },
                enabled = selectedPageIndex > 0 && selectedPageIndex < pages.size && !busy,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
            ) { Text("MOVE EARLIER") }
            Button(
                onClick = {
                    val index = selectedPageIndex
                    if (index >= 0 && index < pages.lastIndex) {
                        selectedPageIndex = ScannerPageOrder.moveLater(pages, index)
                        status = "Page ${selectedPageIndex + 1} moved later."
                    }
                },
                enabled = selectedPageIndex >= 0 && selectedPageIndex < pages.lastIndex && !busy,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
            ) { Text("MOVE LATER") }
        }

        Button(
            onClick = {
                val index = selectedPageIndex
                val page = pages.getOrNull(index)
                if (page != null) {
                    page.delete()
                    pages.removeAt(index)
                    selectedPageIndex = when {
                        pages.isEmpty() -> -1
                        index >= pages.size -> pages.lastIndex
                        else -> index
                    }
                    status = "Page removed. You have ${pages.size} page(s) left."
                }
            },
            enabled = selectedPageIndex in pages.indices && !busy,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
        ) { Text("REMOVE SELECTED PAGE") }

        Button(
            onClick = onBack,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)
        ) { Text("BACK TO DOCUMENT SCANNER") }
    }

    val cropPage = pages.getOrNull(selectedPageIndex)
    if (showCropEditor && cropPage != null) {
        ScannerDocumentCropDialog(
            page = cropPage,
            onDismiss = { showCropEditor = false },
            onApply = { error ->
                showCropEditor = false
                status = error ?: "Page edges trimmed. The updated page will appear in your PDF."
            }
        )
    }
}
