package com.nearer.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Bounds-first thumbnail decoding keeps the page strip inexpensive on older phones. */
internal object ScannerDocumentThumbnailDecoder {
    const val MAX_EDGE_PX = 360

    fun sampleSizeFor(width: Int, height: Int): Int {
        require(width > 0 && height > 0) { "Image dimensions must be positive." }
        var sample = 1
        while (maxOf(width / sample, height / sample) > MAX_EDGE_PX && sample <= (1 shl 29)) {
            sample *= 2
        }
        return sample
    }

    fun decode(file: File): Bitmap? {
        if (!file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeFile(file.absolutePath, options)
    }
}

@Composable
internal fun ScannerDocumentPageThumbnail(
    file: File,
    pageNumber: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = file.absolutePath,
        key2 = file.lastModified()
    ) {
        value = withContext(Dispatchers.IO) {
            runCatching { ScannerDocumentThumbnailDecoder.decode(file) }.getOrNull()
        }
    }
    DisposableEffect(bitmap) {
        onDispose { bitmap?.takeUnless { it.isRecycled }?.recycle() }
    }

    Surface(
        modifier = Modifier
            .width(82.dp)
            .clickable(onClick = onClick)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) NeaRerPalette.Gold else NeaRerPalette.TextMuted.copy(alpha = 0.35f),
                shape = RoundedCornerShape(10.dp)
            ),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "Preview of page $pageNumber",
                    modifier = Modifier.fillMaxWidth().height(76.dp),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth().height(76.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Preview", color = NeaRerPalette.TextMuted, fontSize = 10.sp)
                }
            }
            Text(
                "PAGE $pageNumber",
                color = if (selected) NeaRerPalette.Gold else NeaRerPalette.TextPrimary,
                fontSize = 10.sp,
                modifier = Modifier.padding(vertical = 5.dp)
            )
        }
    }
}
