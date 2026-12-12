package com.nearer.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Shared message silhouette and palette for Nearby and Online conversations.
 * Transport-specific message content stays owned by its delivery adapter.
 */
internal fun NeaRerChatBubbleShape(outgoing: Boolean): Shape = RoundedCornerShape(
    topStart = 17.dp,
    topEnd = 17.dp,
    bottomStart = if (outgoing) 17.dp else 5.dp,
    bottomEnd = if (outgoing) 5.dp else 17.dp
)

internal fun NeaRerChatBubbleColor(outgoing: Boolean): Color =
    if (outgoing) Color(0xFFFFE9A8) else Color.White

/**
 * One composer for both delivery routes. The caller owns send/retry semantics,
 * validation, reply/edit state, and network/local persistence.
 */
@Composable
internal fun NeaRerChatComposer(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    sendEnabled: Boolean,
    placeholder: String = "Write a message…",
    sendLabel: String = "Send",
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text(placeholder, color = NeaRerPalette.TextMuted, fontSize = 14.sp) },
            enabled = enabled,
            shape = RoundedCornerShape(18.dp),
            singleLine = true
        )
        Button(
            onClick = onSend,
            enabled = enabled && sendEnabled,
            modifier = Modifier.height(56.dp),
            shape = RoundedCornerShape(17.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = NeaRerPalette.Gold,
                contentColor = NeaRerPalette.Midnight
            )
        ) {
            Text(sendLabel, fontWeight = FontWeight.Bold)
        }
    }
}
