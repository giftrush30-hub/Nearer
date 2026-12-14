package com.nearer.app

import org.json.JSONObject

/**
 * Wire contract for exchanging a member's small profile preview over an
 * already-authenticated direct Nearby session. The transport must supply the
 * authenticated peer ID; the payload's claimed owner is never trusted alone.
 */
internal object ChatProfileSyncPolicy {
    const val VERSION = 1
    const val MAX_ABOUT_LENGTH = 120
    const val MAX_PHOTO_BASE64_LENGTH = 2_800
    const val MAX_PACKET_LENGTH = 3_900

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
        val owner = NeaRerIdentity.normalize(profile.ownerPeerId) ?: return null
        val name = ChatPrivacyPolicy.normalizeDisplayName(profile.displayName).take(24)
        if (name.isBlank() || profile.revision <= 0L) return null
        val about = normalizeAbout(profile.about).takeIf { profile.aboutVisible }
        val photo = profile.photoBase64?.takeIf {
            profile.photoVisible && isValidPhoto(it)
        }
        val packet = JSONObject()
            .put("kind", "chat_profile_v1")
            .put("version", VERSION)
            .put("ownerPeerId", owner)
            .put("displayName", name)
            .put("about", about ?: JSONObject.NULL)
            .put("photo", photo ?: JSONObject.NULL)
            .put("aboutVisible", profile.aboutVisible)
            .put("photoVisible", profile.photoVisible)
            .put("revision", profile.revision)
            .toString()
        return packet.takeIf { it.length <= MAX_PACKET_LENGTH }
    }

    fun decode(
        raw: String,
        authenticatedPeerId: String,
        blockedPeerIds: Set<String>
    ): Profile? {
        if (raw.isBlank() || raw.length > MAX_PACKET_LENGTH) return null
        val packet = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        if (packet.optString("kind") != "chat_profile_v1" || packet.optInt("version", 0) != VERSION) return null
        val owner = NeaRerIdentity.normalize(packet.optString("ownerPeerId")) ?: return null
        val authenticated = NeaRerIdentity.normalize(authenticatedPeerId) ?: return null
        if (owner != authenticated || BlockedPeerPolicy.isBlocked(owner, blockedPeerIds)) return null

        val name = ChatPrivacyPolicy.normalizeDisplayName(packet.optString("displayName")).take(24)
        if (name.isBlank() || !packet.has("aboutVisible") || !packet.has("photoVisible")) return null
        val aboutVisible = packet.optBoolean("aboutVisible", false)
        val photoVisible = packet.optBoolean("photoVisible", false)
        val about = if (packet.isNull("about")) null else normalizeAbout(packet.optString("about"))
        val photo = if (packet.isNull("photo")) null else packet.optString("photo")
        if (about != null && about.length > MAX_ABOUT_LENGTH) return null
        if (photo != null && !isValidPhoto(photo)) return null
        // A sender must not smuggle hidden fields in a packet with visibility off.
        if ((!aboutVisible && about != null) || (!photoVisible && photo != null)) return null
        val revision = packet.optLong("revision", 0L)
        if (revision <= 0L) return null
        return Profile(owner, name, about, photo, revision, aboutVisible, photoVisible)
    }

    fun mayReplace(currentRevision: Long, incomingRevision: Long): Boolean =
        incomingRevision > 0L && incomingRevision > currentRevision

    fun normalizeAbout(value: String?): String {
        return value.orEmpty()
            .filterNot { Character.isISOControl(it) || it == '\u2028' || it == '\u2029' }
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_ABOUT_LENGTH)
    }

    private fun isValidPhoto(value: String): Boolean =
        value.length in 4..MAX_PHOTO_BASE64_LENGTH &&
            value.length % 4 == 0 &&
            value.matches(Regex("[A-Za-z0-9+/]*={0,2}"))
}
