package com.nearer.app

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * A single item passed to Android's system Sharesheet.
 *
 * The URI must already be exposed by NeaRer's FileProvider with a read grant.
 */
internal data class AppShareAttachment(
    val uri: Uri,
    val mimeType: String
)

/**
 * Builds a truthful Android attachment intent for installed-app packages.
 *
 * Single APKs retain the Android package MIME type. Split packages are ZIP
 * attachments. Mixed selections use a wildcard MIME type rather than mislabelling ZIP files as APKs.
 */
internal object AppShareIntentFactory {
    fun create(context: Context, attachments: List<AppShareAttachment>): Intent {
        val unique = attachments.distinctBy { it.uri }
        require(unique.isNotEmpty()) { "Choose at least one app file to share." }
        require(unique.all { it.mimeType.isNotBlank() }) { "An app attachment has no file type." }

        val uris = unique.map { it.uri }
        val mimeTypes = unique.map { it.mimeType }.distinct()
        return if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = unique.single().mimeType
                putExtra(Intent.EXTRA_STREAM, uris.single())
                clipData = android.content.ClipData.newUri(
                    context.contentResolver,
                    "App installation file",
                    uris.single()
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = if (mimeTypes.size == 1) mimeTypes.single() else "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                clipData = android.content.ClipData.newUri(
                    context.contentResolver,
                    "App installation files",
                    uris.first()
                ).apply {
                    uris.drop(1).forEach { addItem(android.content.ClipData.Item(it)) }
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }
}
