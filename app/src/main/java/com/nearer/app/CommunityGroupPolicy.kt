package com.nearer.app

/** Small, deterministic rules shared by the Chats group screens and their tests. */
internal object CommunityGroupPolicy {
    private fun peerId(value: String?): String? = ChatPrivacyPolicy.normalizePeerId(value)

    fun normalizeName(value: String?): String? {
        val name = value?.trim()?.replace(Regex("\\s+"), " ") ?: return null
        return name.takeIf { it.isNotBlank() && it.length <= 32 }
    }

    fun normalizeInviteCode(value: String?): String? {
        val code = value?.filter(Char::isDigit) ?: return null
        return code.takeIf { it.length == 6 }
    }

    /** Owner checks use normalized stable identities, never display names or temporary endpoints. */
    fun canManageGroup(group: CommunityGroup, peerId: String?): Boolean {
        val actor = peerId(peerId) ?: return false
        val owner = peerId(group.ownerPeerId) ?: return false
        return actor == owner
    }

    fun isMember(group: CommunityGroup, peerId: String?): Boolean {
        val candidate = peerId(peerId) ?: return false
        return group.memberPeerIds.any { peerId(it) == candidate }
    }

    /**
     * Returns a new roster only when the owner or an admin removes a member
     * whose role is lower than theirs. Stable IDs, never display names, authorize it.
     */
    fun removeMember(group: CommunityGroup, actorPeerId: String?, targetPeerId: String?): CommunityGroup? {
        val actor = peerId(actorPeerId) ?: return null
        val target = peerId(targetPeerId) ?: return null
        val owner = peerId(group.ownerPeerId) ?: return null
        if (target == owner) return null
        val actorRole = CommunityAdminPolicy.roleFor(actor, owner, group.adminPeerIds.toSet())
        val targetRole = CommunityAdminPolicy.roleFor(target, owner, group.adminPeerIds.toSet())
        if (!CommunityAdminPolicy.mayPerform(actorRole, CommunityAdminPolicy.Action.REMOVE_MEMBER, targetRole)) return null
        val index = group.memberPeerIds.indexOfFirst { peerId(it) == target }
        if (index < 0) return null
        val ids = group.memberPeerIds.filterNot { peerId(it) == target }
        // Display names are a parallel legacy list, not identity authority. Remove
        // the matching label only when the two lists are demonstrably aligned;
        // otherwise preserve labels rather than accidentally deleting another person.
        val normalizedRosterIds = group.memberPeerIds.mapNotNull(::peerId)
        val names = if (
            group.members.size == group.memberPeerIds.size &&
            normalizedRosterIds.size == group.memberPeerIds.size &&
            normalizedRosterIds.distinct().size == normalizedRosterIds.size
        ) {
            group.members.filterIndexed { memberIndex, _ ->
                normalizedRosterIds[memberIndex] != target
            }
        } else group.members
        return group.copy(members = names, memberPeerIds = ids)
    }
}
