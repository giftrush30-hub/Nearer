package com.nearer.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Shows a small, bounded preview for a received image without changing its original file.
 * Decoding happens away from the UI thread and the bitmap is downsampled before display.
 */
@Composable
internal fun ReceivedMediaPreview(file: File) {
    val extension = file.extension.lowercase(Locale.ROOT)
    val isImage = extension in setOf("jpg", "jpeg", "png", "webp", "bmp", "gif")
    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        file.absolutePath,
        file.lastModified(),
        file.length(),
        isImage
    ) {
        value = if (!isImage || !file.isFile) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                        null
                    } else {
                        var sampleSize = 1
                        while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > 128) {
                            sampleSize *= 2
                        }
                        BitmapFactory.decodeFile(
                            file.absolutePath,
                            BitmapFactory.Options().apply { inSampleSize = sampleSize }
                        )
                    }
                }.getOrNull()
            }
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "Photo",
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(9.dp)),
            contentScale = ContentScale.Crop
        )
    } else {
        val symbol = when (extension) {
            "mp4", "mkv", "mov", "webm", "3gp" -> "▶"
            "m4a", "mp3", "aac", "ogg", "wav", "flac" -> "♫"
            "jpg", "jpeg", "png", "webp", "bmp", "gif" -> "▧"
            else -> "▤"
        }
        Surface(
            modifier = Modifier.size(42.dp),
            color = NeaRerPalette.LightPanel,
            shape = RoundedCornerShape(9.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(symbol, color = NeaRerPalette.SignatureBlue, fontSize = 18.sp)
            }
        }
    }
}
