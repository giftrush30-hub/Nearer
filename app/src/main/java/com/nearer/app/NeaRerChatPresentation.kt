package com.nearer.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shared message silhouette and palette for Nearby and Online conversations.
 * Transport-specific message content stays owned by its delivery adapter.
 */
internal fun NeaRerChatBubbleColor(outgoing: Boolean): Color =
    if (outgoing) Color(0xFFFFE9A8) else Color.White

/** Consistent WhatsApp-style asymmetry for sent and received bubbles. */
internal fun NeaRerChatBubbleShape(outgoing: Boolean): Shape = RoundedCornerShape(
    topStart = 17.dp,
    topEnd = 17.dp,
    bottomEnd = if (outgoing) 5.dp else 17.dp,
    bottomStart = if (outgoing) 17.dp else 5.dp
)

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
    onSend: () -> Unit,
    accessoryContent: @Composable RowScope.() -> Unit = {}
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f).heightIn(min = 56.dp, max = 160.dp),
            placeholder = { Text(placeholder, color = NeaRerPalette.TextMuted, fontSize = 14.sp) },
            enabled = enabled,
            shape = RoundedCornerShape(26.dp),
            minLines = 1,
            maxLines = 5,
            textStyle = androidx.compose.ui.text.TextStyle(color = NeaRerPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NeaRerPalette.Gold,
                unfocusedBorderColor = Color(0xFF34445B),
                focusedContainerColor = Color(0xFF17243A),
                unfocusedContainerColor = Color(0xFF17243A),
                disabledContainerColor = Color(0xFF17243A),
                cursorColor = NeaRerPalette.Gold
            )
        )
        Button(
            onClick = onSend,
            enabled = enabled && sendEnabled,
            modifier = Modifier.size(56.dp),
            shape = CircleShape,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = NeaRerPalette.Gold,
                contentColor = NeaRerPalette.Midnight
            )
        ) {
            Text(if (sendLabel == "Send") "➤" else sendLabel, fontWeight = FontWeight.ExtraBold, fontSize = if (sendLabel == "Send") 21.sp else 12.sp)
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = accessoryContent
      )
    }
}

/**
 * Shared one-to-one conversation header. Route-specific actions are supplied
 * by the caller so Nearby privacy/search controls and Online refresh stay real.
 */
@Composable
internal fun NeaRerChatConversationHeader(
    title: String,
    subtitle: String,
    avatarLabel: String,
    subtitleColor: Color = NeaRerPalette.TextMuted,
    onBack: (() -> Unit)? = null,
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (onBack != null) {
            Surface(
                modifier = Modifier.size(38.dp).clickable(onClick = onBack),
                color = NeaRerPalette.Panel,
                shape = CircleShape,
                border = BorderStroke(1.dp, NeaRerPalette.Border)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("‹", color = NeaRerPalette.Gold, fontSize = 29.sp, fontWeight = FontWeight.Light)
                }
            }
        }
        Box(modifier = Modifier.size(48.dp)) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF344B6B),
                border = BorderStroke(1.5.dp, NeaRerPalette.Gold.copy(alpha = 0.38f)),
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        avatarLabel.trim().firstOrNull()?.uppercase() ?: "N",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                title,
                color = NeaRerPalette.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                color = subtitleColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailingContent()
    }
}

/**
 * Shared inbox row for remote conversations. Nearby rows keep their local
 * actions and unread state, while both routes use the same visual hierarchy.
 */
@Composable
internal fun NeaRerChatInboxRow(
    title: String,
    preview: String,
    sourceLabel: String,
    unreadCount: Int = 0,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick),
        color = Color(0xFF19283E),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Surface(
                color = Color(0xFF344B6B),
                shape = CircleShape,
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        title.trim().firstOrNull()?.uppercase() ?: "N",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    title,
                    color = NeaRerPalette.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    preview.ifBlank { "Online conversation" },
                    color = NeaRerPalette.TextMuted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Surface(
                    color = Color(0xFF26354C),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        sourceLabel,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        color = NeaRerPalette.Gold,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                if (unreadCount > 0) {
                    Surface(color = NeaRerPalette.Gold, shape = CircleShape) {
                        Text(
                            unreadCount.coerceAtMost(99).let { if (it == 99) "99+" else it.toString() },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            color = NeaRerPalette.Midnight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text("›", color = NeaRerPalette.Gold, fontSize = 22.sp)
            }
        }
    }
}
