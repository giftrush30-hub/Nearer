package com.nearer.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

@Composable
internal fun StudioPhotoEditorScreen(uri: Uri, title: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var source by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var brightness by remember(uri) { mutableStateOf(0f) }
    var contrast by remember(uri) { mutableStateOf(1f) }
    var saturation by remember(uri) { mutableStateOf(1f) }
    var warmth by remember(uri) { mutableStateOf(0f) }
    var rotation by remember(uri) { mutableStateOf(0) }
    var message by remember { mutableStateOf("Your original photo is kept unchanged.") }
    var exported by remember { mutableStateOf<File?>(null) }
    var exporting by remember { mutableStateOf(false) }
    val saveCopyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { destination ->
        val editedFile = exported
        if (destination != null && editedFile != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        val output = context.contentResolver.openOutputStream(destination)
                            ?: error("The selected save location is unavailable.")
                        editedFile.inputStream().use { input -> output.use { input.copyTo(it) } }
                    }.isSuccess
                }
                message = if (saved) "A copy of your edited photo was saved to the location you chose."
                    else "Could not save the photo there. Choose another folder and try again."
            }
        }
    }

    LaunchedEffect(uri) {
        source = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / sample > 1800 || bounds.outHeight / sample > 1800) sample *= 2
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sample.coerceAtLeast(1)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            }.getOrNull()
        }
        if (source == null) message = "This image could not be opened. Try another photo format."
    }

    val previewMatrix = photoColourMatrix(brightness, contrast, saturation, warmth)

    Column(Modifier.fillMaxSize().background(Midnight).padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("‹  Studio", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
            Text("Photo Studio", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Text(title, color = White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2)
        Text("Make it look the way you imagined.", color = White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text("Try a quick look, then adjust the light and colours. Your original photo is never changed.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (source != null) {
                androidx.compose.foundation.Image(
                    bitmap = source!!.asImageBitmap(),
                    contentDescription = "Photo preview",
                    modifier = Modifier.fillMaxSize().padding(8.dp).graphicsLayer { rotationZ = rotation.toFloat() },
                    colorFilter = ColorFilter.colorMatrix(ColorMatrix(previewMatrix))
                )
            } else {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text("Preparing photo…", color = Mint, fontWeight = FontWeight.Bold)
                    Text(message, color = Muted, fontSize = 11.sp)
                }
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(15.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Choose a starting look", color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Start with a look you like, then make small changes below. Your original photo stays safe; saving creates a separate copy.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Button(onClick = { brightness = 0f; contrast = 1f; saturation = 1f; warmth = 0f; rotation = 0; exported = null },
                        modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)) { Text("Original", fontSize = 10.sp) }
                    Button(onClick = { brightness = 16f; contrast = 1.08f; saturation = 1.08f; warmth = 0f; exported = null },
                        modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) { Text("Bright", fontSize = 10.sp) }
                    Button(onClick = { brightness = 4f; contrast = 1.04f; saturation = 1.12f; warmth = 20f; exported = null },
                        modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) { Text("Warm", fontSize = 10.sp) }
                    Button(onClick = { brightness = 0f; contrast = 1.05f; saturation = 0f; warmth = 0f; exported = null },
                        modifier = Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)) { Text("B&W", fontSize = 10.sp) }
                }
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(17.dp), modifier = Modifier.weight(1.05f, fill = false)) {
            Column(Modifier.padding(horizontal = 13.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("Fine-tune the picture", color = White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Brightness  ${brightness.toInt()}", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Slider(value = brightness, onValueChange = { brightness = it; exported = null }, valueRange = -70f..70f, enabled = source != null)
                Text("Contrast  ${String.format("%.2f", contrast)}", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Slider(value = contrast, onValueChange = { contrast = it; exported = null }, valueRange = 0.5f..1.8f, enabled = source != null)
                Text("Colour strength  ${String.format("%.2f", saturation)}", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Slider(value = saturation, onValueChange = { saturation = it; exported = null }, valueRange = 0f..2f, enabled = source != null)
                Text("Warmth  ${warmth.toInt()}", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Slider(value = warmth, onValueChange = { warmth = it; exported = null }, valueRange = -45f..45f, enabled = source != null)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { rotation = (rotation + 90) % 360; exported = null }, modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Mint)) { Text("Rotate 90°") }
                    Button(onClick = {
                        brightness = 0f; contrast = 1f; saturation = 1f; warmth = 0f; rotation = 0; exported = null
                    }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Midnight, contentColor = Gold)) { Text("Reset") }
                }
            }
        }
        Button(onClick = {
            val input = source
            if (input == null) message = "Wait for the photo to finish loading."
            else {
                exporting = true
                message = "Applying your edits and saving a new copy…"
                val brightnessValue = brightness
                val contrastValue = contrast
                val saturationValue = saturation
                val warmthValue = warmth
                val rotationValue = rotation
                scope.launch {
                    val output = withContext(Dispatchers.IO) {
                        runCatching {
                            val transform = Matrix().apply { postRotate(rotationValue.toFloat()) }
                            val rotated = Bitmap.createBitmap(input, 0, 0, input.width, input.height, transform, true)
                            var edited: Bitmap? = null
                            val folder = File(context.filesDir, "studio-exports").apply { mkdirs() }
                            val file = File(folder, "NeaRer_Photo_${System.currentTimeMillis()}.jpg")
                            try {
                                val outputBitmap = Bitmap.createBitmap(rotated.width, rotated.height, Bitmap.Config.ARGB_8888)
                                edited = outputBitmap
                                val values = photoColourMatrix(brightnessValue, contrastValue, saturationValue, warmthValue)
                                val colorMatrix = AndroidColorMatrix(values)
                                Canvas(outputBitmap).drawBitmap(rotated, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    colorFilter = ColorMatrixColorFilter(colorMatrix)
                                })
                                val compressed = FileOutputStream(file).use { outputBitmap.compress(Bitmap.CompressFormat.JPEG, 94, it) }
                                check(compressed && file.length() > 0L) { "The photo could not be encoded as JPEG." }
                                file
                            } catch (error: Throwable) {
                                file.delete()
                                throw error
                            } finally {
                                edited?.recycle()
                                if (rotated !== input) rotated.recycle()
                            }
                        }.getOrNull()
                    }
                    exported = output
                    exporting = false
                    message = if (output != null) "Edited copy saved · ${output.length() / 1024L} KB." else "Could not export this image. Try a smaller photo."
                }
            }
        }, enabled = source != null && !exporting, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight), shape = RoundedCornerShape(14.dp)) {
            Text(if (exporting) "Saving your photo…" else "Save edited photo", fontWeight = FontWeight.Bold)
        }
        Text(message, color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
        exported?.let { file ->
            Button(onClick = { saveCopyLauncher.launch("NeaRer_Edited_Photo.jpg") },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)) {
                Text("Save a copy to your phone")
            }
            Button(onClick = {
                runCatching {
                    val outUri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/jpeg")
                        .putExtra(Intent.EXTRA_STREAM, outUri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share edited photo"))
                }.onFailure { message = "Could not share this photo: ${it.message}" }
            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)) {
                Text("Share edited photo")
            }
        }
    }
}

/** One shared matrix keeps the on-screen preview and exported JPEG colour treatment identical. */
private fun photoColourMatrix(brightness: Float, contrast: Float, saturation: Float, warmth: Float): FloatArray {
    val inverse = 1f - saturation
    val red = 0.213f * inverse
    val green = 0.715f * inverse
    val blue = 0.072f * inverse
    val contrastOffset = 128f * (1f - contrast) + brightness
    return floatArrayOf(
        (red + saturation) * contrast, green * contrast, blue * contrast, 0f, contrastOffset + warmth,
        red * contrast, (green + saturation) * contrast, blue * contrast, 0f, contrastOffset,
        red * contrast, green * contrast, (blue + saturation) * contrast, 0f, contrastOffset - warmth,
        0f, 0f, 0f, 1f, 0f
    )
}
