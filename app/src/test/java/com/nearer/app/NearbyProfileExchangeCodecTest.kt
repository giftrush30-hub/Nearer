package com.nearer.app

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NearbyProfileExchangeCodecTest {
    @Test
    fun requestRoundTrips() {
        val request = NearbyProfileExchangeCodec.Request("request_123")
        val encoded = NearbyProfileExchangeCodec.encodeRequest(request)
        assertTrue(NearbyProfileExchangeCodec.isRequest(encoded))
        assertEquals(request, NearbyProfileExchangeCodec.decodeRequest(encoded))
    }

    @Test
    fun profileResponseRoundTripsWithPhotoPermissions() {
        val response = NearbyProfileExchangeCodec.Response(
            requestId = "request_456",
            displayName = "Ada",
            avatarId = "orbit",
            bio = "Hello from Nearby",
            photoVisible = true,
            photoSaveAllowed = true,
            photoTransferId = "photo_transfer_1"
        )
        val encoded = NearbyProfileExchangeCodec.encodeResponse(response)
        assertTrue(NearbyProfileExchangeCodec.isResponse(encoded))
        assertEquals(response, NearbyProfileExchangeCodec.decodeResponse(encoded))
    }

    @Test
    fun hiddenPhotoCannotCarrySavePermissionOrTransferId() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            NearbyProfileExchangeCodec.encodeResponse(
                NearbyProfileExchangeCodec.Response(
                    "req", "Ada", "orbit", null, false, true, null
                )
            )
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            NearbyProfileExchangeCodec.encodeResponse(
                NearbyProfileExchangeCodec.Response(
                    "req", "Ada", "orbit", null, false, false, "photo"
                )
            )
        }
    }

    @Test
    fun rejectsTruncatedTrailingAndWrongVersionPackets() {
        val encoded = NearbyProfileExchangeCodec.encodeRequest(
            NearbyProfileExchangeCodec.Request("req")
        )
        org.junit.Assert.assertThrows(IOException::class.java) {
            NearbyProfileExchangeCodec.decodeRequest(encoded.copyOf(encoded.size - 1))
        }
        org.junit.Assert.assertThrows(IOException::class.java) {
            NearbyProfileExchangeCodec.decodeRequest(encoded + byteArrayOf(0))
        }
        val wrongVersion = encoded.copyOf().also { it[4] = 2 }
        org.junit.Assert.assertThrows(IOException::class.java) {
            NearbyProfileExchangeCodec.decodeRequest(wrongVersion)
        }
        assertFalse(NearbyProfileExchangeCodec.isResponse(encoded))
    }

    @Test
    fun rejectsOversizedBio() {
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            NearbyProfileExchangeCodec.encodeResponse(
                NearbyProfileExchangeCodec.Response(
                    "req", "Ada", "orbit", "x".repeat(1025), true, false, null
                )
            )
        }
    }
}
