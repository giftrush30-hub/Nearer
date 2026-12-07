package com.nearer.app

import org.json.JSONObject

/** Validates the bounded profile payload sent over an authenticated nearby session. */
internal object ChatProfileSyncPolicy {
    const val MAX_ABOUT_LENGTH = 120
    const val MAX_PHOTO_BASE64_LENGTH = 2_800

    data class Profile(
        val ownerPeerId: String,
        val displayName: String,
        val about: String?,
        val photoBase64: String?,
        val revision: Long,
        val aboutVisible: Boolean = true,
        val photoVisible: Boolean = true
    )

    fun encode(profile: Profile): String? {
        val owner = ChatPrivacyPolicy.normalizePeerId(profile.ownerPeerId) ?: return null
        val name = profile.displayName.trim().replace(Regex("\\s+"), " ").take(24)
        if (name.isBlank() || profile.revision <= 0L) return null
        val about = profile.about?.let(ChatPrivacyPolicy::normalizeAbout)
        val photo = profile.photoBase64?.takeIf {
            it.length in 4..MAX_PHOTO_BASE64_LENGTH && it.matches(Regex("[A-Za-z0-9+/=]+"))
        }
        val packet = JSONObject()
            .put("version", 1)
            .put("ownerPeerId", owner)
            .put("displayName", name)
            .put("about", about ?: JSONObject.NULL)
            .put("photo", photo ?: JSONObject.NULL)
            .put("aboutVisible", profile.aboutVisible)
            .put("photoVisible", profile.photoVisible)
            .put("revision", profile.revision)
        return packet.toString().takeIf { it.length <= 3_900 }
    }

    fun decode(raw: String, authenticatedPeerId: String, blockedPeerIds: Set<String>): Profile? {
        if (raw.isBlank() || raw.length > 3_900) return null
        val packet = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        if (packet.optInt("version", 0) != 1) return null
        val owner = ChatPrivacyPolicy.normalizePeerId(packet.optString("ownerPeerId")) ?: return null
        val authenticated = ChatPrivacyPolicy.normalizePeerId(authenticatedPeerId) ?: return null
        if (owner != authenticated || BlockedPeerPolicy.isBlocked(owner, blockedPeerIds)) return null
        val name = packet.optString("displayName").trim().replace(Regex("\\s+"), " ").take(24)
        if (name.isBlank()) return null
        val about = if (packet.isNull("about")) null else ChatPrivacyPolicy.normalizeAbout(packet.optString("about"))
        val photo = if (packet.isNull("photo")) null else packet.optString("photo")
        if (photo != null && (photo.length !in 4..MAX_PHOTO_BASE64_LENGTH ||
                !photo.matches(Regex("[A-Za-z0-9+/=]+")))) return null
        val revision = packet.optLong("revision", 0L)
        if (revision <= 0L || !packet.has("aboutVisible") || !packet.has("photoVisible")) return null
        return Profile(owner, name, about, photo, revision,
            aboutVisible = packet.optBoolean("aboutVisible", false),
            photoVisible = packet.optBoolean("photoVisible", false))
    }

    fun mayReplace(currentRevision: Long, incomingRevision: Long): Boolean =
        incomingRevision > 0L && incomingRevision > currentRevision
}
