package com.nearer.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Safe rectangular crop policy expressed as normalized edge insets. */
internal data class ScannerCropInsets(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    fun pixelRect(width: Int, height: Int): android.graphics.Rect? {
        if (width <= 0 || height <= 0) return null
        val l = (left.coerceIn(0f, 0.45f) * width).toInt()
        val t = (top.coerceIn(0f, 0.45f) * height).toInt()
        val r = (width - right.coerceIn(0f, 0.45f) * width).toInt()
        val b = (height - bottom.coerceIn(0f, 0.45f) * height).toInt()
        if (r - l < width * 0.35f || b - t < height * 0.35f) return null
        return android.graphics.Rect(l, t, r, b)
    }
}

internal object ScannerDocumentCropper {
    private const val MAX_EDGE = 2400

    fun apply(file: File, insets: ScannerCropInsets) {
        require(file.isFile) { "The selected page is missing." }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "The page could not be opened." }
        var sample = 1
        while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > MAX_EDGE) sample *= 2
        val source = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }) ?: throw IllegalArgumentException("The page could not be opened.")
        val cropped = try {
            val rect = insets.pixelRect(source.width, source.height)
                ?: throw IllegalArgumentException("Keep at least a little more than one-third of the page.")
            Bitmap.createBitmap(source, rect.left, rect.top, rect.width(), rect.height())
        } finally {
            source.recycle()
        }
        val temporary = File(file.parentFile, file.nameWithoutExtension + ".crop.part")
        try {
            FileOutputStream(temporary).use { output ->
                check(cropped.compress(Bitmap.CompressFormat.JPEG, 94, output)) { "The cropped page could not be saved." }
                output.fd.sync()
            }
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            cropped.recycle()
            if (temporary.exists()) temporary.delete()
        }
    }
}

/** Beginner-friendly manual edge trim; source image is only replaced after a complete save. */
@Composable
internal fun ScannerDocumentCropDialog(
    page: File,
    onDismiss: () -> Unit,
    onApply: (String?) -> Unit
) {
    var left by remember(page.absolutePath) { mutableFloatStateOf(0.03f) }
    var top by remember(page.absolutePath) { mutableFloatStateOf(0.03f) }
    var right by remember(page.absolutePath) { mutableFloatStateOf(0.03f) }
    var bottom by remember(page.absolutePath) { mutableFloatStateOf(0.03f) }
    var saving by remember(page.absolutePath) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Trim page edges") },
        text = {
            Column {
                Text("Move each edge inward to remove unwanted borders. Your page stays on this phone.")
                Text("Left edge")
                Slider(left, { left = it }, valueRange = 0f..0.25f)
                Text("Top edge")
                Slider(top, { top = it }, valueRange = 0f..0.25f)
                Text("Right edge")
                Slider(right, { right = it }, valueRange = 0f..0.25f)
                Text("Bottom edge")
                Slider(bottom, { bottom = it }, valueRange = 0f..0.25f)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    saving = true
                    val insets = ScannerCropInsets(left, top, right, bottom)
                    scope.launch {
                        val error = withContext(Dispatchers.IO) {
                            runCatching { ScannerDocumentCropper.apply(page, insets) }.exceptionOrNull()
                        }
                        saving = false
                        onApply(error?.message)
                    }
                }
            ) { Text(if (saving) "SAVING…" else "APPLY CROP") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("CANCEL") } }
    )
}
