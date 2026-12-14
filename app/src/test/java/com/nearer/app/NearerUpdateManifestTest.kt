package com.nearer.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NearerUpdateManifestTest {
    private val testDownloadHost = "downloads.nearer.example"

    private fun json(
        product: String = "NeaRer",
        channel: String = "stable",
        url: String? = "https://downloads.nearer.example/releases/nearer.apk",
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

    private fun parse(value: String): NearerUpdateManifest =
        NearerUpdateManifest.parse(value, trustedDownloadHost = testDownloadHost)

    @Test fun acceptsTrustedHttpsReleaseAndNormalizesDigest() {
        val parsed = parse(json())
        assertEquals(15L, parsed.versionCode)
        assertTrue(parsed.hasVerifiedDownload())
        assertEquals("a".repeat(64), parsed.apkSha256)
    }

    @Test fun acceptsManifestWithoutPublishedApk() {
        assertFalse(parse(json(url = null, digest = null)).hasVerifiedDownload())
    }

    @Test fun comparesVersionCodesNumerically() {
        val parsed = parse(json())
        assertTrue(parsed.isNewerThan(14))
        assertFalse(parsed.isNewerThan(15))
        assertFalse(parsed.isNewerThan(16))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWrongProduct() { parse(json(product = "Other")) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWrongChannel() { parse(json(channel = "beta")) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsHttp() { parse(json(url = "http://downloads.nearer.example/a.apk")) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUntrustedHost() { parse(json(url = "https://evil.example/a.apk")) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUserInfoHostSpoofing() {
        parse(json(url = "https://downloads.nearer.example@evil.example/a.apk"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonApkFile() { parse(json(url = "https://downloads.nearer.example/a.zip")) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsIncompleteReleaseMetadata() { parse(json(digest = null)) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMalformedDigest() { parse(json(digest = "bad")) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDownloadUntilAProductionHostIsConfigured() {
        NearerUpdateManifest.parse(json(), trustedDownloadHost = "")
    }
}
