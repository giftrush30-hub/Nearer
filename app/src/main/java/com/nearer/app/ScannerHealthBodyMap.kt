package com.nearer.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A friendly, clickable map for choosing an observation area; it does not analyse the body. */
@Composable
internal fun ScannerHealthBodyMap(
    onSelectGuide: (String) -> Unit,
    onBreathing: () -> Unit
) {
    Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("INTERACTIVE BODY MAP", color = NeaRerPalette.Gold, fontSize = 11.sp)
            Text("Tap the area you want to check. NeaRer will guide you through a simple observation.", color = NeaRerPalette.TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Canvas(Modifier.size(width = 112.dp, height = 184.dp)) {
                    val center = size.width / 2f
                    val gold = NeaRerPalette.Gold
                    val mint = NeaRerPalette.Mint.copy(alpha = 0.78f)
                    drawCircle(gold.copy(alpha = 0.18f), radius = 24.dp.toPx(), center = Offset(center, 24.dp.toPx()))
                    drawCircle(gold, radius = 15.dp.toPx(), center = Offset(center, 24.dp.toPx()), style = Stroke(width = 2.dp.toPx()))
                    drawRoundRect(mint.copy(alpha = 0.16f), topLeft = Offset(center - 20.dp.toPx(), 46.dp.toPx()), size = Size(40.dp.toPx(), 58.dp.toPx()), cornerRadius = CornerRadius(16.dp.toPx()))
                    drawRoundRect(mint, topLeft = Offset(center - 20.dp.toPx(), 46.dp.toPx()), size = Size(40.dp.toPx(), 58.dp.toPx()), cornerRadius = CornerRadius(16.dp.toPx()), style = Stroke(width = 2.dp.toPx()))
                    drawLine(gold, Offset(center - 18.dp.toPx(), 56.dp.toPx()), Offset(center - 42.dp.toPx(), 103.dp.toPx()), strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(gold, Offset(center + 18.dp.toPx(), 56.dp.toPx()), Offset(center + 42.dp.toPx(), 103.dp.toPx()), strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(mint, Offset(center - 10.dp.toPx(), 104.dp.toPx()), Offset(center - 18.dp.toPx(), 165.dp.toPx()), strokeWidth = 7.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(mint, Offset(center + 10.dp.toPx(), 104.dp.toPx()), Offset(center + 18.dp.toPx(), 165.dp.toPx()), strokeWidth = 7.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(gold, radius = 3.dp.toPx(), center = Offset(center, 24.dp.toPx()))
                    drawCircle(mint, radius = 4.dp.toPx(), center = Offset(center, 74.dp.toPx()))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BodyMapButton("FACE & SKIN", "face-skin", onSelectGuide)
                    BodyMapButton("EYES", "eyes", onSelectGuide)
                    BodyMapButton("MOUTH", "mouth", onSelectGuide)
                    BodyMapButton("SKIN / WOUND", "wound", onSelectGuide)
                    BodyMapButton("MOVEMENT", "movement", onSelectGuide)
                    Button(
                        onClick = onBreathing,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold.copy(alpha = 0.18f), contentColor = NeaRerPalette.Gold)
                    ) { Text("BREATHING", fontSize = 10.sp) }
                }
            }
            Text("This map helps you choose a guide. It does not scan or diagnose internal organs.", color = NeaRerPalette.TextMuted, fontSize = 9.sp, lineHeight = 13.sp)
        }
    }
}

@Composable
private fun BodyMapButton(label: String, guideId: String, onSelectGuide: (String) -> Unit) {
    Button(
        onClick = { onSelectGuide(guideId) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Midnight, contentColor = NeaRerPalette.TextPrimary)
    ) { Text(label, fontSize = 10.sp) }
}
