package com.nearer.app

internal object ChatPrivacyPolicy {
    enum class Visibility { EVERYONE, CONTACTS, NOBODY }
    enum class ProfileField { PHOTO, ABOUT }
    data class ProfileVisibility(val photo: Visibility = Visibility.CONTACTS, val about: Visibility = Visibility.CONTACTS)
    const val MAX_ABOUT_LENGTH = 120

    fun normalizeAbout(value: String?): String = value.orEmpty()
        .map { if (it.isWhitespace()) ' ' else it }
        .filterNot { Character.isISOControl(it) }
        .joinToString("").replace(Regex("\\s+"), " ").trim().take(MAX_ABOUT_LENGTH)

    fun normalizePeerId(peerId: String?): String? {
        val value = peerId?.trim()?.uppercase(java.util.Locale.ROOT) ?: return null
        if (value.isBlank() || value.length > 128 || value.any { it.isWhitespace() || Character.isISOControl(it) }) return null
        return value
    }

    fun canViewProfileField(field: ProfileField, visibility: ProfileVisibility, ownerPeerId: String?,
        viewerPeerId: String?, trustedPeerIds: Set<String>): Boolean {
        val owner = normalizePeerId(ownerPeerId) ?: return false
        val viewer = normalizePeerId(viewerPeerId) ?: return false
        if (owner == viewer) return true
        val rule = if (field == ProfileField.PHOTO) visibility.photo else visibility.about
        return when (rule) {
            Visibility.EVERYONE -> true
            Visibility.CONTACTS -> trustedPeerIds.any { normalizePeerId(it) == viewer }
            Visibility.NOBODY -> false
        }
    }

    fun canShareProfileField(field: ProfileField, visibility: ProfileVisibility, ownerPeerId: String?,
        viewerPeerId: String?, identityVerified: Boolean, trustedPeerIds: Set<String>, blockedPeerIds: Set<String>): Boolean {
        if (!identityVerified) return false
        val viewer = normalizePeerId(viewerPeerId) ?: return false
        if (blockedPeerIds.any { normalizePeerId(it) == viewer }) return false
        return canViewProfileField(field, visibility, ownerPeerId, viewer, trustedPeerIds)
    }
}
