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

    /** Returns a new roster only when the recorded owner removes a non-owner member. */
    fun removeMember(group: CommunityGroup, actorPeerId: String?, targetPeerId: String?): CommunityGroup? {
        val actor = actorPeerId?.trim()?.uppercase(java.util.Locale.ROOT) ?: return null
        val target = targetPeerId?.trim()?.uppercase(java.util.Locale.ROOT) ?: return null
        if (!canManageGroup(group, actor) || target.isBlank() || target == group.ownerPeerId) return null
        val index = group.memberPeerIds.indexOf(target)
        if (index < 0) return null
        val ids = group.memberPeerIds.filterNot { it == target }
        val names = group.members.toMutableList().also { if (index in it.indices) it.removeAt(index) }
        return group.copy(members = names, memberPeerIds = ids)
    }
}
