package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.Inet4Address
import java.net.InetAddress

class OpenSendHotspotAddressPolicyTest {
    private fun address(interfaceName: String, value: String) =
        OpenSendInterfaceAddress(interfaceName, InetAddress.getByName(value) as Inet4Address)

    @Test
    fun prefersExplicitHotspotInterfaceOverOrdinaryWlan() {
        val selected = OpenSendHotspotAddressPolicy.select(
            listOf(
                address("wlan0", "192.168.1.1"),
                address("ap0", "192.168.43.1")
            )
        )
        assertEquals("192.168.43.1", selected?.hostAddress)
    }

    @Test
    fun acceptsWlanOnlyWhenItLooksLikeHotspotGateway() {
        val selected = OpenSendHotspotAddressPolicy.select(
            listOf(
                address("wlan0", "192.168.1.84"),
                address("wlan1", "192.168.43.1")
            )
        )
        assertEquals("192.168.43.1", selected?.hostAddress)
    }

    @Test
    fun doesNotFallBackToOrdinaryRouterAddress() {
        assertNull(
            OpenSendHotspotAddressPolicy.select(
                listOf(address("wlan0", "192.168.1.84"))
            )
        )
    }

    @Test
    fun rejectsPublicAndLoopbackAddressesEvenOnHotspotNamedInterfaces() {
        assertNull(OpenSendHotspotAddressPolicy.select(listOf(address("ap0", "8.8.8.8"))))
        assertNull(OpenSendHotspotAddressPolicy.select(listOf(address("softap0", "127.0.0.1"))))
    }
}
