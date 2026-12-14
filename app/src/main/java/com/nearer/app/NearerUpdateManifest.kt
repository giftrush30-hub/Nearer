package com.nearer.app

import org.json.JSONObject
import java.net.URI

/** Strict parser for the public NeaRer stable update manifest. */
internal data class NearerUpdateManifest(
    val product: String,
    val channel: String,
    val versionCode: Long,
    val versionName: String,
    val forceUpdate: Boolean,
    val downloadUrl: String?,
    val apkSha256: String?
) {
    fun isNewerThan(installedVersionCode: Long): Boolean = versionCode > installedVersionCode
    fun hasVerifiedDownload(): Boolean = downloadUrl != null && apkSha256 != null

    companion object {
        fun parse(
            json: String,
            trustedDownloadHost: String = BuildConfig.NEARER_UPDATE_DOWNLOAD_HOST.trim()
        ): NearerUpdateManifest {
            val root = JSONObject(json)
            require(root.optString("product") == "NeaRer") { "Unexpected product" }
            require(root.optString("channel") == "stable") { "Unsupported update channel" }
            val code = root.optLong("versionCode", -1L)
            require(code > 0L) { "Invalid version code" }
            val name = root.optString("versionName").trim()
            require(name.isNotEmpty() && name.length <= 64) { "Invalid version name" }

            val url = root.optString("downloadUrl").takeIf { it.isNotBlank() && it != "null" }
            val digest = root.optString("apkSha256").takeIf { it.isNotBlank() && it != "null" }
            require((url == null) == (digest == null)) { "Incomplete APK release metadata" }

            if (url != null) {
                val uri = runCatching { URI(url) }
                    .getOrElse { throw IllegalArgumentException("Invalid APK URL") }
                require(uri.scheme.equals("https", true)) { "APK URL must use HTTPS" }
                require(trustedDownloadHost.isNotBlank()) { "Official NeaRer update destination is not configured." }
                require(uri.host.equals(trustedDownloadHost, true)) { "APK host is not trusted" }
                require(uri.userInfo == null && uri.port == -1) { "Unsupported APK URL authority" }
                require(uri.path.endsWith(".apk", true)) { "Download must be an APK" }
                require(uri.rawQuery == null && uri.rawFragment == null) { "APK URL must not contain query or fragment" }
                require(Regex("^[a-fA-F0-9]{64}$").matches(digest.orEmpty())) { "Invalid APK SHA-256" }
            }

            return NearerUpdateManifest(
                product = "NeaRer",
                channel = "stable",
                versionCode = code,
                versionName = name,
                forceUpdate = root.optBoolean("forceUpdate", false),
                downloadUrl = url,
                apkSha256 = digest?.lowercase()
            )
        }
    }
}
