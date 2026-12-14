package com.nearer.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A progress-truthful, lightweight visualisation of a real active transfer.
 * The moving file marker is driven only by the transfer callback percentage.
 */
@Composable
internal fun ShareTransferJourneyVisual(
    fileName: String,
    transferIdentity: String = "",
    progress: Float,
    incoming: Boolean,
    paused: Boolean = false,
    transferStatus: String = "",
    completed: Boolean = false,
    sentUnverified: Boolean = false,
    previewUri: Uri? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val previewBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = previewUri) {
        value = withContext(Dispatchers.IO) {
            previewUri?.let { uri ->
                val mimeType = runCatching { context.contentResolver.getType(uri).orEmpty() }.getOrDefault("")
                val providerThumbnail = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    runCatching {
                        context.contentResolver.loadThumbnail(uri, Size(144, 144), null).asImageBitmap()
                    }.getOrNull()
                } else null
                providerThumbnail ?: if (mimeType.startsWith("image/")) {
                    runCatching {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream, null, bounds)
                        }
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                            null
                        } else {
                            var sampleSize = 1
                            while (bounds.outWidth / sampleSize > 144 || bounds.outHeight / sampleSize > 144) {
                                sampleSize *= 2
                            }
                            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                BitmapFactory.decodeStream(stream, null, options)?.asImageBitmap()
                            }
                        }
                    }.getOrNull()
                } else null
            }
        }
    }
    val journeyKey = transferIdentity.ifBlank { "$fileName:$incoming" }
    val journeyProgress = remember(journeyKey) {
        Animatable(progress.coerceIn(0f, 1f))
    }
    val arrivalScale = remember(journeyKey) { Animatable(1f) }
    val displayedPercent by remember {
        derivedStateOf { (journeyProgress.value * 100f).toInt().coerceIn(0, 100) }
    }
    // Drive movement from transport progress, then pulse the receiver only after
    // the file marker has actually reached the destination.
    LaunchedEffect(journeyKey, progress, completed, fileName) {
        journeyProgress.animateTo(
            targetValue = if (completed) 1f else progress.coerceIn(0f, 1f),
            animationSpec = spring(dampingRatio = 0.88f, stiffness = 900f)
        )
        if (completed) {
            arrivalScale.snapTo(0.94f)
            arrivalScale.animateTo(1.12f, spring(dampingRatio = 0.62f, stiffness = 520f))
            arrivalScale.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 420f))
        } else {
            arrivalScale.snapTo(1f)
        }
    }
    val navy = Color(0xFF0B1728)
    val panel = Color(0xFF142238)
    val track = Color(0xFF30435B)
    val gold = Color(0xFFFFD166)
    val mint = Color(0xFF56E0C0)
    val accent = if (completed || incoming) mint else gold
    val deliveryAmber = Color(0xFFFFC46B)
    val statusLower = transferStatus.lowercase()
    val interrupted = !completed && (statusLower.contains("failed") ||
        statusLower.contains("error") || statusLower.contains("cancel") ||
        statusLower.contains("not sent") || statusLower.contains("interrupted") ||
        statusLower.contains("connection ended") || statusLower.contains("not confirm"))
    val retrying = !completed && (statusLower.contains("retrying") ||
        statusLower.contains("reconnecting") || statusLower.contains("waiting to reconnect"))
    val verifying = progress >= 1f && !completed && !interrupted && !paused && !retrying
    val preparing = progress <= 0f && !interrupted && !paused &&
        (statusLower.contains("wait") || statusLower.contains("connect") ||
            statusLower.contains("pending") || statusLower.contains("start"))
    val extension = fileName.substringAfterLast('.', "").take(5)
        .ifBlank { "FILE" }.uppercase()

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = panel,
        shape = RoundedCornerShape(23.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.22f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = accent.copy(alpha = 0.13f),
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.22f))
                ) {
                    Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                        Text(extension, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
                Column(
                    modifier = Modifier.weight(1f).padding(start = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        when {
                            completed && incoming -> "ARRIVED ON THIS PHONE"
                            completed -> "SAVED ON THE RECEIVER'S PHONE"
                            sentUnverified -> "TRANSFER SENT • SAVE NOT CONFIRMED"
                            incoming -> "COMING TO THIS PHONE"
                            else -> "SENDING FROM THIS PHONE"
                        },
                        color = accent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        fileName,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                Text(
                    "$displayedPercent%",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                JourneyPhoneNode(
                    label = if (incoming) "SENDER" else "THIS PHONE",
                    tint = gold,
                    background = navy
                )
                BoxWithConstraints(
                    modifier = Modifier.weight(1f).height(64.dp).semantics {
                        contentDescription = "File transfer progress for $fileName"
                        stateDescription = when {
                            completed && incoming -> "Saved on this phone"
                            completed -> "Delivered and saved on the recipient's phone"
                            sentUnverified -> "Sent; recipient save not confirmed"
                            paused -> "Transfer paused"
                            retrying -> "Reconnecting"
                            interrupted -> "Transfer interrupted"
                            verifying -> "Transfer complete; verifying saved file"
                            preparing -> "Preparing transfer"
                            else -> if (incoming) "Receiving file" else "Sending file"
                        }
                        if (interrupted) {
                            error("Transfer interrupted. Check the connection before retrying.")
                        }
                        progressBarRangeInfo = ProgressBarRangeInfo(if (completed || sentUnverified) 1f else progress.coerceIn(0f, 1f), 0f..1f)
                    },
                    contentAlignment = Alignment.CenterStart
                ) {
                    val trackWidth = maxWidth
                    Box(
                        Modifier.fillMaxWidth().height(6.dp)
                            .background(track, RoundedCornerShape(50))
                    )
                    Box(
                        Modifier.fillMaxWidth().height(6.dp)
                            .graphicsLayer {
                                scaleX = journeyProgress.value
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .background(accent, RoundedCornerShape(50))
                    )
                    // Translation is draw-phase work: no per-frame row re-layout.
                    Surface(
                        modifier = Modifier.align(Alignment.CenterStart)
                            .graphicsLayer {
                                translationX = ((trackWidth - 38.dp).toPx() * journeyProgress.value)
                            }
                            .semantics {
                                contentDescription = if (completed) "File delivered and saved" else "File $fileName travelling between phones"
                            },
                        color = accent,
                        shape = RoundedCornerShape(12.dp),
                        shadowElevation = 8.dp
                    ) {
                        Box(Modifier.size(width = 38.dp, height = 34.dp), contentAlignment = Alignment.Center) {
                            if (previewBitmap != null && !incoming) {
                                Image(
                                    bitmap = previewBitmap!!,
                                    contentDescription = "$fileName preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                Text(if (completed) "✓" else "▤", color = navy, fontSize = 21.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
                JourneyPhoneNode(
                    label = when { completed -> "SAVED"; sentUnverified -> "TRANSFERRED"; incoming -> "THIS PHONE"; else -> "RECEIVER" },
                    tint = if (sentUnverified) deliveryAmber else mint,
                    background = navy,
                    completed = completed,
                    arrivalScale = { arrivalScale.value }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        completed && incoming -> "Saved on this phone • ready to open"
                        completed -> "NeaRer verified that the recipient saved this file"
                        sentUnverified -> "Sent to the nearby phone • final save was not confirmed on this route"
                        paused -> "Transfer paused. Resume when you're ready."
                        retrying -> "Reconnecting safely • your verified progress is being kept"
                        interrupted -> "Transfer interrupted. Check the connection and retry."
                        verifying -> "All data sent. Confirming the file was saved."
                        preparing -> "Getting the connection ready…"
                        incoming -> "Your file is arriving from the connected phone."
                        else -> "Your file is travelling to the connected phone."
                    },
                    color = Color(0xFFB8C6D8),
                    fontSize = 10.sp,
                    modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
                )
                Spacer(Modifier.width(5.dp))
                val stateLabel = when {
                    completed && incoming -> "SAVED"
                    completed -> "DELIVERED"
                    sentUnverified -> "SENT"
                    paused -> "PAUSED"
                    retrying -> "RETRYING"
                    interrupted -> "ATTENTION"
                    verifying -> "VERIFYING"
                    preparing -> "PREPARING"
                    else -> "IN MOTION"
                }
                Text(
                    stateLabel,
                    color = when {
                        interrupted -> Color(0xFFFF8B83)
                        paused -> gold
                        sentUnverified -> deliveryAmber
                        else -> accent
                    },
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.65.sp
                )
            }
        }
    }
}

@Composable
private fun JourneyPhoneNode(
    label: String,
    tint: Color,
    background: Color,
    completed: Boolean = false,
    arrivalScale: () -> Float = { 1f }
) {
    Column(
        modifier = Modifier.width(58.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            modifier = Modifier.graphicsLayer { scaleX = arrivalScale(); scaleY = arrivalScale() },
            color = background,
            contentColor = tint,
            shape = RoundedCornerShape(13.dp),
            border = BorderStroke(1.dp, tint.copy(alpha = 0.24f))
        ) {
            Box(Modifier.size(width = 42.dp, height = 48.dp), contentAlignment = Alignment.Center) {
                Text(if (completed) "✓" else "▯", color = tint, fontSize = if (completed) 25.sp else 31.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(
            label,
            color = tint,
            fontSize = 7.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            letterSpacing = 0.25.sp
        )
    }
}
