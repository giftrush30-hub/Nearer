package com.nearer.app

/**
 * In-memory-only matching between this phone's address book and phone numbers
 * explicitly disclosed by authenticated nearby peers after mutual consent.
 * Contact rows are never persisted or sent to a server.
 */
internal data class NearbyContactEntry(
    val displayName: String,
    val phoneNumber: String
)

internal data class NearbyContactMatch(
    val contactName: String,
    val peerId: String,
    val peerName: String
)

internal object NearbyContactMatcher {
    /**
     * Canonicalizes common Nigerian local numbers to country-code form.
     * International numbers already carrying a country code remain unchanged.
     * This is deliberately strict: no fuzzy suffix matching.
     */
    fun normalizePhoneNumber(raw: String?, regionIso: String = "NG"): String? {
        var digits = raw.orEmpty().filter { it in '0'..'9' }
        if (digits.startsWith("00")) digits = digits.drop(2)
        if (regionIso.equals("NG", ignoreCase = true) && digits.length == 11 && digits.startsWith("0")) {
            digits = "234" + digits.drop(1)
        }
        return digits.takeIf { it.length in 7..15 }
    }

    fun match(
        contacts: List<NearbyContactEntry>,
        verifiedPeerPhones: Map<String, String>,
        nearbyPeerNames: Map<String, String>
    ): List<NearbyContactMatch> {
        val peerByPhone = linkedMapOf<String, MutableList<Pair<String, String>>>()
        verifiedPeerPhones.forEach { (rawPeerId, rawPhone) ->
            val peerId = NeaRerIdentity.normalize(rawPeerId) ?: return@forEach
            if (peerId !in nearbyPeerNames) return@forEach
            val phone = normalizePhoneNumber(rawPhone) ?: return@forEach
            peerByPhone.getOrPut(phone) { mutableListOf() }
                .add(peerId to nearbyPeerNames.getValue(peerId))
        }

        val matches = linkedMapOf<String, NearbyContactMatch>()
        contacts.forEach { contact ->
            val phone = normalizePhoneNumber(contact.phoneNumber) ?: return@forEach
            val peers = peerByPhone[phone].orEmpty().distinctBy { it.first }
            // If two nearby accounts disclose the same number, don't guess which person it is.
            val (peerId, peerName) = peers.singleOrNull() ?: return@forEach
            if (peerId !in matches) {
                matches[peerId] = NearbyContactMatch(
                    contactName = contact.displayName.trim().ifBlank { peerName },
                    peerId = peerId,
                    peerName = peerName
                )
            }
        }
        return matches.values.sortedBy { it.contactName.lowercase() }
    }
}
