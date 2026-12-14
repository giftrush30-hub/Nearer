package com.nearer.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NearerUpdateManifestTest {
    private fun json(
        product: String = "NeaRer",
        channel: String = "stable",
        url: String? = "https://updates.nearer.test/releases/nearer.apk",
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

    @Test fun acceptsConfiguredHttpsReleaseAndNormalizesDigest() {
        val parsed = NearerUpdateManifest.parse(json(), trustedDownloadHost = "updates.nearer.test")
        assertEquals(15L, parsed.versionCode)
        assertTrue(parsed.hasVerifiedDownload())
        assertEquals("a".repeat(64), parsed.apkSha256)
    }

    @Test fun acceptsManifestWithoutPublishedApk() {
        assertFalse(NearerUpdateManifest.parse(json(url = null, digest = null), trustedDownloadHost = "updates.nearer.test").hasVerifiedDownload())
    }

    @Test fun comparesVersionCodesNumerically() {
        val parsed = NearerUpdateManifest.parse(json(), trustedDownloadHost = "updates.nearer.test")
        assertTrue(parsed.isNewerThan(14))
        assertFalse(parsed.isNewerThan(15))
        assertFalse(parsed.isNewerThan(16))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWrongProduct() { NearerUpdateManifest.parse(json(product = "Other")) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWrongChannel() { NearerUpdateManifest.parse(json(channel = "beta")) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsHttp() { NearerUpdateManifest.parse(json(url = "http://updates.nearer.test/a.apk"), trustedDownloadHost = "updates.nearer.test") }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUntrustedHost() { NearerUpdateManifest.parse(json(url = "https://evil.example/a.apk"), trustedDownloadHost = "updates.nearer.test") }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUserInfoHostSpoofing() {
        NearerUpdateManifest.parse(json(url = "https://updates.nearer.test@evil.example/a.apk"), trustedDownloadHost = "updates.nearer.test")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonApkFile() { NearerUpdateManifest.parse(json(url = "https://updates.nearer.test/a.zip"), trustedDownloadHost = "updates.nearer.test") }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsIncompleteReleaseMetadata() { NearerUpdateManifest.parse(json(digest = null), trustedDownloadHost = "updates.nearer.test") }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMalformedDigest() { NearerUpdateManifest.parse(json(digest = "bad"), trustedDownloadHost = "updates.nearer.test") }
}
