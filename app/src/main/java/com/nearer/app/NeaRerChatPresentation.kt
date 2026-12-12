package com.nearer.app

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Shared message silhouette for both NeaRer delivery routes.
 * The transport may change; the conversation's visual language should not.
 */
internal fun NeaRerChatBubbleShape(outgoing: Boolean): Shape = RoundedCornerShape(
    topStart = 17.dp,
    topEnd = 17.dp,
    bottomStart = if (outgoing) 17.dp else 5.dp,
    bottomEnd = if (outgoing) 5.dp else 17.dp
)
