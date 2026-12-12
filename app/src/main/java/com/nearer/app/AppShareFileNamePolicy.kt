package com.nearer.app

/**
 * Gives each exported standalone APK a recognisable, collision-resistant display name.
 * Android share targets commonly use the final path segment as the attachment filename.
 */
internal object AppShareFileNamePolicy {
    fun standaloneApkFileName(label: String, packageName: String, versionCode: Long): String {
        require(packageName.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))) {
            "The app package name is invalid."
        }
        require(versionCode >= 0L) { "The app version is invalid." }

        fun safePart(value: String, fallback: String, maxLength: Int): String =
            value.replace(Regex("[^A-Za-z0-9._-]+"), "_")
                .trim('.', '_', '-')
                .take(maxLength)
                .ifBlank { fallback }

        val safeLabel = safePart(label, "app", 36)
        val safePackage = safePart(packageName, "installed-app", 52)
        return "$safeLabel-$safePackage-v$versionCode.apk"
    }
}
