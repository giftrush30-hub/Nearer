package com.nearer.app

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Bitmap
import java.util.concurrent.Executors

@Composable
internal fun ScannerColorScreen(onBack: () -> Unit, departmentId: String = "fashion") {
    val context = LocalContext.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    var palette by remember { mutableStateOf<ScannerColorPalette?>(null) }
    var status by remember { mutableStateOf("Choose a photo. NeaRer will find a small set of main colours on this phone.") }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null && !busy) {
            busy = true
            status = "Looking at the colours…"
            executor.execute {
                try {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                        ?: throw IllegalStateException("We could not open that photo.")
                    val sample = ScannerColorAnalyzer.sampleSizeFor(bounds.outWidth, bounds.outHeight)
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                        ?: throw IllegalStateException("We could not read that photo.")
                    val pixels = try {
                        val count = bitmap.width.toLong() * bitmap.height.toLong()
                        check(count in 1..250_000L) { "This photo is too large to scan safely. Please choose another photo." }
                        IntArray(count.toInt()).also {
                            bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                        }
                    } finally { bitmap.recycle() }
                    val result = ScannerColorAnalyzer.extractPalette(pixels)
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        palette = result
                        status = if (result.colors.isEmpty()) "No clear colours were found. Try another photo." else "Here are the main colours we found."
                        if (result.colors.isNotEmpty()) {
                            ScannerHistoryStore.record(
                                context,
                                departmentId,
                                "Photo colours sampled",
                                result.colors.joinToString(" · ") { "#%06X".format(it and 0xffffff) }
                            )
                        }
                        busy = false
                    }
                } catch (error: Exception) {
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        status = error.message ?: "We could not read that photo. Try another one."
                        busy = false
                    }
                }
            }
        }
    }
    DisposableEffect(Unit) { onDispose { executor.shutdownNow() } }
    Column(modifier = Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("COLOUR SCANNER", color = NeaRerPalette.Gold, fontSize = 11.sp)
        Text("Find colours in a photo", color = NeaRerPalette.TextPrimary, fontSize = 24.sp)
        Text("Choose a picture of clothing, paint, fabric, art or an object. We will show up to five common colours. Light and your camera can change how a colour looks.", color = NeaRerPalette.TextMuted, fontSize = 13.sp, lineHeight = 20.sp)
        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(status, color = NeaRerPalette.TextPrimary, fontSize = 14.sp)
                palette?.let { result ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        result.colors.forEach { value ->
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Surface(modifier = Modifier.fillMaxWidth().size(42.dp), color = Color(value), shape = RoundedCornerShape(9.dp)) {}
                                Text("#%06X".format(value and 0xffffff), color = NeaRerPalette.TextPrimary, fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
        }
        Button(onClick = { picker.launch("image/*") }, enabled = !busy, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) {
            Text(if (busy) "CHECKING PHOTO…" else "CHOOSE A PHOTO")
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("BACK TO SCANNERS") }
    }
}
