package com.nearer.app

/** Small, deterministic rules shared by the Chats group screens and their tests. */
internal object CommunityGroupPolicy {
    fun normalizeName(value: String?): String? {
        val name = value?.trim()?.replace(Regex("\\s+"), " ") ?: return null
        return name.takeIf { it.isNotBlank() && it.length <= 32 }
    }

    fun normalizeInviteCode(value: String?): String? {
        val code = value?.filter(Char::isDigit) ?: return null
        return code.takeIf { it.length == 6 }
    }

    fun canManageGroup(group: CommunityGroup, peerId: String?): Boolean =
        peerId?.takeIf { it.isNotBlank() } != null &&
            group.ownerPeerId.isNotBlank() &&
            group.ownerPeerId == peerId

    fun isMember(group: CommunityGroup, peerId: String?): Boolean =
        peerId?.takeIf { it.isNotBlank() } != null &&
            peerId in group.memberPeerIds
}
