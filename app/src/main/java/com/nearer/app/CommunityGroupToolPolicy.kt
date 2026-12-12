package com.nearer.app

import org.json.JSONArray
import org.json.JSONObject

internal data class PendingCommunityInvite(
    val code: String,
    val groupName: String,
    val ownerPeerId: String,
    val inviterPeerId: String,
    val createdAtMillis: Long
)

internal data class CommunityGroupTool(
    val id: String,
    val groupCode: String,
    val kind: String,
    val title: String,
    val options: List<String>,
    val startsAtMillis: Long?,
    val creatorPeerId: String,
    val createdAtMillis: Long,
    val closed: Boolean = false,
    val votes: Map<String, Int> = emptyMap(),
    val rsvps: Map<String, String> = emptyMap()
)

internal object CommunityGroupToolPolicy {
    const val MAX_TOOLS_PER_GROUP = 40
    private val RSVP_VALUES = setOf("yes", "maybe", "no")

    fun create(
        id: String, groupCode: String, kind: String, title: String,
        options: List<String>, startsAtMillis: Long?, creatorPeerId: String,
        createdAtMillis: Long, creatorRole: CommunityAdminPolicy.Role?
    ): CommunityGroupTool? {
        val creator = ChatPrivacyPolicy.normalizePeerId(creatorPeerId) ?: return null
        val cleanTitle = title.trim().replace(Regex("\\s+"), " ").take(80)
        if (id.isBlank() || id.length > 80 || id.any { Character.isISOControl(it) } ||
            !groupCode.matches(Regex("[0-9]{6}")) || cleanTitle.isBlank() || createdAtMillis <= 0L ||
            !CommunityAdminPolicy.mayPerform(creatorRole, if (kind == "POLL") CommunityAdminPolicy.Action.CREATE_POLL
                else CommunityAdminPolicy.Action.PIN_EVENT)) return null
        return when (kind) {
            "POLL" -> {
                val cleanOptions = options.map { it.trim().replace(Regex("\\s+"), " ").take(48) }
                if (cleanOptions.size !in 2..6 || cleanOptions.any { it.isBlank() } ||
                    cleanOptions.map { it.lowercase() }.distinct().size != cleanOptions.size || startsAtMillis != null) null
                else CommunityGroupTool(id, groupCode, kind, cleanTitle, cleanOptions, null, creator, createdAtMillis)
            }
            "EVENT" -> {
                if (options.isNotEmpty() || startsAtMillis == null || startsAtMillis <= createdAtMillis ||
                    startsAtMillis - createdAtMillis > 366L * 24L * 60L * 60L * 1000L) null
                else CommunityGroupTool(id, groupCode, kind, cleanTitle, emptyList(), startsAtMillis, creator, createdAtMillis)
            }
            else -> null
        }
    }

    fun vote(tool: CommunityGroupTool, peerId: String, option: Int, isMember: Boolean): CommunityGroupTool? {
        val peer = ChatPrivacyPolicy.normalizePeerId(peerId) ?: return null
        if (!isMember || tool.kind != "POLL" || tool.closed || option !in tool.options.indices) return null
        return tool.copy(votes = tool.votes + (peer to option))
    }

    fun rsvp(tool: CommunityGroupTool, peerId: String, answer: String, isMember: Boolean): CommunityGroupTool? {
        val peer = ChatPrivacyPolicy.normalizePeerId(peerId) ?: return null
        val value = answer.lowercase()
        if (!isMember || tool.kind != "EVENT" || tool.closed || value !in RSVP_VALUES) return null
        return tool.copy(rsvps = tool.rsvps + (peer to value))
    }

    fun close(tool: CommunityGroupTool, actorPeerId: String, ownerPeerId: String, adminPeerIds: Set<String>): CommunityGroupTool? {
        val role = CommunityAdminPolicy.roleFor(actorPeerId, ownerPeerId, adminPeerIds)
        if (role != CommunityAdminPolicy.Role.OWNER && role != CommunityAdminPolicy.Role.ADMIN) return null
        if (tool.closed) return tool
        return tool.copy(closed = true)
    }

    fun isValid(tool: CommunityGroupTool, memberPeerIds: Set<String>): Boolean {
        val creator = ChatPrivacyPolicy.normalizePeerId(tool.creatorPeerId) ?: return false
        if (tool.id.isBlank() || tool.id.length > 80 || !tool.groupCode.matches(Regex("[0-9]{6}")) ||
            tool.title.isBlank() || tool.title.length > 80 || tool.createdAtMillis <= 0L ||
            memberPeerIds.none { ChatPrivacyPolicy.normalizePeerId(it) == creator }) return false
        return when (tool.kind) {
            "POLL" -> tool.options.size in 2..6 && tool.options.all { it.isNotBlank() && it.length <= 48 } &&
                tool.options.map { it.lowercase() }.distinct().size == tool.options.size && tool.startsAtMillis == null &&
                tool.votes.all { (peer, vote) -> memberPeerIds.any { ChatPrivacyPolicy.normalizePeerId(it) == ChatPrivacyPolicy.normalizePeerId(peer) } && vote in tool.options.indices }
            "EVENT" -> tool.options.isEmpty() && tool.startsAtMillis?.let {
                it > tool.createdAtMillis && it - tool.createdAtMillis <= 366L * 24L * 60L * 60L * 1000L
            } == true && tool.rsvps.all { (peer, answer) ->
                memberPeerIds.any { ChatPrivacyPolicy.normalizePeerId(it) == ChatPrivacyPolicy.normalizePeerId(peer) } && answer in RSVP_VALUES
            }
            else -> false
        }
    }

    fun encode(tool: CommunityGroupTool): String {
        val votes = JSONObject()
        tool.votes.forEach { (peer, choice) -> votes.put(peer, choice) }
        val rsvps = JSONObject()
        tool.rsvps.forEach { (peer, answer) -> rsvps.put(peer, answer) }
        return JSONObject().put("id", tool.id).put("groupCode", tool.groupCode)
            .put("kind", tool.kind).put("title", tool.title).put("options", JSONArray(tool.options))
            .put("startsAtMillis", tool.startsAtMillis ?: JSONObject.NULL)
            .put("creatorPeerId", tool.creatorPeerId).put("createdAtMillis", tool.createdAtMillis)
            .put("closed", tool.closed).put("votes", votes).put("rsvps", rsvps).toString()
    }

    fun decode(raw: String, memberPeerIds: Set<String>): CommunityGroupTool? {
        if (raw.isBlank() || raw.length > 8_000) return null
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val optionsArray = json.optJSONArray("options") ?: JSONArray()
        val options = (0 until optionsArray.length()).map { optionsArray.optString(it) }
        val votesJson = json.optJSONObject("votes") ?: JSONObject()
        val votes = votesJson.keys().asSequence().take(100).mapNotNull { peer ->
            val choice = votesJson.optInt(peer, -1)
            if (choice < 0) null else peer to choice
        }.toMap()
        val rsvpsJson = json.optJSONObject("rsvps") ?: JSONObject()
        val rsvps = rsvpsJson.keys().asSequence().take(100).mapNotNull { peer ->
            val answer = rsvpsJson.optString(peer)
            if (answer !in RSVP_VALUES) null else peer to answer
        }.toMap()
        val starts = if (json.isNull("startsAtMillis")) null else json.optLong("startsAtMillis", 0L)
        val tool = CommunityGroupTool(
            json.optString("id"), json.optString("groupCode"), json.optString("kind"),
            json.optString("title"), options, starts, json.optString("creatorPeerId"),
            json.optLong("createdAtMillis", 0L), json.optBoolean("closed", false), votes, rsvps
        )
        return tool.takeIf { isValid(it, memberPeerIds) }
    }

    fun validInvite(
        code: String, groupName: String, ownerPeerId: String, inviterPeerId: String,
        inviteePeerId: String, authenticatedSenderId: String, localPeerId: String, createdAtMillis: Long
    ): Boolean {
        val owner = ChatPrivacyPolicy.normalizePeerId(ownerPeerId) ?: return false
        val inviter = ChatPrivacyPolicy.normalizePeerId(inviterPeerId) ?: return false
        val invitee = ChatPrivacyPolicy.normalizePeerId(inviteePeerId) ?: return false
        return code.matches(Regex("[0-9]{6}")) && groupName.isNotBlank() && groupName.length <= 32 &&
            inviter == ChatPrivacyPolicy.normalizePeerId(authenticatedSenderId) &&
            invitee == ChatPrivacyPolicy.normalizePeerId(localPeerId) && owner.isNotBlank() &&
            createdAtMillis > 0L
    }

    fun mayInvite(actorPeerId: String, ownerPeerId: String, adminPeerIds: Set<String>, inviteePeerId: String, memberPeerIds: Set<String>): Boolean {
        val role = CommunityAdminPolicy.roleFor(actorPeerId, ownerPeerId, adminPeerIds)
        val invitee = ChatPrivacyPolicy.normalizePeerId(inviteePeerId) ?: return false
        return CommunityAdminPolicy.mayPerform(role, CommunityAdminPolicy.Action.INVITE) &&
            invitee !in memberPeerIds.mapNotNull(ChatPrivacyPolicy::normalizePeerId)
    }
}
