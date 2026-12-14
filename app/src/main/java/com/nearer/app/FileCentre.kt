package com.nearer.app

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Size
import android.os.Build
import android.provider.MediaStore
import android.provider.DocumentsContract
import android.Manifest
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Drawable
import androidx.core.content.FileProvider
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Load a bounded preview for a media tile. Android 10+ uses the platform thumbnail
 * API; older Android versions decode image files with sampling so a large camera
 * photo is never fully decoded just to fill a small grid tile.
 */
private fun loadFileCentreThumbnail(context: Context, item: FileCentreItem): androidx.compose.ui.graphics.ImageBitmap? {
    val uri = item.uri ?: return null
    val mime = item.mimeType.orEmpty()
    return runCatching {
        val platformThumbnail = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                context.contentResolver.loadThumbnail(uri, Size(360, 360), null)
            }.getOrNull()
        } else null

        val bitmap = platformThumbnail ?: if (mime.startsWith("image/") || item.category == FileCentreCategory.PICTURES) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                null
            } else {
                var sampleSize = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= 360) {
                    sampleSize *= 2
                }
                val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                context.contentResolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, options)
                }
            }
        } else null

        bitmap?.let { decoded ->
            val longestEdge = maxOf(decoded.width, decoded.height)
            if (longestEdge > 480) {
                val scale = 480f / longestEdge.toFloat()
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                ).asImageBitmap()
            } else decoded.asImageBitmap()
        }
    }.getOrNull()
}

internal enum class FileCentreCategory(val label: String) {
    ALL_FILES("All files"), PICTURES("Photos"), VIDEOS("Videos"), MUSIC("Music"), APPS("Apps"),
    DOCUMENTS("Documents"), DOWNLOADS("Downloads"), OTHER("Other files"), CONTACTS("Contacts"), FAVOURITES("Saved"), RECENT("Recent")
}

internal data class FileCentreItem(
    val id: String,
    val name: String,
    val category: FileCentreCategory,
    val uri: Uri? = null,
    val sizeBytes: Long = 0L,
    val modifiedSeconds: Long = 0L,
    val mimeType: String? = null,
    val packageName: String? = null,
    val contactId: String? = null
)

internal object AndroidFileCatalog {
    fun mediaPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )
        Build.VERSION.SDK_INT >= 33 -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO
        )
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    fun mediaPermissionsFor(category: FileCentreCategory): Array<String> {
        if (Build.VERSION.SDK_INT < 33) return arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        return when (category) {
            FileCentreCategory.PICTURES -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES).let {
                if (Build.VERSION.SDK_INT >= 34) it + Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED else it
            }
            FileCentreCategory.VIDEOS -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO).let {
                if (Build.VERSION.SDK_INT >= 34) it + Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED else it
            }
            FileCentreCategory.MUSIC -> arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
            else -> mediaPermissions()
        }
    }

    fun hasMediaAccess(context: Context, category: FileCentreCategory): Boolean {
        if (category in listOf(
                FileCentreCategory.APPS,
                FileCentreCategory.DOCUMENTS,
                FileCentreCategory.DOWNLOADS,
                FileCentreCategory.OTHER,
                FileCentreCategory.CONTACTS,
                FileCentreCategory.FAVOURITES,
                FileCentreCategory.RECENT
            )
        ) return true
        if (Build.VERSION.SDK_INT < 33) {
            return context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
        val required = when (category) {
            FileCentreCategory.PICTURES -> listOf(Manifest.permission.READ_MEDIA_IMAGES)
            FileCentreCategory.VIDEOS -> listOf(Manifest.permission.READ_MEDIA_VIDEO)
            FileCentreCategory.MUSIC -> listOf(Manifest.permission.READ_MEDIA_AUDIO)
            FileCentreCategory.ALL_FILES -> listOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO
            )
            else -> return true
        }
        val granted = required.any { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
        val selectedVisualAccess = Build.VERSION.SDK_INT >= 34 &&
            category in listOf(FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS, FileCentreCategory.ALL_FILES) &&
            context.checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
        return granted || selectedVisualAccess
    }

    /**
     * Use Android's synthetic external volume on Android 10+ so the library
     * includes media on every currently attached shared-storage volume, not
     * only the primary phone storage. Older Android versions retain their
     * supported external collection URIs.
     */
    internal fun mediaCollectionUri(category: FileCentreCategory, sdkInt: Int = Build.VERSION.SDK_INT): Uri? {
        return when (category) {
            FileCentreCategory.PICTURES -> if (sdkInt >= Build.VERSION_CODES.Q)
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            FileCentreCategory.VIDEOS -> if (sdkInt >= Build.VERSION_CODES.Q)
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            FileCentreCategory.MUSIC -> if (sdkInt >= Build.VERSION_CODES.Q)
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            else -> null
        }
    }

    internal data class MediaScanReport(
        val items: List<FileCentreItem>,
        val unavailableCategories: Set<FileCentreCategory>,
        val failedCategories: Set<FileCentreCategory>
    ) {
        fun userMessage(): String {
            val unavailable = unavailableCategories.isNotEmpty()
            val failed = failedCategories.isNotEmpty()
            return when {
                failed && unavailable && items.isEmpty() -> "Some media categories could not be read and others are not accessible yet. Check access and try again."
                failed && items.isEmpty() -> "NeaRer couldn't read your phone's media library. Check storage access or try again."
                failed && (unavailable || items.isNotEmpty()) -> "Some files loaded, but another media category couldn't be read. Check access and try again."
                unavailable && items.isEmpty() -> "Allow access to the media categories you want to browse. You can still choose documents and share installed apps."
                unavailable -> "Showing the media you allowed. Allow access to see more photos, videos or music."
                items.isEmpty() -> "No accessible photos, videos or music were found yet."
                else -> "Showing accessible photos, videos and music on this phone."
            }
        }
    }

    fun scanMedia(context: Context, onlyCategory: FileCentreCategory? = null): List<FileCentreItem> =
        scanMediaReport(context, onlyCategory).items

    internal fun scanMediaReport(context: Context, onlyCategory: FileCentreCategory? = null): MediaScanReport {
        val resolver = context.contentResolver
        val result = ArrayList<FileCentreItem>()
        val unavailable = linkedSetOf<FileCentreCategory>()
        val failed = linkedSetOf<FileCentreCategory>()
        val requested = listOf(FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC)
            .filter { onlyCategory == null || onlyCategory == FileCentreCategory.ALL_FILES || it == onlyCategory }
        val collections = requested.map { category ->
            Triple(mediaCollectionUri(category), category, when (category) {
                FileCentreCategory.PICTURES -> MediaStore.Images.Media._ID
                FileCentreCategory.VIDEOS -> MediaStore.Video.Media._ID
                else -> MediaStore.Audio.Media._ID
            })
        }
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE
        )
        collections.forEach { (collection, category, _) ->
            if (!hasMediaAccess(context, category)) {
                unavailable.add(category)
                return@forEach
            }
            if (collection == null) {
                failed.add(category)
                return@forEach
            }
            try {
                val cursor = resolver.query(
                    collection, projection, null, null,
                    "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
                )
                if (cursor == null) {
                    failed.add(category)
                    return@forEach
                }
                cursor.use {
                    val idColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val nameColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    val sizeColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                    val dateColumn = it.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                    val mimeColumn = it.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                    while (it.moveToNext()) {
                        val mediaId = it.getLong(idColumn)
                        val name = it.getString(nameColumn) ?: "Unnamed file"
                        val uri = ContentUris.withAppendedId(collection, mediaId)
                        result += FileCentreItem(
                            id = uri.toString(), name = name, category = category, uri = uri,
                            sizeBytes = it.getLong(sizeColumn).coerceAtLeast(0L),
                            modifiedSeconds = it.getLong(dateColumn).coerceAtLeast(0L),
                            mimeType = if (mimeColumn >= 0) it.getString(mimeColumn) else null
                        )
                    }
                }
            } catch (_: SecurityException) {
                unavailable.add(category)
            } catch (_: RuntimeException) {
                failed.add(category)
            }
        }
        return MediaScanReport(
            items = result.sortedByDescending { it.modifiedSeconds },
            unavailableCategories = unavailable,
            failedCategories = failed
        )
    }

    /** Traverse only a folder tree explicitly approved by the user. */
    fun scanFolderTree(context: Context, treeUri: Uri, categoryOverride: FileCentreCategory? = null): List<FileCentreItem> {
        val resolver = context.contentResolver
        val results = ArrayList<FileCentreItem>()
        val pending = ArrayDeque<Pair<String, Int>>()
        val visited = HashSet<String>()
        val rootId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return emptyList()
        pending.add(rootId to 0)
        while (pending.isNotEmpty() && results.size < 5000) {
            val (parentId, depth) = pending.removeFirst()
            if (depth > 12 || !visited.add(parentId)) continue
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
            try {
                resolver.query(childrenUri, arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
                ), null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val dateCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    while (cursor.moveToNext() && results.size < 5000) {
                        if (idCol < 0 || nameCol < 0 || mimeCol < 0) continue
                        val documentId = cursor.getString(idCol) ?: continue
                        val name = cursor.getString(nameCol) ?: "Unnamed file"
                        val mime = cursor.getString(mimeCol)
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            pending.add(documentId to depth + 1)
                            continue
                        }
                        val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
                        val detectedCategory = when {
                            mime?.startsWith("image/") == true -> FileCentreCategory.PICTURES
                            mime?.startsWith("video/") == true -> FileCentreCategory.VIDEOS
                            mime?.startsWith("audio/") == true -> FileCentreCategory.MUSIC
                            mime == "application/vnd.android.package-archive" -> FileCentreCategory.APPS
                            mime?.contains("pdf") == true || mime?.contains("word") == true ||
                                mime?.contains("sheet") == true || mime?.startsWith("text/") == true -> FileCentreCategory.DOCUMENTS
                            else -> FileCentreCategory.OTHER
                        }
                        val category = categoryOverride ?: detectedCategory
                        results += FileCentreItem(
                            id = uri.toString(), name = name, category = category, uri = uri,
                            sizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L,
                            modifiedSeconds = if (dateCol >= 0 && !cursor.isNull(dateCol)) (cursor.getLong(dateCol) / 1000L).coerceAtLeast(0L) else 0L,
                            mimeType = mime
                        )
                    }
                }
            } catch (_: SecurityException) {
            } catch (_: RuntimeException) {
            }
        }
        return results
    }

    fun isCachedItemAvailable(context: Context, item: FileCentreItem): Boolean {
        if (item.category == FileCentreCategory.APPS) {
            val packageName = item.packageName ?: return false
            return runCatching {
                context.packageManager.getApplicationInfo(packageName, 0)
                true
            }.getOrDefault(false)
        }
        val uri = item.uri ?: return false
        return runCatching {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { it.moveToFirst() } ?: false
        }.getOrDefault(false)
    }

    fun installedApps(context: Context): List<FileCentreItem> {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return try {
            context.packageManager.queryIntentActivities(launcher, 0)
                .asSequence()
                .mapNotNull { resolve ->
                    val info = resolve.activityInfo?.applicationInfo ?: return@mapNotNull null
                    val label = runCatching { context.packageManager.getApplicationLabel(info).toString() }.getOrNull()
                        ?.takeIf { it.isNotBlank() } ?: info.packageName
                    FileCentreItem(
                        id = "app:${info.packageName}",
                        name = label,
                        category = FileCentreCategory.APPS,
                        packageName = info.packageName
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.name.lowercase(Locale.getDefault()) }
                .toList()
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    fun scanContacts(context: Context): List<FileCentreItem> {
        val resolver = context.contentResolver
        val results = ArrayList<FileCentreItem>()
        val projection = arrayOf(android.provider.ContactsContract.Contacts._ID, android.provider.ContactsContract.Contacts.DISPLAY_NAME)
        resolver.query(android.provider.ContactsContract.Contacts.CONTENT_URI, projection, null, null,
            android.provider.ContactsContract.Contacts.DISPLAY_NAME + " COLLATE NOCASE ASC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(android.provider.ContactsContract.Contacts._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(android.provider.ContactsContract.Contacts.DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val id = cursor.getString(idColumn) ?: continue
                val name = cursor.getString(nameColumn)?.takeIf { it.isNotBlank() } ?: "Unnamed contact"
                results.add(FileCentreItem(id = "contact:" + id, name = name, category = FileCentreCategory.CONTACTS,
                    mimeType = "text/vcard", contactId = id))
            }
        }
        return results
    }

    fun exportContactsBundle(context: Context, contacts: List<FileCentreItem>): FileCentreItem {
        require(contacts.isNotEmpty()) { "Select at least one contact." }
        val resolver = context.contentResolver
        val outputDir = java.io.File(context.cacheDir, "nearer-share").apply { mkdirs() }
        val output = java.io.File.createTempFile("nearer-contacts-", ".vcf", outputDir)
        output.bufferedWriter(Charsets.UTF_8).use { writer ->
            contacts.forEach { item ->
                val id = requireNotNull(item.contactId) { "A selected contact is unavailable." }
                val phoneNumbers = ArrayList<String>()
                resolver.query(
                    android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER),
                    android.provider.ContactsContract.CommonDataKinds.Phone.CONTACT_ID + "=?",
                    arrayOf(id),
                    null
                )?.use { cursor ->
                    val column = cursor.getColumnIndexOrThrow(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (cursor.moveToNext()) {
                        cursor.getString(column)?.takeIf { it.isNotBlank() }?.let { phoneNumbers.add(it) }
                    }
                }
                val emailAddresses = ArrayList<String>()
                resolver.query(
                    android.provider.ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                    arrayOf(android.provider.ContactsContract.CommonDataKinds.Email.ADDRESS),
                    android.provider.ContactsContract.CommonDataKinds.Email.CONTACT_ID + "=?",
                    arrayOf(id),
                    null
                )?.use { cursor ->
                    val column = cursor.getColumnIndexOrThrow(android.provider.ContactsContract.CommonDataKinds.Email.ADDRESS)
                    while (cursor.moveToNext()) {
                        cursor.getString(column)?.takeIf { it.isNotBlank() }?.let { emailAddresses.add(it) }
                    }
                }
                writer.append(VCardFormatPolicy.create(item.name, phoneNumbers, emailAddresses))
            }
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", output)
        return FileCentreItem(
            id = uri.toString(),
            name = if (contacts.size == 1) contacts.first().name + ".vcf" else contacts.size.toString() + " contacts.vcf",
            category = FileCentreCategory.CONTACTS,
            uri = uri,
            sizeBytes = output.length(),
            modifiedSeconds = System.currentTimeMillis() / 1000L,
            mimeType = "text/vcard"
        )
    }

    fun appIcon(context: Context, packageName: String): Drawable? =
        runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()

    
    fun exportAppBundle(context: Context, item: FileCentreItem): FileCentreItem {
        val packageName = requireNotNull(item.packageName) { "This item is not an installed app." }
        val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
        val baseApk = java.io.File(appInfo.sourceDir)
        require(baseApk.isFile) { "The app's base APK is unavailable." }
        val splitApks = appInfo.splitSourceDirs.orEmpty().map { java.io.File(it) }.filter { it.isFile }
        val outputDir = java.io.File(context.cacheDir, "nearer-share").apply { mkdirs() }
        val safePackage = packageName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        // Keep each export separate so a later export cannot overwrite a bundle being shared.
        val output = java.io.File.createTempFile("$safePackage-", "-app-bundle.zip", outputDir)
        ZipOutputStream(output.outputStream().buffered()).use { zip ->
            // APK entries are already compressed; avoid wasting CPU recompressing them.
            // APK files are already compressed; avoid spending CPU recompressing them.
            zip.setLevel(0)
            fun addApk(file: java.io.File, entryName: String) {
                zip.putNextEntry(ZipEntry(entryName))
                file.inputStream().buffered().use { input -> input.copyTo(zip, 64 * 1024) }
                zip.closeEntry()
            }
            addApk(baseApk, "base.apk")
            splitApks.forEachIndexed { index, file ->
                val safeName = file.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                addApk(file, "splits/${index + 1}-$safeName")
            }
            zip.putNextEntry(ZipEntry("INSTALLATION.txt"))
            zip.write(("NeaRer app bundle for $packageName\n" +
                "Contains base.apk and ${splitApks.size} split APK file(s).\n" +
                "Install with a compatible split-APK installer. Do not install only base.apk when split APKs are present.\n" +
                "Private app data, accounts and settings are not included.\n").toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", output)
        return item.copy(
            id = uri.toString(),
            name = item.name + " • App bundle",
            uri = uri,
            sizeBytes = output.length(),
            modifiedSeconds = System.currentTimeMillis() / 1000L,
            mimeType = "application/zip"
        )
    }

    fun openPreview(context: Context, item: FileCentreItem): Boolean {
        val uri = item.uri ?: return false
        val mime = item.mimeType?.takeIf { it.isNotBlank() } ?: when (item.category) {
            FileCentreCategory.PICTURES -> "image/*"
            FileCentreCategory.VIDEOS -> "video/*"
            FileCentreCategory.MUSIC -> "audio/*"
            else -> "*/*"
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Open ${item.name}"))
            true
        }.getOrDefault(false)
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "Size unavailable"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024.0 && unit < units.lastIndex) {
            value /= 1024.0
            unit++
        }
        return String.format(Locale.getDefault(), if (unit == 0) "%.0f %s" else "%.1f %s", value, units[unit])
    }


    fun formatModified(seconds: Long): String {
        if (seconds <= 0L) return "Date unavailable"
        return java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, Locale.getDefault())
            .format(java.util.Date(seconds * 1000L))
    }

    fun formatType(item: FileCentreItem): String {
        val subtype = item.mimeType?.substringAfter("/", "")?.substringBefore(";")
        if (!subtype.isNullOrBlank() && subtype != "*") return subtype.uppercase(Locale.getDefault())
        return when (item.category) {
            FileCentreCategory.ALL_FILES -> "FILE"
            FileCentreCategory.PICTURES -> "IMAGE"
            FileCentreCategory.VIDEOS -> "VIDEO"
            FileCentreCategory.MUSIC -> "AUDIO"
            FileCentreCategory.APPS -> "APP"
            FileCentreCategory.CONTACTS -> "CONTACT"
            FileCentreCategory.DOCUMENTS -> "DOCUMENT"
            FileCentreCategory.DOWNLOADS -> "DOWNLOAD"
            FileCentreCategory.OTHER -> "FILE"
            FileCentreCategory.FAVOURITES -> "FAVOURITE"
            FileCentreCategory.RECENT -> "RECENT"
        }
    }
}

@Composable
internal fun FileCentreScreen(
    connected: Boolean,
    initialCategory: FileCentreCategory = FileCentreCategory.ALL_FILES,
    onSendFiles: (List<Uri>) -> Unit,
    onSendFilesWithPreview: (List<Uri>, Uri?) -> Unit = { uris, _ -> onSendFiles(uris) },
    onFindNearby: () -> Unit,
    onBackToShareHome: () -> Unit = {},
    externalShareUris: List<Uri>,
    onExternalShareConsumed: () -> Unit,
    activeTransferName: String = "",
    transferPreviewUri: Uri? = null,
    transferProgress: Float = 0f,
    transferStatus: String = "",
    transferIsIncoming: Boolean = false,
    transferCurrentBytes: Long = 0L,
    transferTotalBytes: Long = 0L,
    transferCurrentRate: Long = 0L,
    transferAverageRate: Long = 0L,
    transferPeakRate: Long = 0L,
    transferPaused: Boolean = false,
    canPauseTransfer: Boolean = false,
    canResumeTransfer: Boolean = false,
    onPauseTransfer: () -> Unit = {},
    onResumeTransfer: () -> Unit = {},
    groupProgress: List<SharePeerProgress> = emptyList(),
    onPauseGroupTransfer: (String) -> Unit = {},
    onResumeGroupTransfer: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items = remember { mutableStateListOf<FileCentreItem>() }
    val selected = remember(context) {
        mutableStateListOf<String>().apply {
            addAll(
                context.getSharedPreferences("nearer_file_centre", Context.MODE_PRIVATE)
                    .getStringSet("selected_items", emptySet()).orEmpty()
            )
        }
    }
    LaunchedEffect(selected.toList()) {
        context.getSharedPreferences("nearer_file_centre", Context.MODE_PRIVATE)
            .edit().putStringSet("selected_items", selected.toSet()).apply()
    }
    val favouriteIds = remember { mutableStateListOf<String>() }
    val recentIds = remember { mutableStateListOf<String>() }
    val primaryCategories = listOf(
        FileCentreCategory.ALL_FILES,
        FileCentreCategory.PICTURES,
        FileCentreCategory.VIDEOS,
        FileCentreCategory.MUSIC,
        FileCentreCategory.APPS
    )
    val secondaryCategories = listOf(
        FileCentreCategory.DOCUMENTS,
        FileCentreCategory.DOWNLOADS,
        FileCentreCategory.OTHER,
        FileCentreCategory.CONTACTS,
        FileCentreCategory.FAVOURITES,
        FileCentreCategory.RECENT
    )
    var category by remember(initialCategory) { mutableStateOf(initialCategory) }
    var showMoreCategories by remember(initialCategory) {
        mutableStateOf(initialCategory in secondaryCategories)
    }
    var search by remember { mutableStateOf("") }
    // Keep composition and thumbnail work bounded for very large phone libraries.
    var displayLimit by remember { mutableStateOf(60) }
    var sortMode by remember { mutableStateOf("Recent") }
    var showSortOptions by remember { mutableStateOf(false) }
    var showBasketItems by remember { mutableStateOf(false) }
    var showReview by remember { mutableStateOf(false) }

    BackHandler(enabled = showBasketItems || showSortOptions) {
        when {
            showBasketItems -> showBasketItems = false
            showSortOptions -> showSortOptions = false
        }
    }
    var loading by remember { mutableStateOf(false) }
    // The initial catalogue load already indexes all permitted media. Track it
    // so the category effect does not launch a second overlapping MediaStore scan.
    var initialCatalogReady by remember { mutableStateOf(false) }
    var lastMediaScanCategory by remember { mutableStateOf<FileCentreCategory?>(null) }
    var refreshRequested by remember { mutableStateOf(0) }
    val hasAccess = AndroidFileCatalog.hasMediaAccess(context, category)
    var notice by remember { mutableStateOf("Your phone's accessible media and apps will appear here.") }
    LaunchedEffect(Unit) {
        val saved = context.getSharedPreferences("nearer_file_centre", Context.MODE_PRIVATE)
            .getStringSet("favourites", emptySet()).orEmpty()
        favouriteIds.addAll(saved)
        val savedRecent = context.getSharedPreferences("nearer_file_centre", Context.MODE_PRIVATE)
            .getString("recent_files_order", "").orEmpty()
        recentIds.addAll(savedRecent.split("\n").filter { it.isNotBlank() }.take(100))

        // SAF tree grants survive process restarts. Re-scan only roots NeaRer
        // previously received a persistable read grant for; stale grants are pruned.
        val preferences = context.getSharedPreferences("nearer_file_centre", Context.MODE_PRIVATE)
        val savedRoots = preferences.getStringSet("folder_roots", emptySet()).orEmpty().toSet()
        val validRoots = context.contentResolver.persistedUriPermissions
            .filter { it.isReadPermission }
            .map { it.uri.toString() }
            .toSet()
        val rootsToKeep = savedRoots.intersect(validRoots)
        if (rootsToKeep != savedRoots) {
            preferences.edit().putStringSet("folder_roots", rootsToKeep).apply()
        }
        val savedDocuments = preferences.getStringSet("picked_document_uris", emptySet()).orEmpty().toSet()
        val persistedReads = context.contentResolver.persistedUriPermissions
            .filter { it.isReadPermission }
            .map { it.uri.toString() }
            .toSet()
        val documentsToKeep = savedDocuments.intersect(persistedReads)
        if (documentsToKeep != savedDocuments) {
            preferences.edit().putStringSet("picked_document_uris", documentsToKeep).apply()
        }
        if (rootsToKeep.isNotEmpty() || documentsToKeep.isNotEmpty()) {
            loading = true
            val restored = withContext(Dispatchers.IO) {
                val folderItems = rootsToKeep.flatMap { root ->
                    runCatching { AndroidFileCatalog.scanFolderTree(context, Uri.parse(root)) }
                        .getOrDefault(emptyList())
                }
                val documentItems = documentsToKeep.mapNotNull { rawUri ->
                    runCatching {
                        val uri = Uri.parse(rawUri)
                        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected file"
                        var size = 0L
                        context.contentResolver.query(
                            uri,
                            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE),
                            null, null, null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val nameColumn = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                                val sizeColumn = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                                if (nameColumn >= 0) name = cursor.getString(nameColumn) ?: name
                                if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) size = cursor.getLong(sizeColumn).coerceAtLeast(0L)
                            }
                        }
                        val mime = context.contentResolver.getType(uri)
                        val restoredCategory = when {
                            mime?.startsWith("image/") == true -> FileCentreCategory.PICTURES
                            mime?.startsWith("video/") == true -> FileCentreCategory.VIDEOS
                            mime?.startsWith("audio/") == true -> FileCentreCategory.MUSIC
                            mime == "application/vnd.android.package-archive" -> FileCentreCategory.APPS
                            mime?.contains("pdf") == true || mime?.contains("word") == true ||
                                mime?.contains("sheet") == true || mime?.startsWith("text/") == true -> FileCentreCategory.DOCUMENTS
                            else -> FileCentreCategory.OTHER
                        }
                        FileCentreItem(
                            id = uri.toString(), name = name, category = restoredCategory,
                            uri = uri, sizeBytes = size, mimeType = mime
                        )
                    }.getOrNull()
                }
                (folderItems + documentItems).distinctBy { it.id }
            }
            restored.forEach { found ->
                if (items.none { it.id == found.id }) items.add(found)
            }
            loading = false
            if (restored.isNotEmpty()) {
                notice = "${restored.size} file(s) from your saved folders and documents are available again."
            }
        }
    }
    val markRecent: (String) -> Unit = { id ->
        recentIds.remove(id)
        recentIds.add(0, id)
        while (recentIds.size > 100) recentIds.removeAt(recentIds.lastIndex)
        context.getSharedPreferences("nearer_file_centre", Context.MODE_PRIVATE)
            .edit().putString("recent_files_order", recentIds.joinToString("\n")).apply()
    }

    val toggleFavourite: (String) -> Unit = { id ->
        if (id in favouriteIds) favouriteIds.remove(id) else favouriteIds.add(id)
        context.getSharedPreferences("nearer_file_centre", Context.MODE_PRIVATE)
            .edit().putStringSet("favourites", favouriteIds.toSet()).apply()
    }

    val contactPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            loading = true
            scope.launch {
                val contacts = withContext(Dispatchers.IO) { runCatching { AndroidFileCatalog.scanContacts(context) }.getOrDefault(emptyList()) }
                items.removeAll { it.category == FileCentreCategory.CONTACTS }
                items.addAll(contacts)
                loading = false
                notice = "Loaded " + contacts.size + " contacts. Select the people you want to share."
            }
        } else notice = "Contacts permission was not granted. Your contacts remain private."
    }

    LaunchedEffect(externalShareUris) {
        if (externalShareUris.isNotEmpty()) {
            loading = true
            val imported = withContext(Dispatchers.IO) {
                externalShareUris.distinct().mapNotNull { uri ->
                    runCatching {
                        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Shared file"
                        var size = 0L
                        context.contentResolver.query(
                            uri,
                            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE),
                            null, null, null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val nameColumn = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                                val sizeColumn = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                                if (nameColumn >= 0) name = cursor.getString(nameColumn)?.takeIf { it.isNotBlank() } ?: name
                                if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) size = cursor.getLong(sizeColumn).coerceAtLeast(0L)
                            }
                        }
                        val mime = context.contentResolver.getType(uri)
                        val fileCategory = when {
                            mime?.startsWith("image/") == true -> FileCentreCategory.PICTURES
                            mime?.startsWith("video/") == true -> FileCentreCategory.VIDEOS
                            mime?.startsWith("audio/") == true -> FileCentreCategory.MUSIC
                            mime == "application/vnd.android.package-archive" -> FileCentreCategory.APPS
                            mime?.contains("pdf") == true || mime?.contains("word") == true ||
                                mime?.contains("sheet") == true || mime?.startsWith("text/") == true -> FileCentreCategory.DOCUMENTS
                            else -> FileCentreCategory.OTHER
                        }
                        FileCentreItem(id = uri.toString(), name = name, category = fileCategory,
                            uri = uri, sizeBytes = size, mimeType = mime)
                    }.getOrNull()
                }
            }
            imported.forEach { item ->
                if (items.none { it.id == item.id }) items.add(item)
                if (item.id !in selected) selected.add(item.id)
                markRecent(item.id)
            }
            category = FileCentreCategory.RECENT
            loading = false
            notice = if (imported.isEmpty()) {
                "NeaRer could not access the files shared by the other app. Choose them again."
            } else {
                imported.size.toString() + " file(s) added to your basket. Review them to send to a nearby NeaRer phone or share through WhatsApp, Telegram, Bluetooth and other apps."
            }
            onExternalShareConsumed()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (AndroidFileCatalog.hasMediaAccess(context, category)) {
            loading = true
            scope.launch {
                val requestedCategory = category
                val report = withContext(Dispatchers.IO) { AndroidFileCatalog.scanMediaReport(context, requestedCategory) }
                val media = report.items
                val refreshedCategories = if (requestedCategory == FileCentreCategory.ALL_FILES) {
                    setOf(FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC)
                } else setOf(requestedCategory)
                items.removeAll { it.category in refreshedCategories }
                items.addAll(media)
                val snapshot = items.toList()
                withContext(Dispatchers.IO) { FileCentreIndexCache.write(context, snapshot) }
                loading = false
                notice = report.userMessage()
            }
        } else {
            notice = "Media access was not granted. You can still browse installed apps and choose documents manually."
        }
    }
    val documentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val pickedCategory = category
            val pickedItems = uris.map { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val persistableReadGranted = context.contentResolver.persistedUriPermissions.any {
                    it.uri == uri && it.isReadPermission
                }
                if (persistableReadGranted) {
                    val preferences = context.getSharedPreferences("nearer_file_centre", Context.MODE_PRIVATE)
                    val savedUris = preferences.getStringSet("picked_document_uris", emptySet()).orEmpty().toMutableSet()
                    savedUris.add(uri.toString())
                    preferences.edit().putStringSet("picked_document_uris", savedUris).apply()
                }
                var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected file"
                var sizeBytes = 0L
                runCatching {
                    context.contentResolver.query(uri, arrayOf(
                        android.provider.OpenableColumns.DISPLAY_NAME,
                        android.provider.OpenableColumns.SIZE
                    ), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                            if (nameIndex >= 0) displayName = cursor.getString(nameIndex) ?: displayName
                            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) sizeBytes = cursor.getLong(sizeIndex).coerceAtLeast(0L)
                        }
                    }
                }
                val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                val resolvedCategory = if (pickedCategory == FileCentreCategory.DOCUMENTS || pickedCategory == FileCentreCategory.OTHER) {
                    when {
                        mimeType?.startsWith("image/") == true -> FileCentreCategory.PICTURES
                        mimeType?.startsWith("video/") == true -> FileCentreCategory.VIDEOS
                        mimeType?.startsWith("audio/") == true -> FileCentreCategory.MUSIC
                        mimeType == "application/vnd.android.package-archive" -> FileCentreCategory.APPS
                        mimeType?.contains("pdf") == true || mimeType?.contains("word") == true ||
                            mimeType?.contains("sheet") == true || mimeType?.contains("text") == true -> FileCentreCategory.DOCUMENTS
                        else -> pickedCategory
                    }
                } else pickedCategory
                FileCentreItem(
                    id = uri.toString(),
                    name = displayName,
                    category = resolvedCategory,
                    uri = uri,
                    sizeBytes = sizeBytes,
                    mimeType = mimeType
                )
            }
            pickedItems.forEach { picked ->
                if (items.none { it.id == picked.id }) items.add(picked)
                if (picked.id !in selected) selected.add(picked.id)
                markRecent(picked.id)
            }
            notice = "${pickedItems.size} file(s) added to your selection basket."
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            val grantSaved = runCatching {
                context.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                context.contentResolver.persistedUriPermissions.any {
                    it.uri == treeUri && it.isReadPermission
                }
            }.getOrDefault(false)
            if (grantSaved) {
                val preferences = context.getSharedPreferences("nearer_file_centre", Context.MODE_PRIVATE)
                val roots = preferences.getStringSet("folder_roots", emptySet()).orEmpty().toMutableSet()
                roots.add(treeUri.toString())
                preferences.edit().putStringSet("folder_roots", roots).apply()
            }
            loading = true
            notice = "Reading the folder you approved…"
            scope.launch {
                val folderItems = withContext(Dispatchers.IO) {
                    AndroidFileCatalog.scanFolderTree(context, treeUri, category.takeIf { it == FileCentreCategory.DOWNLOADS })
                }
                folderItems.forEach { found ->
                    if (items.none { it.id == found.id }) items.add(found)
                    markRecent(found.id)
                }
                loading = false
                notice = if (folderItems.isEmpty()) "No shareable files were found in that folder."
                    else "${folderItems.size} file(s) found in the selected folder. Select the files you want to send."
            }
        }
    }

    LaunchedEffect(Unit) {
        // Paint the last known catalogue first. Each cached media category is
        // re-authorized before it is shown; the cache never grants file access.
        val cachedCatalog = withContext(Dispatchers.IO) { FileCentreIndexCache.read(context) }
        val permittedCached = withContext(Dispatchers.IO) {
            cachedCatalog.take(500).filter { item ->
                (item.category == FileCentreCategory.APPS ||
                    AndroidFileCatalog.hasMediaAccess(context, item.category)) &&
                    AndroidFileCatalog.isCachedItemAvailable(context, item)
            }
        }
        if (permittedCached.isNotEmpty()) {
            val cachedCategories = setOf(
                FileCentreCategory.APPS,
                FileCentreCategory.PICTURES,
                FileCentreCategory.VIDEOS,
                FileCentreCategory.MUSIC
            )
            items.removeAll { it.category in cachedCategories }
            items.addAll(permittedCached)
            notice = "Showing your recent library while NeaRer refreshes the phone index."
        }
        loading = permittedCached.isEmpty()

        // Refresh in the background so first paint is not blocked by a full
        // MediaStore and installed-app scan on every app launch.
        val apps = withContext(Dispatchers.IO) { AndroidFileCatalog.installedApps(context) }
        items.removeAll { it.category == FileCentreCategory.APPS }
        items.addAll(apps)
        if (AndroidFileCatalog.hasMediaAccess(context, category)) {
            val report = withContext(Dispatchers.IO) { AndroidFileCatalog.scanMediaReport(context) }
            val media = report.items
            items.removeAll {
                it.category == FileCentreCategory.PICTURES ||
                    it.category == FileCentreCategory.VIDEOS ||
                    it.category == FileCentreCategory.MUSIC
            }
            items.addAll(media)
            lastMediaScanCategory = category
            notice = report.userMessage()
        } else {
            lastMediaScanCategory = null
            notice = "Allow media access to show pictures, videos and music. Your installed apps are already listed."
        }
        val snapshot = items.toList()
        withContext(Dispatchers.IO) { FileCentreIndexCache.write(context, snapshot) }
        loading = false
        initialCatalogReady = true
    }

    LaunchedEffect(category, search, sortMode) { displayLimit = 60 }

    // A deliberate refresh is available after the user adds files, changes
    // Android media access, or returns to Share after moving files on the phone.
    // Keep the refresh on the same catalog path as startup so grid and list
    // views always receive the same indexed items.
    LaunchedEffect(refreshRequested) {
        if (refreshRequested == 0) return@LaunchedEffect
        loading = true
        notice = "Refreshing your phone's files…"
        val appsResult = withContext(Dispatchers.IO) {
            runCatching { AndroidFileCatalog.installedApps(context) }
        }
        val report = withContext(Dispatchers.IO) {
            runCatching { AndroidFileCatalog.scanMediaReport(context) }.getOrElse {
                AndroidFileCatalog.MediaScanReport(
                    items = emptyList(),
                    unavailableCategories = emptySet(),
                    failedCategories = setOf(
                        FileCentreCategory.PICTURES,
                        FileCentreCategory.VIDEOS,
                        FileCentreCategory.MUSIC
                    )
                )
            }
        }
        // Replace only categories that were actually refreshed. If Android
        // temporarily denies access or a provider scan fails, retain the last
        // known-good entries instead of making the user's library disappear.
        val refreshedMediaCategories = setOf(
            FileCentreCategory.PICTURES,
            FileCentreCategory.VIDEOS,
            FileCentreCategory.MUSIC
        ) - report.unavailableCategories - report.failedCategories
        val refreshedCategories = buildSet {
            if (appsResult.isSuccess) add(FileCentreCategory.APPS)
            addAll(refreshedMediaCategories)
        }
        items.removeAll { it.category in refreshedCategories }
        appsResult.getOrNull()?.let(items::addAll)
        items.addAll(report.items.filter { it.category in refreshedMediaCategories })
        if (refreshedMediaCategories.isNotEmpty()) {
            lastMediaScanCategory = category.takeIf { it in setOf(
                FileCentreCategory.ALL_FILES,
                FileCentreCategory.PICTURES,
                FileCentreCategory.VIDEOS,
                FileCentreCategory.MUSIC
            ) }
        }
        val snapshot = items.toList()
        withContext(Dispatchers.IO) { FileCentreIndexCache.write(context, snapshot) }
        loading = false
        val appNotice = appsResult.getOrNull()?.let { "${it.size} installed app(s) available." }
            ?: "Installed apps could not be refreshed; previous app results were kept."
        notice = report.userMessage() + " " + appNotice
    }

    val visible = items.filter { item ->
        (when (category) { FileCentreCategory.ALL_FILES -> true; FileCentreCategory.FAVOURITES -> item.id in favouriteIds; FileCentreCategory.RECENT -> item.id in recentIds; else -> item.category == category }) &&
            (search.isBlank() || item.name.contains(search.trim(), ignoreCase = true))
    }.let { matches ->
        when (sortMode) {
            "Name" -> matches.sortedBy { it.name.lowercase(Locale.getDefault()) }
            "Largest" -> matches.sortedByDescending { it.sizeBytes }
            else -> if (category == FileCentreCategory.RECENT) matches.sortedBy { recentIds.indexOf(it.id).let { index -> if (index < 0) Int.MAX_VALUE else index } } else matches.sortedByDescending { it.modifiedSeconds }
        }
    }
    val selectedItems = items.filter { it.id in selected }

    LaunchedEffect(category, hasAccess, initialCatalogReady) {
        if (!initialCatalogReady) return@LaunchedEffect
        if (category in listOf(FileCentreCategory.ALL_FILES, FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC) &&
            hasAccess && category != lastMediaScanCategory
        ) {
            loading = true
            val scanReport = withContext(Dispatchers.IO) {
                AndroidFileCatalog.scanMediaReport(context, category)
            }
            val refreshedItems = scanReport.items
            val refreshedCategories = if (category == FileCentreCategory.ALL_FILES) {
                setOf(FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC)
            } else setOf(category)
            items.removeAll { it.category in refreshedCategories }
            items.addAll(refreshedItems)
            lastMediaScanCategory = category
            val snapshot = items.toList()
            withContext(Dispatchers.IO) { FileCentreIndexCache.write(context, snapshot) }
            loading = false
            notice = scanReport.userMessage()
        }
    }

    // Share is excluded from the activity's parent scroll. This screen owns
    // exactly one vertical scroll surface; grid rows and list rows are ordinary
    // children, so files, controls and the send basket move together.
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TextButton(onClick = onBackToShareHome) {
            Text("← Back to Share home", color = Mint, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Midnight,
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.dp, Gold.copy(alpha = 0.16f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("YOUR PHONE LIBRARY", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.3.sp)
                        Text("Choose what to share", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("Browse photos, videos, music, apps and documents.", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    Surface(color = Panel, shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(items.size.toString(), color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text("FOUND", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = if (loading) Gold.copy(alpha = 0.14f) else Mint.copy(alpha = 0.12f), shape = RoundedCornerShape(50)) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(if (loading) Gold else Mint))
                            Text(if (loading) "Scanning your phone…" else "Library ready", color = if (loading) Gold else Mint, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Text("${visible.size.coerceAtMost(displayLimit)} of ${visible.size} shown", color = Muted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                    Text("${selectedItems.size} selected", color = White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
                if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Gold, trackColor = Panel)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { if (!loading) refreshRequested++ },
                        enabled = !loading,
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text(if (loading) "Scanning…" else "↻ Scan phone again", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    Surface(
                        color = Panel,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Column(Modifier.padding(horizontal = 10.dp), verticalArrangement = Arrangement.Center) {
                            Text("FAST BROWSING", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
                            Text("Select files below", color = White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        if (activeTransferName.isNotBlank()) {
            ShareTransferProgressCard(
                fileName = activeTransferName,
                previewUri = transferPreviewUri,
                progress = transferProgress,
                status = transferStatus,
                incoming = transferIsIncoming,
                transferredBytes = transferCurrentBytes,
                totalBytes = transferTotalBytes,
                currentBytesPerSecond = transferCurrentRate,
                averageBytesPerSecond = transferAverageRate,
                peakBytesPerSecond = transferPeakRate,
                paused = transferPaused,
                canPause = canPauseTransfer,
                canResume = canResumeTransfer,
                onPause = onPauseTransfer,
                onResume = onResumeTransfer
            )
        }
        if (groupProgress.isNotEmpty()) {
            var showAllPhoneProgress by remember(groupProgress.map { it.endpointId }) { mutableStateOf(false) }
            val savedPhoneCount = groupProgress.count { it.status.contains("saved", ignoreCase = true) }
            val failedPhoneCount = groupProgress.count { it.status.startsWith("Not sent:", ignoreCase = true) }
            Surface(shape = RoundedCornerShape(18.dp), color = Panel, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("PHONE PROGRESS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(
                                when {
                                    failedPhoneCount > 0 -> "$savedPhoneCount of ${groupProgress.size} saved • $failedPhoneCount need attention"
                                    savedPhoneCount == groupProgress.size -> "All ${groupProgress.size} phones saved the files"
                                    else -> "Sending to ${groupProgress.size} phones"
                                },
                                color = Muted,
                                fontSize = 10.sp
                            )
                        }
                        if (groupProgress.size > 2) {
                            TextButton(onClick = { showAllPhoneProgress = !showAllPhoneProgress }) {
                                Text(if (showAllPhoneProgress) "Show less" else "All ${groupProgress.size}", color = Gold, fontSize = 10.sp)
                            }
                        }
                    }
                    groupProgress.take(if (showAllPhoneProgress) groupProgress.size else 2).forEach { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val saved = item.status.contains("saved", ignoreCase = true)
                                val failed = item.status.startsWith("Not sent:", ignoreCase = true)
                                Text(
                                    when { saved -> "✓"; failed -> "!"; else -> "↗" },
                                    color = if (saved) Mint else Gold,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(item.peerName, color = White, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(start = 7.dp))
                                Text(
                                    when { saved -> "Saved"; failed -> "Not sent"; else -> "${(item.progress.coerceIn(0f, 1f) * 100).toInt()}%" },
                                    color = if (saved) Mint else Gold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LinearProgressIndicator(
                                progress = item.progress.coerceIn(0f, 1f),
                                modifier = Modifier.fillMaxWidth().height(5.dp),
                                color = Gold,
                                trackColor = Panel.copy(alpha = 0.7f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    when {
                                        item.status.startsWith("Not sent:", ignoreCase = true) -> "Not sent. Check the connection and try again."
                                        item.status.contains("saved", ignoreCase = true) -> "Saved on this phone"
                                        item.status.contains("paused", ignoreCase = true) -> "Sending paused. Your progress is safe."
                                        item.status.contains("connection lost", ignoreCase = true) -> "Waiting for the phone to reconnect…"
                                        item.status.contains("prepar", ignoreCase = true) -> "Getting files ready…"
                                        item.status.contains("connect", ignoreCase = true) -> "Connecting…"
                                        item.status.contains("send", ignoreCase = true) -> "Sending…"
                                        else -> "Getting your files ready…"
                                    },
                                    color = Muted,
                                    fontSize = 10.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!item.status.startsWith("Not sent:", ignoreCase = true) &&
                                    !item.status.contains("saved", ignoreCase = true) &&
                                    (item.canPause || item.paused)
                                ) {
                                    TextButton(
                                        onClick = {
                                            if (item.paused) onResumeGroupTransfer(item.endpointId)
                                            else onPauseGroupTransfer(item.endpointId)
                                        },
                                        enabled = item.endpointId.isNotBlank()
                                    ) { Text(if (item.paused) "Continue" else "Pause", color = Gold, fontSize = 10.sp) }
                                }
                            }
                        }
                    }
                }
            }
        }
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search files", color = Muted, fontSize = 12.sp) },
            shape = RoundedCornerShape(14.dp)
        )
        Row(
            modifier = Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            (primaryCategories + if (showMoreCategories) secondaryCategories else emptyList()).forEach { entry ->
                FilterChip(
                    selected = category == entry,
                    onClick = {
                        category = entry
                        if (entry in secondaryCategories) showMoreCategories = true
                        if (entry == FileCentreCategory.CONTACTS) {
                            if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                                loading = true
                                scope.launch {
                                    val contacts = withContext(Dispatchers.IO) { runCatching { AndroidFileCatalog.scanContacts(context) }.getOrDefault(emptyList()) }
                                    items.removeAll { it.category == FileCentreCategory.CONTACTS }
                                    items.addAll(contacts)
                                    loading = false
                                    notice = "Loaded " + contacts.size + " contacts. Select the people you want to share."
                                }
                            } else notice = "Allow contacts access only if you want to share contacts. NeaRer will not upload them."
                        }
                    },
                    label = { Text(entry.label, fontSize = 10.sp) }
                )
            }
            FilterChip(
                selected = showMoreCategories,
                onClick = {
                    if (showMoreCategories && category in secondaryCategories) {
                        category = FileCentreCategory.ALL_FILES
                        showMoreCategories = false
                    } else {
                        showMoreCategories = !showMoreCategories
                    }
                },
                label = { Text(if (showMoreCategories) "Less" else "More", fontSize = 10.sp) }
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { showSortOptions = !showSortOptions }.padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Sort: $sortMode", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Text(if (showSortOptions) "Hide" else "Change", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            if (showSortOptions) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("Recent", "Name", "Largest").forEach { mode ->
                        FilterChip(selected = sortMode == mode, onClick = { sortMode = mode }, label = { Text(mode, fontSize = 10.sp) })
                    }
                }
            }
        }
        if (category == FileCentreCategory.ALL_FILES ||
            category == FileCentreCategory.DOCUMENTS ||
            category == FileCentreCategory.DOWNLOADS ||
            category == FileCentreCategory.OTHER
        ) {
            val browseTitle = when (category) {
                FileCentreCategory.ALL_FILES -> "Find files on your phone"
                FileCentreCategory.DOCUMENTS -> "Find documents"
                FileCentreCategory.DOWNLOADS -> "Find downloads"
                else -> "Find other files"
            }
            val browseDescription = when (category) {
                FileCentreCategory.ALL_FILES -> "Choose files or a folder. You stay in control of access."
                FileCentreCategory.DOWNLOADS -> "Pick the files you want from Downloads."
                else -> "Choose the files or folders you want to share."
            }
            Surface(
                color = Panel,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(browseTitle, color = White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        text = browseDescription,
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { documentPicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f).height(54.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Mint,
                                contentColor = Midnight,
                            ),
                        ) {
                            Text("Choose files", fontSize = 11.sp)
                        }
                        Button(
                            onClick = { folderPicker.launch(null) },
                            modifier = Modifier.weight(1f).height(54.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Panel,
                                contentColor = Gold,
                            ),
                        ) {
                            Text("Browse folder", fontSize = 11.sp)
                        }
                    }
                    if (category == FileCentreCategory.ALL_FILES && !hasAccess) {
                        TextButton(
                            onClick = {
                                permissionLauncher.launch(AndroidFileCatalog.mediaPermissionsFor(FileCentreCategory.ALL_FILES))
                            },
                        ) {
                            Text(
                                "Also show photos, videos and music",
                                color = Gold,
                                fontSize = 10.sp,
                            )
                        }
                    }
                }
            }
        }

        val selectableVisibleIds = visible.take(displayLimit).filter { it.uri != null || it.packageName != null || it.contactId != null }.map { it.id }
        val allVisibleSelected = selectableVisibleIds.isNotEmpty() && selectableVisibleIds.all { it in selected }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${selectableVisibleIds.size} shown", color = Muted, fontSize = 10.sp, modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    if (allVisibleSelected) selected.removeAll(selectableVisibleIds.toSet())
                    else selectableVisibleIds.filter { it !in selected }.forEach { selected.add(it) }
                    notice = if (allVisibleSelected) "Your selection is clear." else "${selectableVisibleIds.size} visible file(s) selected."
                },
                enabled = selectableVisibleIds.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold),
                shape = RoundedCornerShape(11.dp)
            ) { Text(if (allVisibleSelected) "Clear" else "Select all", fontSize = 10.sp) }
        }
        if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Mint)
        if (!hasAccess && category in listOf(FileCentreCategory.ALL_FILES, FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC)) {
            Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Allow NeaRer to show your phone files", color = White, fontWeight = FontWeight.Bold)
                    Text("Android will ask for permission to read the photos, videos and music you choose to make available. NeaRer cannot switch this on without your approval.", color = Muted, fontSize = 12.sp)
                    Button(
                        onClick = { permissionLauncher.launch(AndroidFileCatalog.mediaPermissionsFor(category)) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)
                    ) { Text("Allow access to phone media") }
                }
            }
        }


        if (category == FileCentreCategory.CONTACTS &&
            context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            Surface(color = Panel, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Share contacts privately", color = White, fontWeight = FontWeight.Bold)
                    Text("Android asks permission before NeaRer lists contacts. Only people you select are included in the contact file.", color = Muted, fontSize = 12.sp)
                    Button(onClick = { contactPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) },
                        colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)) {
                        Text("Allow contacts access")
                    }
                }
            }
        }
        Text(notice, color = Muted, fontSize = 10.sp)
        if (visible.isEmpty() && !loading && (category == FileCentreCategory.APPS || category == FileCentreCategory.ALL_FILES || hasAccess)) {
            Box(Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 220.dp), contentAlignment = Alignment.Center) {
                Text(if (search.isBlank()) "Nothing found in this category yet." else "No matches. Try another search.", color = Muted)
            }
        } else {
            // The parent File Centre column is the sole vertical scroll owner.
            // Render adaptive rows in that column instead of nesting a LazyVerticalGrid.
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columnCount = (maxWidth / 164.dp).toInt().coerceIn(2, 4)
                // BoxWithConstraints is a Box: its direct children overlap.
                // Put every file row in a Column so the grid grows vertically.
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    visible.take(displayLimit).chunked(columnCount).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            rowItems.forEach { item ->
                                Box(modifier = Modifier.weight(1f)) {
                                    FileCentreTile(
                                        item = item,
                                        selected = item.id in selected,
                                        favourite = item.id in favouriteIds,
                                        onToggleFavourite = { toggleFavourite(item.id) },
                                        context = context,
                                        onClick = {
                                            if (item.category == FileCentreCategory.APPS && item.packageName != null && item.uri == null) {
                                                if (item.id in selected) {
                                                    selected.remove(item.id)
                                                    notice = "${item.name} removed from your basket."
                                                } else {
                                                    selected.add(item.id)
                                                    markRecent(item.id)
                                                    notice = "${item.name} added. Its app files will be prepared when you send."
                                                }
                                            } else if (item.uri != null || item.contactId != null) {
                                                markRecent(item.id)
                                                if (item.id in selected) selected.remove(item.id) else selected.add(item.id)
                                            }
                                        }
                                    )
                                }
                            }
                            repeat(columnCount - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        if (visible.size > displayLimit) {
            TextButton(
                onClick = { displayLimit = (displayLimit + 60).coerceAtMost(visible.size) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Show more files (${visible.size - displayLimit} remaining)", color = Gold, fontWeight = FontWeight.Bold)
            }
        }

        if (selectedItems.isNotEmpty()) {
            Surface(color = Midnight, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Send basket", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "${selectedItems.size} selected • ${AndroidFileCatalog.formatSize(selectedItems.sumOf { it.sizeBytes })}${if (selectedItems.any { it.uri == null && (it.packageName != null || it.contactId != null) }) " + pending items" else ""}",
                                color = White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(onClick = { showBasketItems = !showBasketItems }) {
                            Text(if (showBasketItems) "Hide items" else "View items", color = Gold, fontSize = 10.sp)
                        }
                    }
                    if (showBasketItems) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            selectedItems.forEach { selectedItem ->
                                Surface(color = Panel, shape = RoundedCornerShape(12.dp)) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Column {
                                            Text(selectedItem.name, color = White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            Text(
                                                if (selectedItem.uri == null && (selectedItem.packageName != null || selectedItem.contactId != null)) "Size on send"
                                                else AndroidFileCatalog.formatSize(selectedItem.sizeBytes),
                                                color = Muted,
                                                fontSize = 8.sp
                                            )
                                        }
                                        TextButton(onClick = {
                                            selected.remove(selectedItem.id)
                                            notice = "${selectedItem.name} removed from your basket."
                                        }) {
                                            Text("×", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { selected.clear(); showBasketItems = false },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Muted)
                        ) { Text("Clear") }
                        Button(
                            onClick = { showReview = true },
                            enabled = selectedItems.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight)
                        ) { Text("Review & choose where to share") }
                    }
                }
            }
        }
        if (showReview) {
            AlertDialog(
                onDismissRequest = { showReview = false },
                modifier = Modifier.fillMaxWidth(0.96f),
                shape = RoundedCornerShape(26.dp),
                containerColor = Color(0xFF0D1B2B),
                titleContentColor = White,
                textContentColor = Muted,
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Choose where to share", color = White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("Your selection is ready. Choose how you want to send it.", color = Muted, fontSize = 12.sp)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        Surface(
                            color = Color(0xFF172A43),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFF304761))
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${selectedItems.size} items selected", color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(AndroidFileCatalog.formatSize(selectedItems.sumOf { it.sizeBytes }), color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 270.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            items(selectedItems, key = { it.id }) { item ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(item.name, color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        Text(
                                            if (item.uri == null && (item.packageName != null || item.contactId != null)) "Size on send"
                                            else AndroidFileCatalog.formatSize(item.sizeBytes),
                                            color = Muted,
                                            fontSize = 10.sp
                                        )
                                    }
                                    TextButton(onClick = {
                                        selected.remove(item.id)
                                        notice = "${item.name} removed from your basket."
                                    }) {
                                        Text("Remove", color = Gold, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight),
                        enabled = selectedItems.isNotEmpty(),
                        onClick = {
                            showReview = false
                            if (!connected) {
                                notice = "Your basket is saved. Find and connect to a nearby phone to send."
                                onFindNearby()
                            } else if (selectedItems.isNotEmpty()) {
                                notice = "Preparing your selected files…"
                                scope.launch {
                                    runCatching {
                                        withContext(Dispatchers.IO) {
                                            val contactItems = selectedItems.filter { it.contactId != null }
                                            val fileItems = selectedItems.filter { it.contactId == null }
                                            val preparedFiles = fileItems.map { item ->
                                                if (item.packageName == null || item.uri != null) item
                                                else AndroidFileCatalog.exportAppBundle(context, item)
                                            }
                                            val contactBundle = if (contactItems.isNotEmpty()) {
                                                AndroidFileCatalog.exportContactsBundle(context, contactItems)
                                            } else null
                                            preparedFiles + listOfNotNull(contactBundle)
                                        }
                                    }.onSuccess { prepared ->
                                        val uris = prepared.mapNotNull { it.uri }.distinct()
                                        if (uris.isNotEmpty()) {
                                            // Only show a real preview when it belongs to the first queued
                                            // item; never display a later photo as if it were another file.
                                            val firstPrepared = prepared.firstOrNull { it.uri != null }
                                            val previewUri = firstPrepared
                                                ?.takeIf { it.category == FileCentreCategory.PICTURES || it.category == FileCentreCategory.VIDEOS }
                                                ?.uri
                                            onSendFilesWithPreview(uris, previewUri)
                                            notice = "Your send request is ready. Check the transfer status."
                                        } else {
                                            notice = "NeaRer could not prepare the selected items. Check access and try again."
                                        }
                                    }.onFailure { error ->
                                        notice = "Could not prepare everything: ${error.localizedMessage ?: "check access and try again"}"
                                    }
                                }
                            }
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(if (connected) "Send to nearby NeaRer" else "Connect to a nearby phone", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(if (connected) "Transfer directly to your connected person" else "Find someone nearby before sending", fontSize = 10.sp)
                        }
                    }
                },
                dismissButton = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("OR SHARE USING OTHER APPS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Button(
                            enabled = selectedItems.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263F61), contentColor = White),
                            onClick = {
                                showReview = false
                                notice = "Preparing files for your other apps…"
                                scope.launch {
                                    runCatching {
                                        withContext(Dispatchers.IO) {
                                            val contactItems = selectedItems.filter { it.contactId != null }
                                            val fileItems = selectedItems.filter { it.contactId == null }
                                            val preparedFiles = fileItems.map { item ->
                                                if (item.packageName == null || item.uri != null) item
                                                else AndroidFileCatalog.exportAppBundle(context, item)
                                            }
                                            val contactBundle = if (contactItems.isNotEmpty()) {
                                                AndroidFileCatalog.exportContactsBundle(context, contactItems)
                                            } else null
                                            preparedFiles + listOfNotNull(contactBundle)
                                        }
                                    }.onSuccess { prepared ->
                                        val uris = prepared.mapNotNull { it.uri }.distinct()
                                        if (uris.isEmpty()) {
                                            notice = "NeaRer could not prepare those files for sharing."
                                        } else {
                                            runCatching {
                                                // Use ACTION_SEND for one item: several Android targets do not
                                                // accept EXTRA_STREAM as a list when only one file is selected.
                                                // Use ACTION_SEND_MULTIPLE only for a real multi-file selection.
                                                val shareIntent = (if (uris.size == 1) {
                                                    Intent(Intent.ACTION_SEND).apply {
                                                        type = context.contentResolver.getType(uris.first()) ?: "*/*"
                                                        putExtra(Intent.EXTRA_STREAM, uris.first())
                                                    }
                                                } else {
                                                    Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                                        type = "*/*"
                                                        putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                                                    }
                                                }).apply {
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    clipData = android.content.ClipData.newUri(context.contentResolver, "NeaRer files", uris.first()).also { clip ->
                                                        uris.drop(1).forEach { clip.addItem(android.content.ClipData.Item(it)) }
                                                    }
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Share files with"))
                                                notice = "Choose an app to share your selected files."
                                            }.onFailure { error ->
                                                notice = "Could not open the Android sharing menu: ${error.localizedMessage ?: "try again"}"
                                            }
                                        }
                                    }.onFailure { error ->
                                        notice = "Could not prepare the selected files: ${error.localizedMessage ?: "check access"}"
                                    }
                                }
                            }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Share outside NeaRer", color = White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("WhatsApp, Telegram, Bluetooth, Quick Share and more", color = Color(0xFFB8C6D8), fontSize = 10.sp)
                            }
                        }
                        TextButton(onClick = { showReview = false }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                            Text("Back to files", color = Mint, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun FileCentreTile(
    item: FileCentreItem,
    selected: Boolean,
    favourite: Boolean,
    onToggleFavourite: () -> Unit,
    context: Context,
    onClick: () -> Unit
) {
    val selectionScale by animateFloatAsState(
        targetValue = if (selected) 1.018f else 1f,
        label = "file-tile-selection-scale"
    )
    val tileColor by animateColorAsState(
        targetValue = if (selected) Color(0xFF203D3C) else Color(0xFF142238),
        label = "file-tile-selection-color"
    )
    val borderAlpha by animateFloatAsState(
        targetValue = if (selected) 0.92f else 0.22f,
        label = "file-tile-selection-border"
    )
    Surface(
        color = tileColor,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (selected) Gold.copy(alpha = borderAlpha) else Color(0xFF2A3B52)),
        modifier = Modifier.fillMaxWidth().graphicsLayer {
            scaleX = selectionScale
            scaleY = selectionScale
        }.clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (item.packageName != null) {
                val icon = remember(item.packageName) { AndroidFileCatalog.appIcon(context, item.packageName) }
                if (icon != null) {
                    val bitmap = remember(icon) {
                        val bmp = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
                        val canvas = android.graphics.Canvas(bmp)
                        icon.setBounds(0, 0, 96, 96)
                        icon.draw(canvas)
                        bmp.asImageBitmap()
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth().height(156.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF101A2B)) {
                            Image(bitmap, contentDescription = item.name, modifier = Modifier.size(72.dp).padding(4.dp))
                        }
                    }
                } else {
                    FileTypePreview("APP")
                }
            } else {
                val thumbnail by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
                    initialValue = null,
                    item.uri,
                    item.mimeType,
                    item.category
                ) {
                    value = withContext(Dispatchers.IO) {
                        loadFileCentreThumbnail(context, item)
                    }
                }
                if (thumbnail != null) {
                    Image(
                        thumbnail!!,
                        contentDescription = item.name,
                        modifier = Modifier.fillMaxWidth().height(156.dp).clip(RoundedCornerShape(14.dp)),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                } else {
                    FileTypePreview(
                        when (item.category) {
                            FileCentreCategory.PICTURES -> "PHOTO"
                            FileCentreCategory.VIDEOS -> "VIDEO"
                            FileCentreCategory.MUSIC -> "AUDIO"
                            FileCentreCategory.DOCUMENTS -> "DOC"
                            FileCentreCategory.DOWNLOADS -> "DOWNLOAD"
                            else -> AndroidFileCatalog.formatType(item).uppercase()
                        }
                    )
                }
            }
            Text(
                item.name,
                color = White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                lineHeight = 16.sp
            )
            Text(
                if (item.packageName != null) "App on this phone"
                else "${AndroidFileCatalog.formatSize(item.sizeBytes)}  •  ${AndroidFileCatalog.formatType(item)}",
                color = Color(0xFFD0D9E8),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                lineHeight = 13.sp
            )
            if (item.modifiedSeconds > 0L) {
                Text(
                    AndroidFileCatalog.formatModified(item.modifiedSeconds),
                    color = Muted,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selected) {
                    Surface(color = Gold.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                        Text("✓ Selected", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp))
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                TextButton(onClick = onToggleFavourite) {
                    Text(if (favourite) "★" else "☆", color = Gold, fontSize = 20.sp)
                }
                if (item.uri != null) {
                    TextButton(onClick = { AndroidFileCatalog.openPreview(context, item) }) {
                        Text("Preview", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FileTypePreview(label: String) {
    Surface(
        color = Color(0xFF101A2B),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(156.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                color = Mint,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun FileCentreRow(
    item: FileCentreItem,
    selected: Boolean,
    favourite: Boolean,
    onToggleFavourite: () -> Unit,
    context: Context,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) Color(0xFF203D3C) else Color(0xFF142238),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (selected) Gold.copy(alpha = 0.8f) else Color(0xFF2A3B52)),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val appBitmap = remember(item.packageName) {
                    item.packageName?.let { packageName ->
                        AndroidFileCatalog.appIcon(context, packageName)?.let { drawable ->
                            val bitmap = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
                            val canvas = android.graphics.Canvas(bitmap)
                            drawable.setBounds(0, 0, 96, 96)
                            drawable.draw(canvas)
                            bitmap.asImageBitmap()
                        }
                    }
                }
                Surface(
                    color = Color(0xFF101A2B),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (appBitmap != null) {
                            Image(appBitmap, contentDescription = "${item.name} app icon", modifier = Modifier.size(34.dp))
                        } else {
                            Text(
                                when (item.category) {
                                    FileCentreCategory.PICTURES -> "▧"
                                    FileCentreCategory.VIDEOS -> "▶"
                                    FileCentreCategory.MUSIC -> "♫"
                                    FileCentreCategory.APPS -> "APP"
                                    FileCentreCategory.DOCUMENTS -> "PDF"
                                    FileCentreCategory.DOWNLOADS -> "↓"
                                    else -> "FILE"
                                },
                                color = if (selected) Gold else Mint,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
                Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        item.name,
                        color = White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        maxLines = 2,
                        lineHeight = 19.sp
                    )
                    Text(
                        if (item.packageName != null) item.packageName
                        else "${AndroidFileCatalog.formatSize(item.sizeBytes)}  •  ${AndroidFileCatalog.formatType(item)}",
                        color = Color(0xFFD0D9E8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2
                    )
                    if (item.modifiedSeconds > 0L) {
                        Text(AndroidFileCatalog.formatModified(item.modifiedSeconds), color = Muted, fontSize = 10.sp)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selected) {
                    Surface(color = Gold.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                        Text("✓ Selected", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp))
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                TextButton(onClick = onToggleFavourite) {
                    Text(if (favourite) "★" else "☆", color = Gold, fontSize = 20.sp)
                }
                if (item.uri != null) {
                    TextButton(onClick = { AndroidFileCatalog.openPreview(context, item) }) {
                        Text("Preview", color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
