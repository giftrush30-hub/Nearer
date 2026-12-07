package com.nearer.app

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure inbox projection. Search spans the complete locally retained conversation,
 * while ordering uses the newest message and locally pinned identities.
 */
internal object ChatInboxPolicy {
    /** Friendly inbox time: clock today, Yesterday, weekday this week, then a short date. */
    fun formatTimestamp(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        fun dayStart(millis: Long) = Calendar.getInstance(timeZone, locale).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val messageDay = dayStart(timestampMillis)
        val today = dayStart(nowMillis)
        val yesterday = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val weekStart = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }
        if (messageDay.timeInMillis == today.timeInMillis) {
            val pattern = if (locale.country == "US") "h:mm a" else "HH:mm"
            return SimpleDateFormat(pattern, locale).apply { this.timeZone = timeZone }.format(Date(timestampMillis))
        }
        if (messageDay.timeInMillis == yesterday.timeInMillis) return "Yesterday"
        val pattern = if (messageDay.timeInMillis >= weekStart.timeInMillis) "EEE" else "dd/MM/yy"
        return SimpleDateFormat(pattern, locale).apply { this.timeZone = timeZone }.format(Date(timestampMillis))
    }

    fun conversationIds(
        messages: List<ChatMessage>,
        recipients: List<MeshRecipient>,
        query: String = "",
        filter: String = "All",
        pinnedIds: Set<String> = emptySet()
    ): List<String> {
        val latestByConversation = messages
            .filter { it.conversationId.isNotBlank() }
            .groupBy { it.conversationId }
            .mapValues { (_, conversation) -> conversation.maxByOrNull { it.timestamp }!! }
        val recipientById = recipients.associateBy { it.peerId }
        val normalizedQuery = query.trim()

        return (latestByConversation.keys + recipients.map { it.peerId })
            .distinct()
            .filter { id ->
                val recipient = recipientById[id]
                when (filter) {
                    "Nearby" -> recipient?.isDirect == true
                    "Via others" -> recipient != null && !recipient.isDirect
                    "Offline" -> recipient == null
                    else -> true
                }
            }
            .filter { id ->
                if (normalizedQuery.isBlank()) true else {
                    val name = recipientById[id]?.displayName
                        ?: latestByConversation[id]?.conversationName.orEmpty()
                    name.contains(normalizedQuery, ignoreCase = true) ||
                        id.contains(normalizedQuery, ignoreCase = true) ||
                        messages.any { it.conversationId == id && it.body.contains(normalizedQuery, ignoreCase = true) }
                }
            }
            .sortedWith(
                compareByDescending<String> { it in pinnedIds }
                    .thenByDescending { latestByConversation[it]?.timestamp ?: 0L }
            )
    }
}
