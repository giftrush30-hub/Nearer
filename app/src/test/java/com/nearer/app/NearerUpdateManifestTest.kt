package com.nearer.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NearerUpdateManifestTest {
    private fun json(
        product: String = "NeaRer",
        channel: String = "stable",
        url: String? = "https://giftrushglobal.vercel.app/releases/nearer.apk",
        digest: String? = "a".repeat(64)
    ): String = JSONObject()
        .put("product", product)
        .put("channel", channel)
        .put("versionCode", 15)
        .put("versionName", "0.5.6")
        .put("forceUpdate", false)
        .put("downloadUrl", url)
        .put("apkSha256", digest)
        .toString()

    @Test fun acceptsTrustedHttpsReleaseAndNormalizesDigest() {
        val parsed = NearerUpdateManifest.parse(json())
        assertEquals(15L, parsed.versionCode)
        assertTrue(parsed.hasVerifiedDownload())
        assertEquals("a".repeat(64), parsed.apkSha256)
    }

    @Test fun acceptsManifestWithoutPublishedApk() {
        assertFalse(NearerUpdateManifest.parse(json(url = null, digest = null)).hasVerifiedDownload())
    }

    @Test fun comparesVersionCodesNumerically() {
        val parsed = NearerUpdateManifest.parse(json())
        assertTrue(parsed.isNewerThan(14))
        assertFalse(parsed.isNewerThan(15))
        assertFalse(parsed.isNewerThan(16))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWrongProduct() { NearerUpdateManifest.parse(json(product = "Other")) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWrongChannel() { NearerUpdateManifest.parse(json(channel = "beta")) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsHttp() { NearerUpdateManifest.parse(json(url = "http://giftrushglobal.vercel.app/a.apk")) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUntrustedHost() { NearerUpdateManifest.parse(json(url = "https://evil.example/a.apk")) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUserInfoHostSpoofing() {
        NearerUpdateManifest.parse(json(url = "https://giftrushglobal.vercel.app@evil.example/a.apk"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonApkFile() { NearerUpdateManifest.parse(json(url = "https://giftrushglobal.vercel.app/a.zip")) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsIncompleteReleaseMetadata() { NearerUpdateManifest.parse(json(digest = null)) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMalformedDigest() { NearerUpdateManifest.parse(json(digest = "bad")) }
}
