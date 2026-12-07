package com.nearer.app

import java.net.Inet4Address

/**
 * Selects only addresses that are plausibly owned by Android's local-only
 * hotspot. A regular wlan interface is accepted only when its address looks
 * like the usual hotspot gateway (.1); this avoids advertising a home/router
 * Wi-Fi address when the OEM exposes no separate hotspot interface name.
 */
internal data class OpenSendInterfaceAddress(
    val interfaceName: String,
    val address: Inet4Address
)

internal object OpenSendHotspotAddressPolicy {
    fun select(candidates: List<OpenSendInterfaceAddress>): Inet4Address? {
        return candidates.asSequence()
            .filter { candidate ->
                val name = candidate.interfaceName
                val isHotspotInterface = name.startsWith("ap", true) || name.startsWith("softap", true)
                val isLikelyWlanGateway = name.startsWith("wlan", true) &&
                    candidate.address.hostAddress?.endsWith(".1") == true
                candidate.address.isSiteLocalAddress &&
                    !candidate.address.isLoopbackAddress &&
                    (isHotspotInterface || isLikelyWlanGateway)
            }
            .sortedWith(compareBy<OpenSendInterfaceAddress>(
                { if (it.interfaceName.startsWith("ap", true) || it.interfaceName.startsWith("softap", true)) 0 else 1 },
                { if (it.address.hostAddress?.endsWith(".1") == true) 0 else 1 }
            ))
            .map { it.address }
            .firstOrNull()
    }
}
