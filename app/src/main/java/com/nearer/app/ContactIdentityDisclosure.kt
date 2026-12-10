package com.nearer.app

import org.json.JSONObject

/**
 * Opt-in, direct-peer contact matching. Phone numbers are exchanged only over
 * the existing authenticated/encrypted Nearby message channel. The receiver
 * binds the disclosure to the transport-authenticated NeaRer ID and compares
 * it locally; address-book entries are never transmitted.
 */
internal data class ContactIdentityDisclosure(
    val peerId: String,
    val optedIn: Boolean,
    val phoneDigits: String?
)

internal object ContactIdentityDisclosureCodec {
    const val PREFIX = "NR_CONTACT_IDENTITY:"
    private const val VERSION = 1
    private const val MAX_PACKET_LENGTH = 320

    fun encode(
        localPeerId: String,
        phoneNumber: String?,
        optedIn: Boolean,
        includePhone: Boolean = true
    ): String? {
        val peerId = NeaRerIdentity.normalize(localPeerId) ?: return null
        val phone = if (optedIn && includePhone) normalizePhoneNumber(phoneNumber) ?: return null else null
        val packet = JSONObject()
            .put("version", VERSION)
            .put("peerId", peerId)
            .put("optedIn", optedIn)
        if (phone != null) packet.put("phone", phone)
        val encoded = PREFIX + packet.toString()
        return encoded.takeIf { it.length <= MAX_PACKET_LENGTH }
    }

    fun decode(body: String, authenticatedPeerId: String): ContactIdentityDisclosure? {
        if (!body.startsWith(PREFIX) || body.length > MAX_PACKET_LENGTH) return null
        val authenticated = NeaRerIdentity.normalize(authenticatedPeerId) ?: return null
        return try {
            val packet = JSONObject(body.removePrefix(PREFIX))
            if (!packet.has("version") || !packet.has("peerId") || packet.opt("optedIn") !is Boolean) return null
            val peerId = NeaRerIdentity.normalize(packet.optString("peerId")) ?: return null
            if (packet.optInt("version", -1) != VERSION || peerId != authenticated) return null
            val optedIn = packet.optBoolean("optedIn")
            val phone = if (optedIn && packet.has("phone")) normalizePhoneNumber(packet.optString("phone")) ?: return null else null
            if (!optedIn && packet.has("phone") && packet.optString("phone").isNotBlank()) return null
            ContactIdentityDisclosure(peerId, optedIn, phone)
        } catch (_: Exception) {
            null
        }
    }

    /** Strict digit-only comparison avoids risky fuzzy/name-based contact matches. */
    fun normalizePhoneNumber(raw: String?): String? {
        val digits = raw.orEmpty().filter { it in '0'..'9' }
        return digits.takeIf { it.length in 7..15 }
    }

    /** Returns an identity only when exactly one peer matches this local contact. */
    fun findMatchingPeerId(contactNumber: String?, verifiedPeerPhones: Map<String, String>): String? {
        val target = normalizePhoneNumber(contactNumber) ?: return null
        val matches = verifiedPeerPhones.entries.filter { (_, number) ->
            normalizePhoneNumber(number) == target
        }.mapNotNull { (peerId, _) -> NeaRerIdentity.normalize(peerId) }
        return matches.distinct().singleOrNull()
    }
}
