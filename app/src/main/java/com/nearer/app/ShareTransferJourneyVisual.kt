package com.nearer.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Progress-truthful file journey. Motion follows measured transfer progress. */
@Composable
internal fun ShareTransferJourneyVisual(
    fileName: String,
    progress: Float,
    incoming: Boolean,
    paused: Boolean = false,
    transferStatus: String = "",
    modifier: Modifier = Modifier
) {
    val journeyProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        label = "share-file-journey"
    )
    val navy = Color(0xFF0B1728)
    val panel = Color(0xFF142238)
    val gold = Color(0xFFFFD166)
    val mint = Color(0xFF56E0C0)
    val accent = if (incoming) mint else gold
    val statusLower = transferStatus.lowercase()
    val interrupted = statusLower.contains("failed") || statusLower.contains("error") || statusLower.contains("cancel")

    Surface(modifier = modifier.fillMaxWidth(), color = panel, shape = RoundedCornerShape(22.dp)) {
        Column(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        if (incoming) "ARRIVING ON THIS PHONE" else "YOUR FILE IS ON ITS WAY",
                        color = accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.05.sp
                    )
                    Text(fileName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Text("${(journeyProgress * 100f).toInt()}%", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                JourneyPhoneNode(if (incoming) "SENDER" else "THIS PHONE", gold, navy)
                BoxWithConstraints(modifier = Modifier.weight(1f).height(58.dp), contentAlignment = Alignment.CenterStart) {
                    val trackWidth = maxWidth
                    Box(Modifier.fillMaxWidth().height(5.dp).background(Color(0xFF31435B), RoundedCornerShape(50)))
                    Box(
                        Modifier.fillMaxWidth().height(5.dp)
                            .graphicsLayer {
                                scaleX = journeyProgress
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .background(accent, RoundedCornerShape(50))
                    )
                    Surface(
                        modifier = Modifier.align(Alignment.CenterStart).graphicsLayer {
                            translationX = ((trackWidth - 34.dp).toPx() * journeyProgress)
                        }.semantics { contentDescription = "File travelling between connected phones" },
                        color = accent, shape = RoundedCornerShape(11.dp), shadowElevation = 12.dp
                    ) {
                        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                            Text("↗", color = navy, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
                JourneyPhoneNode(if (incoming) "THIS PHONE" else "RECEIVER", mint, navy)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        paused -> "Transfer paused • waiting for you to resume"
                        interrupted -> "Transfer interrupted • check connection and retry"
                        journeyProgress >= 1f -> "Data transferred • confirming the saved file"
                        incoming -> "Receiving securely from the connected phone"
                        else -> "Sending securely to the connected phone"
                    },
                    color = Color(0xFFB8C6D8), fontSize = 10.sp, modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    when { paused -> "PAUSED"; interrupted -> "ATTENTION"; else -> "LIVE" },
                    color = if (interrupted) Color(0xFFFF8B83) else accent,
                    fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp
                )
            }
        }
    }
}

@Composable
private fun JourneyPhoneNode(label: String, tint: Color, background: Color) {
    Column(
        modifier = Modifier.width(57.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(color = background, contentColor = tint, shape = RoundedCornerShape(13.dp), shadowElevation = 2.dp) {
            Box(Modifier.size(width = 42.dp, height = 48.dp), contentAlignment = Alignment.Center) {
                Text("▯", color = tint, fontSize = 31.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(label, color = tint, fontSize = 7.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, letterSpacing = 0.3.sp)
    }
}
