package com.nearer.app

/** Authorization rules for owner/admin/member community operations. */
internal object CommunityAdminPolicy {
    enum class Role { OWNER, ADMIN, MEMBER }
    enum class Action { INVITE, REMOVE_MEMBER, CHANGE_ROLE, PIN_EVENT, CREATE_POLL, MODERATE_MESSAGE, TRANSFER_OWNERSHIP }

    fun roleFor(peerId: String, ownerPeerId: String, adminPeerIds: Set<String>): Role? {
        val peer = ChatPrivacyPolicy.normalizePeerId(peerId) ?: return null
        val owner = ChatPrivacyPolicy.normalizePeerId(ownerPeerId) ?: return null
        return when {
            peer == owner -> Role.OWNER
            adminPeerIds.any { ChatPrivacyPolicy.normalizePeerId(it) == peer } -> Role.ADMIN
            else -> Role.MEMBER
        }
    }

    fun mayPerform(actorRole: Role?, action: Action, targetRole: Role? = null): Boolean = when (action) {
        Action.INVITE -> actorRole == Role.OWNER
        Action.CREATE_POLL, Action.PIN_EVENT -> actorRole == Role.OWNER || actorRole == Role.ADMIN
        Action.REMOVE_MEMBER, Action.CHANGE_ROLE -> actorRole == Role.OWNER && targetRole != Role.OWNER
        Action.MODERATE_MESSAGE -> actorRole == Role.OWNER || actorRole == Role.ADMIN && targetRole == Role.MEMBER
        Action.TRANSFER_OWNERSHIP -> actorRole == Role.OWNER
    }

    fun validAdminRoster(ownerPeerId: String, adminPeerIds: List<String>, memberPeerIds: Set<String>): Boolean {
        val owner = ChatPrivacyPolicy.normalizePeerId(ownerPeerId) ?: return false
        val admins = adminPeerIds.map { ChatPrivacyPolicy.normalizePeerId(it) ?: return false }
        val members = memberPeerIds.map { ChatPrivacyPolicy.normalizePeerId(it) ?: return false }.toSet()
        return admins.size == admins.toSet().size && owner !in admins &&
            admins.all { it in members } && owner in members && admins.size <= 20
    }
}
