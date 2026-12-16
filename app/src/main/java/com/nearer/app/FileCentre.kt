package com.nearer.app

import android.content.ContentUris
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Size
import android.util.LruCache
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.derivedStateOf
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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Load a bounded preview for a media tile. Android 10+ uses the platform thumbnail
 * API; older Android versions decode image files with sampling so a large camera
 * photo is never fully decoded just to fill a small grid tile.
 */
private val fileCentreThumbnailSemaphore = Semaphore(3)

private val fileCentreThumbnailCache = object : LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(6 * 1024) {
    override fun sizeOf(key: String, value: androidx.compose.ui.graphics.ImageBitmap): Int =
        (value.width * value.height * 4 / 1024).coerceAtLeast(1)
}

private fun loadFileCentreThumbnail(context: Context, item: FileCentreItem): androidx.compose.ui.graphics.ImageBitmap? {
    val uri = item.uri ?: return null
    val cacheKey = uri.toString()
    fileCentreThumbnailCache.get(cacheKey)?.let { return it }
    val mime = item.mimeType.orEmpty()
    return runCatching {
        val platformThumbnail = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                context.contentResolver.loadThumbnail(uri, Size(180, 180), null)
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
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sampleSize * 2)  >= 180) {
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
            val image = if (longestEdge > 180) {
                val scale = 180f / longestEdge.toFloat()
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                ).asImageBitmap()
            } else decoded.asImageBitmap()
            fileCentreThumbnailCache.put(cacheKey, image)
            image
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

internal data class FileCentreFolderScanReport(
    val items: List<FileCentreItem>,
    val truncated: Boolean
)

/** Reject incomplete installed-app exports instead of silently omitting required split APKs. */
internal object FileCentreAppBundlePolicy {
    fun validateSourceFiles(baseApk: java.io.File, splitApks: List<java.io.File>) {
        require(baseApk.isFile && baseApk.canRead() && baseApk.length() > 0L) {
            "The app's base APK is unavailable."
        }
        require(splitApks.all { it.isFile && it.canRead() && it.length() > 0L }) {
            "One or more required app parts are unavailable. Refresh installed apps and try again."
        }
    }
}

internal object FileCentreMediaPermissionPolicy {
    fun refreshedCategories(
        requestedCategory: FileCentreCategory,
        unavailableCategories: Set<FileCentreCategory>,
        failedCategories: Set<FileCentreCategory>
    ): Set<FileCentreCategory> {
        val requested = if (requestedCategory == FileCentreCategory.ALL_FILES) {
            setOf(FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC)
        } else {
            setOf(requestedCategory)
        }
        return requested - unavailableCategories - failedCategories
    }

    /**
     * Reports media categories that still need a permission request.
     * Android 13+ permissions are independent; one granted category must not
     * hide the recovery action for videos or music. Android 14 selected-visual
     * access keeps chosen images/videos visible, but is still partial access and
     * must not be mistaken for full-library permission.
     */
    fun missingCategories(sdkInt: Int, grantedPermissions: Set<String>): Set<FileCentreCategory> {
        if (sdkInt < 33) {
            return if (android.Manifest.permission.READ_EXTERNAL_STORAGE in grantedPermissions) {
                emptySet()
            } else {
                setOf(FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC)
            }
        }
        return buildSet {
            if (android.Manifest.permission.READ_MEDIA_IMAGES !in grantedPermissions) {
                add(FileCentreCategory.PICTURES)
            }
            if (android.Manifest.permission.READ_MEDIA_VIDEO !in grantedPermissions) {
                add(FileCentreCategory.VIDEOS)
            }
            if (android.Manifest.permission.READ_MEDIA_AUDIO !in grantedPermissions) {
                add(FileCentreCategory.MUSIC)
            }
        }
    }
}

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

    fun mediaCategoriesNeedingAccess(context: Context): Set<FileCentreCategory> {
        val granted = mediaPermissions().filter {
            context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
        }.toSet()
        return FileCentreMediaPermissionPolicy.missingCategories(Build.VERSION.SDK_INT, granted)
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
        val failedCategories: Set<FileCentreCategory>,
        val hasMoreCategories: Set<FileCentreCategory> = emptySet(),
        val nextOffsets: Map<FileCentreCategory, Int> = emptyMap()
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

    internal fun scanMediaReport(
        context: Context,
        onlyCategory: FileCentreCategory? = null,
        pageSize: Int? = null,
        offsets: Map<FileCentreCategory, Int> = emptyMap()
    ): MediaScanReport {
        val resolver = context.contentResolver
        val result = ArrayList<FileCentreItem>()
        val unavailable = linkedSetOf<FileCentreCategory>()
        val failed = linkedSetOf<FileCentreCategory>()
        val hasMore = linkedSetOf<FileCentreCategory>()
        val nextOffsets = linkedMapOf<FileCentreCategory, Int>()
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
                val offset = offsets[category] ?: 0
                // Fetch one sentinel row so an exact page boundary does not
                // require a later empty query just to discover that the list ended.
                val queryLimit = pageSize?.let { it + 1 }
                val cursor = if (queryLimit != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val queryArgs = android.os.Bundle().apply {
                        putInt(android.content.ContentResolver.QUERY_ARG_LIMIT, queryLimit)
                        putInt(android.content.ContentResolver.QUERY_ARG_OFFSET, offset)
                        putStringArray(
                            android.content.ContentResolver.QUERY_ARG_SORT_COLUMNS,
                            arrayOf(MediaStore.MediaColumns.DATE_MODIFIED, MediaStore.MediaColumns._ID)
                        )
                        putInt(
                            android.content.ContentResolver.QUERY_ARG_SORT_DIRECTION,
                            android.content.ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
                        )
                    }
                    resolver.query(collection, projection, queryArgs, null)
                } else {
                    resolver.query(
                        collection, projection, null, null,
                        "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
                    )
                }
                if (cursor == null) {
                    failed.add(category)
                    return@forEach
                }
                cursor.use { mediaCursor ->
                    val idColumn = mediaCursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val nameColumn = mediaCursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    val sizeColumn = mediaCursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                    val dateColumn = mediaCursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                    val mimeColumn = mediaCursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                    var fetchedRows = 0
                    if (queryLimit != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                        var skipped = 0
                        while (skipped < offset.coerceAtLeast(0) && mediaCursor.moveToNext()) {
                            skipped++
                        }
                    }
                    while (mediaCursor.moveToNext() && (queryLimit == null || fetchedRows < queryLimit)) {
                        fetchedRows++
                        // The extra row is only a sentinel; don't add it to the catalogue.
                        if (pageSize != null && fetchedRows > pageSize) continue
                        val mediaId = mediaCursor.getLong(idColumn)
                        val name = mediaCursor.getString(nameColumn) ?: "Unnamed file"
                        val uri = ContentUris.withAppendedId(collection, mediaId)
                        result += FileCentreItem(
                            id = uri.toString(), name = name, category = category, uri = uri,
                            sizeBytes = mediaCursor.getLong(sizeColumn).coerceAtLeast(0L),
                            modifiedSeconds = mediaCursor.getLong(dateColumn).coerceAtLeast(0L),
                            mimeType = if (mimeColumn >= 0) mediaCursor.getString(mimeColumn) else null
                        )
                    }
                    if (pageSize != null) {
                        val visibleRows = minOf(fetchedRows, pageSize)
                        nextOffsets[category] = offset + visibleRows
                        if (fetchedRows > pageSize) hasMore.add(category)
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
            failedCategories = failed,
            hasMoreCategories = hasMore,
            nextOffsets = nextOffsets
        )
    }

    /**
     * Finish indexing media only when the user asks for a complete search or
     * a library-wide sort. The initial screen remains paged and lightweight.
     * Continue from the offsets already loaded by the first-page scan.
     */
    internal fun scanRemainingMedia(
        context: Context,
        onlyCategory: FileCentreCategory,
        startingOffsets: Map<FileCentreCategory, Int>,
        startingHasMore: Set<FileCentreCategory>
    ): MediaScanReport {
        val collected = ArrayList<FileCentreItem>()
        val unavailable = linkedSetOf<FileCentreCategory>()
        val failed = linkedSetOf<FileCentreCategory>()
        var offsets = startingOffsets
        var remaining = startingHasMore
        while (remaining.isNotEmpty()) {
            val page = scanMediaReport(
                context = context,
                onlyCategory = onlyCategory,
                pageSize = 240,
                offsets = offsets
            )
            collected.addAll(page.items)
            unavailable.addAll(page.unavailableCategories)
            failed.addAll(page.failedCategories)
            offsets = page.nextOffsets
            remaining = page.hasMoreCategories
            if (page.items.isEmpty()) break
        }
        return MediaScanReport(
            items = collected.distinctBy { it.id }.sortedByDescending { it.modifiedSeconds },
            unavailableCategories = unavailable,
            failedCategories = failed,
            hasMoreCategories = remaining,
            nextOffsets = offsets
        )
    }

    /** Traverse only a folder tree explicitly approved by the user. */
    fun scanFolderTree(
        context: Context,
        treeUri: Uri,
        categoryOverride: FileCentreCategory? = null
    ): FileCentreFolderScanReport {
        val resolver = context.contentResolver
        val results = ArrayList<FileCentreItem>()
        val pending = ArrayDeque<Pair<String, Int>>()
        val scheduled = HashSet<String>()
        val visited = HashSet<String>()
        val maxFiles = 5000
        val maxDirectories = 5000
        var truncated = false
        val rootId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return FileCentreFolderScanReport(emptyList(), truncated = true)
        pending.add(rootId to 0)
        scheduled.add(rootId)

        while (pending.isNotEmpty() && results.size < maxFiles && visited.size < maxDirectories) {
            val (parentId, depth) = pending.removeFirst()
            if (depth > 12) {
                truncated = true
                continue
            }
            if (!visited.add(parentId)) continue
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
            try {
                val cursor = resolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                        DocumentsContract.Document.COLUMN_SIZE,
                        DocumentsContract.Document.COLUMN_LAST_MODIFIED
                    ),
                    null,
                    null,
                    null
                )
                if (cursor == null) {
                    truncated = true
                    continue
                }
                cursor.use {
                    val idCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val dateCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    if (idCol < 0 || nameCol < 0 || mimeCol < 0) {
                        truncated = true
                        return@use
                    }
                    while (it.moveToNext()) {
                        if (results.size >= maxFiles) {
                            truncated = true
                            break
                        }
                        val documentId = it.getString(idCol) ?: continue
                        val name = it.getString(nameCol) ?: "Unnamed file"
                        val mime = it.getString(mimeCol)
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (depth >= 12) {
                                truncated = true
                                continue
                            }
                            if (documentId !in scheduled) {
                                if (scheduled.size >= maxDirectories) {
                                    truncated = true
                                } else {
                                    scheduled.add(documentId)
                                    pending.add(documentId to depth + 1)
                                }
                            }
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
                            id = uri.toString(),
                            name = name,
                            category = category,
                            uri = uri,
                            sizeBytes = if (sizeCol >= 0 && !it.isNull(sizeCol)) it.getLong(sizeCol).coerceAtLeast(0L) else 0L,
                            modifiedSeconds = if (dateCol >= 0 && !it.isNull(dateCol)) (it.getLong(dateCol) / 1000L).coerceAtLeast(0L) else 0L,
                            mimeType = mime
                        )
                    }
                }
            } catch (_: SecurityException) {
                truncated = true
            } catch (_: RuntimeException) {
                truncated = true
            }
        }
        if (pending.isNotEmpty()) truncated = true
        if (results.size >= maxFiles && pending.isNotEmpty()) truncated = true
        return FileCentreFolderScanReport(results, truncated)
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

    /**
     * Rebuild a persisted basket item when the library's first-page cache does not
     * contain it. This prevents older media or saved SAF documents from silently
     * disappearing from the selection after an app restart.
     */
    fun restoreSelectedItem(context: Context, id: String): FileCentreItem? = runCatching {
        if (id.startsWith("app:")) {
            val packageName = id.removePrefix("app:")
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            val label = context.packageManager.getApplicationLabel(info).toString().ifBlank { packageName }
            return@runCatching FileCentreItem(
                id = id, name = label, category = FileCentreCategory.APPS, packageName = packageName
            )
        }
        if (id.startsWith("contact:")) {
            if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                return@runCatching null
            }
            val contactId = id.removePrefix("contact:")
            val uri = android.provider.ContactsContract.Contacts.CONTENT_URI
            return@runCatching context.contentResolver.query(
                uri,
                arrayOf(android.provider.ContactsContract.Contacts._ID, android.provider.ContactsContract.Contacts.DISPLAY_NAME),
                android.provider.ContactsContract.Contacts._ID + "=?",
                arrayOf(contactId),
                null
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val nameIndex = cursor.getColumnIndex(android.provider.ContactsContract.Contacts.DISPLAY_NAME)
                val name = if (nameIndex >= 0) cursor.getString(nameIndex) else null
                FileCentreItem(
                    id = id,
                    name = name?.takeIf { it.isNotBlank() } ?: "Unnamed contact",
                    category = FileCentreCategory.CONTACTS,
                    mimeType = "text/vcard",
                    contactId = contactId
                )
            }
        }
        val uri = Uri.parse(id)
        if (uri.scheme != "content") return@runCatching null
        val readable = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { true }
        }.getOrNull() ?: runCatching {
            context.contentResolver.openInputStream(uri)?.use { true }
        }.getOrNull() ?: false
        if (!readable) return@runCatching null
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected file"
        var size = 0L
        context.contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE),
            null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                if (nameIndex >= 0) name = cursor.getString(nameIndex)?.takeIf { it.isNotBlank() } ?: name
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex).coerceAtLeast(0L)
            }
        }
        val mime = context.contentResolver.getType(uri)
        val category = when {
            mime?.startsWith("image/") == true -> FileCentreCategory.PICTURES
            mime?.startsWith("video/") == true -> FileCentreCategory.VIDEOS
            mime?.startsWith("audio/") == true -> FileCentreCategory.MUSIC
            mime == "application/vnd.android.package-archive" -> FileCentreCategory.APPS
            mime?.contains("pdf") == true || mime?.contains("word") == true ||
                mime?.contains("sheet") == true || mime?.startsWith("text/") == true -> FileCentreCategory.DOCUMENTS
            else -> FileCentreCategory.OTHER
        }
        FileCentreItem(id = id, name = name, category = category, uri = uri, sizeBytes = size, mimeType = mime)
    }.getOrNull()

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
        val outputDir = java.io.File(context.cacheDir, "nearer-share").apply {
            require(isDirectory || mkdirs()) { "NeaRer could not prepare temporary contact storage." }
        }
        cleanupExpiredShareExports(context, outputDir)
        val displayName = if (contacts.size == 1) contacts.first().name + ".vcf"
            else contacts.size.toString() + " contacts.vcf"
        val safeContactName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_').take(48).ifBlank { "contacts" }
        val output = java.io.File.createTempFile("$safeContactName-", ".vcf", outputDir)
        var keepOutput = false
        try {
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
            keepOutput = true
            return FileCentreItem(
                id = uri.toString(),
                name = displayName,
                category = FileCentreCategory.CONTACTS,
                uri = uri,
                sizeBytes = output.length(),
                modifiedSeconds = System.currentTimeMillis() / 1000L,
                mimeType = "text/vcard"
            )
        } finally {
            if (!keepOutput) output.delete()
        }
    }

    fun appIcon(context: Context, packageName: String): Drawable? =
        runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()

    
    private fun cleanupExpiredShareExports(context: Context, outputDir: java.io.File) {
        val pendingUris = runCatching {
            val raw = context.getSharedPreferences("nearer_local", Context.MODE_PRIVATE)
                .getString("nearby_file_queue", "[]")
            val queue = org.json.JSONArray(raw ?: "[]")
            buildSet {
                repeat(queue.length()) { index ->
                    val uri = queue.optString(index)
                    if (uri.isNotBlank()) add(uri)
                }
            }
        }.getOrDefault(emptySet())
        val now = System.currentTimeMillis()
        outputDir.listFiles().orEmpty()
            .filter { file ->
                file.isFile &&
                    file.extension.lowercase(Locale.ROOT) in setOf("apk", "zip", "vcf") &&
                    AppShareCacheCleanupPolicy.isExpired(
                        file.lastModified(),
                        now,
                        AppShareCacheCleanupPolicy.DEFAULT_RETENTION_MILLIS
                    )
            }
            .forEach { file ->
                val uri = runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.files", file).toString()
                }.getOrNull()
                // Keep files that a saved Nearby queue still needs to read.
                if (uri != null && uri !in pendingUris) file.delete()
            }
    }

    /**
     * Export a normal app as an installable APK. Only apps with split APK parts
     * become a NeaRer bundle, because a ZIP is not directly installable by Android.
     * Every declared split is required; never silently create an incomplete bundle.
     */
    fun exportInstalledApp(context: Context, item: FileCentreItem): FileCentreItem {
        val packageName = requireNotNull(item.packageName) { "This item is not an installed app." }
        val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
        val baseApk = java.io.File(appInfo.sourceDir)
        val splitApks = appInfo.splitSourceDirs.orEmpty().map { java.io.File(it) }
        FileCentreAppBundlePolicy.validateSourceFiles(baseApk, splitApks)

        val outputDir = java.io.File(context.cacheDir, "nearer-share").apply {
            require(isDirectory || mkdirs()) { "NeaRer could not prepare temporary app storage." }
        }
        cleanupExpiredShareExports(context, outputDir)
        val safeLabel = item.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_').take(48).ifBlank { "app" }.padEnd(3, '_')

        if (splitApks.isEmpty()) {
            val sourceLength = baseApk.length()
            val output = java.io.File.createTempFile("$safeLabel-", ".apk", outputDir)
            var keepOutput = false
            try {
                val copied = baseApk.inputStream().buffered().use { input ->
                    output.outputStream().buffered().use { target -> input.copyTo(target, 64 * 1024) }
                }
                require(copied == sourceLength && baseApk.length() == sourceLength && output.length() == sourceLength) {
                    "The APK changed or could not be copied completely. Try again."
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", output)
                keepOutput = true
                return item.copy(
                    name = item.name + ".apk",
                    uri = uri,
                    sizeBytes = output.length(),
                    modifiedSeconds = System.currentTimeMillis() / 1000L,
                    mimeType = "application/vnd.android.package-archive"
                )
            } finally {
                if (!keepOutput) output.delete()
            }
        }

        // APK entries are already compressed; avoid wasting CPU recompressing them.
        val output = java.io.File.createTempFile("$safeLabel-", "-app-bundle.zip", outputDir)
        var keepOutput = false
        try {
            ZipOutputStream(output.outputStream().buffered()).use { zip ->
                zip.setLevel(0)
                fun addApk(file: java.io.File, entryName: String) {
                    val expectedLength = file.length()
                    zip.putNextEntry(ZipEntry(entryName))
                    val copied = file.inputStream().buffered().use { input -> input.copyTo(zip, 64 * 1024) }
                    zip.closeEntry()
                    require(copied == expectedLength && file.length() == expectedLength) {
                        "An app part changed while NeaRer was preparing it. Try again."
                    }
                }
                addApk(baseApk, "base.apk")
                splitApks.forEach { file ->
                    // Preserve Android's original split APK name for PackageInstaller.
                    val safeName = file.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                    addApk(file, "splits/$safeName")
                }
                zip.putNextEntry(ZipEntry("INSTALLATION.txt"))
                zip.write(("NeaRer app bundle for $packageName\n" +
                    "Contains base.apk and ${splitApks.size} split APK file(s).\n" +
                    "Install with a compatible split-APK installer. Do not install only base.apk when split APKs are present.\n" +
                    "Private app data, accounts and settings are not included.\n").toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", output)
            keepOutput = true
            return item.copy(
                id = uri.toString(),
                name = item.name + " • App bundle",
                uri = uri,
                sizeBytes = output.length(),
                modifiedSeconds = System.currentTimeMillis() / 1000L,
                mimeType = "application/zip"
            )
        } finally {
            if (!keepOutput) output.delete()
        }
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
    transferIdentity: String = "",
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
    transferCompleted: Boolean = false,
    transferSentUnverified: Boolean = false,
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
    // Keep the everyday phone-library categories visible together, like a
    // dedicated transfer app. Less-used views remain available under More.
    val primaryCategories = listOf(
        FileCentreCategory.ALL_FILES,
        FileCentreCategory.APPS,
        FileCentreCategory.PICTURES,
        FileCentreCategory.VIDEOS,
        FileCentreCategory.MUSIC,
        FileCentreCategory.DOCUMENTS,
        FileCentreCategory.OTHER
    )
    val secondaryCategories = listOf(
        FileCentreCategory.DOWNLOADS,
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
    val lowRamDevice = remember(context) {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager)?.isLowRamDevice == true
    }
    var displayLimit by remember(lowRamDevice) { mutableStateOf(if (lowRamDevice) 24 else 60) }
    var sortMode by remember { mutableStateOf("Recent") }
    var showSortOptions by remember { mutableStateOf(false) }
    var showBasketItems by remember { mutableStateOf(false) }

    BackHandler(enabled = showBasketItems || showSortOptions) {
        when {
            showBasketItems -> showBasketItems = false
            showSortOptions -> showSortOptions = false
        }
    }
    var loading by remember { mutableStateOf(false) }
    var isPreparingShare by remember { mutableStateOf(false) }
    // The initial catalogue load already indexes all permitted media. Track it
    // so the category effect does not launch a second overlapping MediaStore scan.
    var initialCatalogReady by remember { mutableStateOf(false) }
    var savedItemsRestoreComplete by remember { mutableStateOf(false) }
    var lastMediaScanCategory by remember { mutableStateOf<FileCentreCategory?>(null) }
    var mediaPageOffsets by remember { mutableStateOf(emptyMap<FileCentreCategory, Int>()) }
    var mediaHasMore by remember { mutableStateOf(emptySet<FileCentreCategory>()) }
    var refreshRequested by remember { mutableStateOf(0) }
    val hasAccess = AndroidFileCatalog.hasMediaAccess(context, category)
    // Keep recovery visible when only some Android media permissions were granted.
    val missingMediaCategories = AndroidFileCatalog.mediaCategoriesNeedingAccess(context)
    var notice by remember { mutableStateOf("Your phone's accessible media and apps will appear here.") }
    var awaitingSendStatus by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(transferIdentity, transferStatus, transferCompleted, transferSentUnverified, awaitingSendStatus) {
        if (transferIdentity != "idle" && transferStatus.isNotBlank()) {
            awaitingSendStatus = null
            notice = when {
                transferCompleted -> "Transfer completed: receiver confirmation is available."
                transferSentUnverified -> "Files were handed to the transport, but receiver delivery is not verified."
                transferStatus.contains("fail", ignoreCase = true) || transferStatus.contains("error", ignoreCase = true) ->
                    "Transfer problem: $transferStatus"
                else -> transferStatus
            }
        } else if (
            awaitingSendStatus != null &&
            transferStatus.isNotBlank() &&
            transferStatus != awaitingSendStatus
        ) {
            // sendFiles() can reject a request before a transfer identity exists.
            // Reflect its actual reason instead of leaving a false "started" message.
            notice = transferStatus
            awaitingSendStatus = null
        }
    }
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
                val folderReports = rootsToKeep.map { root ->
                    runCatching { AndroidFileCatalog.scanFolderTree(context, Uri.parse(root)) }.getOrNull()
                }
                val folderItems = folderReports.filterNotNull().flatMap { it.items }
                val folderScanTruncated = folderReports.any { it == null || it.truncated }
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
                (folderItems + documentItems).distinctBy { it.id } to folderScanTruncated
            }
            val existingRestoredIds = items.mapTo(HashSet()) { it.id }
            items.addAll(restored.first.filter { existingRestoredIds.add(it.id) })
            loading = false
            if (restored.second) {
                notice = if (restored.first.isEmpty()) {
                    "Some saved folders could not be fully read. Reopen the folder and check its access."
                } else {
                    "${restored.first.size} saved file(s) restored. Some folder contents could not all be indexed; reopen the folder to refresh."
                }
            } else if (restored.first.isNotEmpty()) {
                notice = "${restored.first.size} file(s) from your saved folders and documents are available again."
            }
        }
        savedItemsRestoreComplete = true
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
                val report = withContext(Dispatchers.IO) {
                    AndroidFileCatalog.scanMediaReport(context, requestedCategory, pageSize = 120)
                }
                val media = report.items
                mediaPageOffsets = report.nextOffsets
                mediaHasMore = report.hasMoreCategories
                // Replace only categories the provider successfully refreshed.
                // A denied permission or transient MediaStore failure must not erase
                // previously indexed files from that category.
                val refreshedCategories = FileCentreMediaPermissionPolicy.refreshedCategories(
                    requestedCategory,
                    report.unavailableCategories,
                    report.failedCategories
                )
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
                val folderReport = withContext(Dispatchers.IO) {
                    runCatching {
                        AndroidFileCatalog.scanFolderTree(context, treeUri, category.takeIf { it == FileCentreCategory.DOWNLOADS })
                    }.getOrElse { FileCentreFolderScanReport(emptyList(), truncated = true) }
                }
                val folderItems = folderReport.items
                // A folder scan indexes candidates; it must not mark every file as
                // recently used or perform thousands of synchronous preference edits.
                // Batch only new rows to avoid O(n²) duplicate checks on large folders.
                val existingFolderIds = items.mapTo(HashSet()) { it.id }
                items.addAll(folderItems.filter { existingFolderIds.add(it.id) })
                loading = false
                notice = when {
                    folderItems.isEmpty() && folderReport.truncated ->
                        "NeaRer could not finish reading that folder. Check its access and try again."
                    folderItems.isEmpty() -> "No shareable files were found in that folder."
                    folderReport.truncated ->
                        "${folderItems.size} file(s) found so far. The folder is large or some items could not be read; choose a smaller folder to see everything."
                    else -> "${folderItems.size} file(s) found in the selected folder. Select the files you want to send."
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        // Paint the last known catalogue first. Each cached media category is
        // re-authorized before it is shown; the cache never grants file access.
        val cachedCatalog = withContext(Dispatchers.IO) { FileCentreIndexCache.read(context) }
        // Avoid one ContentResolver query per cached row during first paint.
        // Re-authorize each category once; stale URIs fall back to placeholders
        // and are corrected by the background catalogue refresh.
        val cachedMediaCategories = setOf(
            FileCentreCategory.PICTURES,
            FileCentreCategory.VIDEOS,
            FileCentreCategory.MUSIC
        ).filter { AndroidFileCatalog.hasMediaAccess(context, it) }.toSet()
        val permittedCached = cachedCatalog.take(500).filter { item ->
            item.category == FileCentreCategory.APPS || item.category in cachedMediaCategories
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
        // Never put the whole library behind a blocking spinner. Cached rows
        // are already on screen; on a first visit, category tiles remain usable
        // while apps and media are indexed concurrently on IO threads.
        loading = false
        var appNotice = "Installed apps could not be refreshed; previous app results were kept."
        var mediaNotice = "Allow media access to show pictures, videos and music."
        // Publish whichever catalogue finishes first. Waiting for app discovery
        // before publishing media (or the reverse) makes a fast source appear slow.
        coroutineScope {
            val appsJob = launch {
                val apps = runCatching {
                    withContext(Dispatchers.IO) { AndroidFileCatalog.installedApps(context) }
                }
                apps.onSuccess { foundApps ->
                    items.removeAll { it.category == FileCentreCategory.APPS }
                    items.addAll(foundApps)
                    appNotice = "${foundApps.size} installed app(s) available."
                }
            }
            val mediaJob = launch {
                val report = runCatching {
                    withContext(Dispatchers.IO) {
                        if (AndroidFileCatalog.hasMediaAccess(context, category)) {
                            AndroidFileCatalog.scanMediaReport(context, pageSize = 120)
                        } else null
                    }
                }.getOrNull()
                if (report != null) {
                    // Match the guarded refresh paths below: a provider failure or
                    // missing permission must not erase a cached category. A successful
                    // empty scan may replace that category with an empty result.
                    val refreshedCategories = FileCentreMediaPermissionPolicy.refreshedCategories(
                        FileCentreCategory.ALL_FILES,
                        report.unavailableCategories,
                        report.failedCategories
                    )
                    items.removeAll { it.category in refreshedCategories }
                    items.addAll(report.items)
                    lastMediaScanCategory = category
                    mediaPageOffsets = report.nextOffsets
                    mediaHasMore = report.hasMoreCategories
                    mediaNotice = report.userMessage()
                } else {
                    lastMediaScanCategory = null
                }
            }
            appsJob.join()
            mediaJob.join()
        }
        notice = "$mediaNotice $appNotice"
        val snapshot = items.toList()
        withContext(Dispatchers.IO) { FileCentreIndexCache.write(context, snapshot) }
        loading = false
        initialCatalogReady = true
    }

    LaunchedEffect(category, search, sortMode, initialCatalogReady, mediaHasMore, mediaPageOffsets) {
        // Keep the initial composition bound appropriate for low-memory phones,
        // including after category, search, or sort changes.
        displayLimit = if (lowRamDevice) 24 else 60
        val needsCompleteMedia = search.isNotBlank() || sortMode != "Recent"
        val mediaCategory = category in setOf(
            FileCentreCategory.ALL_FILES,
            FileCentreCategory.PICTURES,
            FileCentreCategory.VIDEOS,
            FileCentreCategory.MUSIC
        )
        if (!initialCatalogReady || !needsCompleteMedia || !mediaCategory || mediaHasMore.isEmpty()) {
            return@LaunchedEffect
        }
        // Debounce typing so we do not start a full-library scan for every key.
        delay(350)
        loading = true
        notice = if (search.isNotBlank()) {
            "Searching the complete phone media library…"
        } else {
            "Preparing the complete library for sorting…"
        }
        val report = withContext(Dispatchers.IO) {
            AndroidFileCatalog.scanRemainingMedia(context, category, mediaPageOffsets, mediaHasMore)
        }
        val existingMediaIds = items.mapTo(HashSet()) { it.id }
        items.addAll(report.items.filter { existingMediaIds.add(it.id) })
        mediaPageOffsets = report.nextOffsets
        mediaHasMore = report.hasMoreCategories
        val snapshot = items.toList()
        withContext(Dispatchers.IO) { FileCentreIndexCache.write(context, snapshot) }
        loading = false
        notice = when {
            report.failedCategories.isNotEmpty() -> "Some media could not be searched. Check access and try again."
            report.unavailableCategories.isNotEmpty() -> "Search includes all media you have allowed NeaRer to access."
            else -> "Complete accessible media library is ready."
        }
    }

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
            runCatching { AndroidFileCatalog.scanMediaReport(context, pageSize = 120) }.getOrElse {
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
        mediaPageOffsets = report.nextOffsets
        mediaHasMore = report.hasMoreCategories
        val refreshedMediaCategories = setOf(
            FileCentreCategory.PICTURES,
            FileCentreCategory.VIDEOS,
            FileCentreCategory.MUSIC
        ) - report.unavailableCategories - report.failedCategories
        val refreshedApps = appsResult.getOrNull()
        // A successful but empty PackageManager response is not a trustworthy
        // refresh: NeaRer itself should be visible, so retain the last good app index.
        val appScanSucceeded = !refreshedApps.isNullOrEmpty()
        val refreshedCategories = buildSet {
            if (appScanSucceeded) add(FileCentreCategory.APPS)
            addAll(refreshedMediaCategories)
        }
        items.removeAll { it.category in refreshedCategories }
        if (appScanSucceeded) items.addAll(refreshedApps)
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
        val appNotice = when {
            appScanSucceeded -> "${refreshedApps?.size ?: 0} installed app(s) available."
            appsResult.isSuccess -> "No installed apps were returned; previous app results were kept."
            else -> "Installed apps could not be refreshed; previous app results were kept."
        }
        notice = report.userMessage() + " " + appNotice
    }

    // Keep filtering/sorting derived from the catalogue state instead of
    // repeating a full-library sort during unrelated UI recompositions.
    val visible by remember(category, search, sortMode) {
        derivedStateOf {
            items.filter { item ->
                (when (category) {
                    FileCentreCategory.ALL_FILES -> true
                    FileCentreCategory.FAVOURITES -> item.id in favouriteIds
                    FileCentreCategory.RECENT -> item.id in recentIds
                    else -> item.category == category
                }) && (search.isBlank() || item.name.contains(search.trim(), ignoreCase = true))
            }.let { matches ->
                when (sortMode) {
                    "Name" -> matches.sortedBy { it.name.lowercase(Locale.getDefault()) }
                    "Largest" -> matches.sortedByDescending { it.sizeBytes }
                    else -> if (category == FileCentreCategory.RECENT) {
                        matches.sortedBy { recentIds.indexOf(it.id).let { index -> if (index < 0) Int.MAX_VALUE else index } }
                    } else matches.sortedByDescending { it.modifiedSeconds }
                }
            }
        }
    }
    // A basket may contain hundreds or thousands of files. Use a set for
    // membership checks so rendering the grid does not repeatedly scan the list.
    val selectedIdSet by remember { derivedStateOf { selected.toHashSet() } }
    val selectedItems by remember { derivedStateOf { items.filter { it.id in selectedIdSet } } }
    val unavailableSelectionCount = (selected.size - selectedItems.size).coerceAtLeast(0)

    LaunchedEffect(initialCatalogReady, savedItemsRestoreComplete, selected.toList()) {
        if (!initialCatalogReady || !savedItemsRestoreComplete) return@LaunchedEffect
        val knownIds = items.mapTo(HashSet()) { it.id }
        val missingIds = selected.filterNot { it in knownIds }
        if (missingIds.isEmpty()) return@LaunchedEffect
        val restoredSelections = withContext(Dispatchers.IO) {
            missingIds.mapNotNull { id -> AndroidFileCatalog.restoreSelectedItem(context, id) }
        }
        val latestIds = items.mapTo(HashSet()) { it.id }
        items.addAll(restoredSelections.filter { latestIds.add(it.id) })
        val unresolved = missingIds.size - restoredSelections.size
        if (unresolved > 0) {
            notice = "$unresolved saved selection(s) could not be reopened. They remain listed in your basket; choose those files again or clear them."
        }
    }

    LaunchedEffect(category, hasAccess, initialCatalogReady) {
        if (!initialCatalogReady) return@LaunchedEffect
        if (category in listOf(FileCentreCategory.ALL_FILES, FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC) &&
            hasAccess && category != lastMediaScanCategory
        ) {
            loading = true
            val scanReport = withContext(Dispatchers.IO) {
                AndroidFileCatalog.scanMediaReport(context, category, pageSize = 120)
            }
            mediaPageOffsets = scanReport.nextOffsets
            mediaHasMore = scanReport.hasMoreCategories
            val refreshedItems = scanReport.items
            // Category navigation can trigger a partial scan too. Keep the last
            // known-good entries for categories whose access/provider query failed.
            val refreshedCategories = FileCentreMediaPermissionPolicy.refreshedCategories(
                category,
                scanReport.unavailableCategories,
                scanReport.failedCategories
            )
            items.removeAll { it.category in refreshedCategories }
            items.addAll(refreshedItems)
            lastMediaScanCategory = category
            val snapshot = items.toList()
            withContext(Dispatchers.IO) { FileCentreIndexCache.write(context, snapshot) }
            loading = false
            notice = scanReport.userMessage()
        }
    }

    // The file centre owns the full content area. Keep the top chrome compact
    // so the phone library grid, not a large promotional card, gets the screen.
    Box(modifier = modifier.fillMaxSize()) {
    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            // The selection dock overlays the bottom edge of the scroll area.
            // Reserve only its compact height, and only while it is visible.
            .padding(bottom = if (selected.isNotEmpty()) 78.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextButton(onClick = onBackToShareHome) {
                Text("‹", color = Mint, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("NeaRer Share", color = White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text("On this phone • ${visible.size} items", color = Muted, fontSize = 10.sp)
            }
            Surface(
                color = if (loading) Gold.copy(alpha = 0.14f) else Mint.copy(alpha = 0.12f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    if (loading) "Scanning" else "On this phone",
                    color = if (loading) Gold else Mint,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
            TextButton(onClick = { if (!loading) refreshRequested++ }, enabled = !loading) {
                Text("↻", color = Gold, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
        }
        val categoryEntries = primaryCategories + if (showMoreCategories) secondaryCategories else emptyList()
        val categoryChoices = categoryEntries.map { it to it.label } +
            (null to if (showMoreCategories) "Less" else "More")
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            categoryChoices.chunked(categoryChoices.size.coerceAtLeast(1)).forEach { rowChoices ->
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowChoices.forEach { (entry, label) ->
                        FilterChip(
                            modifier = Modifier.weight(1f),
                            selected = if (entry == null) showMoreCategories else category == entry,
                            onClick = {
                                if (entry == null) {
                                    if (showMoreCategories && category in secondaryCategories) {
                                        category = FileCentreCategory.ALL_FILES
                                        showMoreCategories = false
                                    } else {
                                        showMoreCategories = !showMoreCategories
                                    }
                                } else {
                                    category = entry
                                    if (entry in secondaryCategories) showMoreCategories = true
                                    if (entry == FileCentreCategory.CONTACTS) {
                                        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                                            loading = true
                                            scope.launch {
                                                val contacts = withContext(Dispatchers.IO) {
                                                    runCatching { AndroidFileCatalog.scanContacts(context) }.getOrDefault(emptyList())
                                                }
                                                items.removeAll { it.category == FileCentreCategory.CONTACTS }
                                                items.addAll(contacts)
                                                loading = false
                                                notice = "Loaded " + contacts.size + " contacts. Select the people you want to share."
                                            }
                                        } else {
                                            notice = "Allow contacts access only if you want to share contacts. NeaRer will not upload them."
                                        }
                                    }
                                }
                            },
                            label = { Text(label, fontSize = 10.sp, maxLines = 1) }
                        )
                    }
                    repeat(4 - rowChoices.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (activeTransferName.isNotBlank()) {
            ShareTransferJourneyVisual(
                fileName = activeTransferName,
                transferIdentity = transferIdentity,
                progress = transferProgress,
                incoming = transferIsIncoming,
                paused = transferPaused,
                transferStatus = transferStatus,
                completed = transferCompleted,
                sentUnverified = transferSentUnverified,
                previewUri = transferPreviewUri
            )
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
                                        item.status.contains("waiting for turn", ignoreCase = true) -> "Waiting for your turn…"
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
            // Keep Android's document/folder pickers available without a large
            // boxed panel that pushes the actual phone library down the screen.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { documentPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Mint)
                ) { Text("＋ Choose files", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                Button(
                    onClick = { folderPicker.launch(null) },
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold)
                ) { Text("Browse folder", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
            }
        }

        val selectableVisibleIds = visible.take(displayLimit).filter { it.uri != null || it.packageName != null || it.contactId != null }.map { it.id }
        val allVisibleSelected = selectableVisibleIds.isNotEmpty() && selectableVisibleIds.all { it in selectedIdSet }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${selectableVisibleIds.size} shown", color = Muted, fontSize = 10.sp, modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    if (allVisibleSelected) selected.removeAll(selectableVisibleIds.toSet())
                    else selected.addAll(selectableVisibleIds.filter { it !in selectedIdSet })
                    notice = if (allVisibleSelected) "Your selection is clear." else "${selectableVisibleIds.size} visible file(s) selected."
                },
                enabled = selectableVisibleIds.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Gold),
                shape = RoundedCornerShape(11.dp)
            ) { Text(if (allVisibleSelected) "Clear" else "Select all", fontSize = 10.sp) }
        }
        if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Mint)
        val needsMediaPermission = when (category) {
            FileCentreCategory.ALL_FILES -> missingMediaCategories.isNotEmpty()
            FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC -> category in missingMediaCategories
            else -> false
        }
        if (needsMediaPermission) {
            val missingLabels = missingMediaCategories.map { it.label.lowercase() }
            Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (hasAccess) "Show more of your phone files" else "Allow NeaRer to show your phone files",
                        color = White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (category == FileCentreCategory.ALL_FILES && hasAccess) {
                            "Some media access is still off" +
                                (if (missingLabels.isNotEmpty()) ": " + missingLabels.joinToString(", ") else "") +
                                ". Files already available will stay visible."
                        } else {
                            "Android will ask for permission to read the photos, videos and music you choose to make available. NeaRer cannot switch this on without your approval."
                        },
                        color = Muted,
                        fontSize = 12.sp
                    )
                    Button(
                        onClick = {
                            permissionLauncher.launch(AndroidFileCatalog.mediaPermissionsFor(category))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Midnight)
                    ) { Text(if (hasAccess) "Allow access to more phone files" else "Allow access to phone media") }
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
                val columnCount = 2
                // BoxWithConstraints is a Box: its direct children overlap.
                // Put every file row in a Column so the grid grows vertically.
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    visible.take(displayLimit).chunked(columnCount).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { item ->
                                Box(modifier = Modifier.weight(1f)) {
                                    FileCentreTile(
                                        item = item,
                                        selected = item.id in selectedIdSet,
                                        favourite = item.id in favouriteIds,
                                        onToggleFavourite = { toggleFavourite(item.id) },
                                        context = context,
                                        onClick = {
                                            if (item.category == FileCentreCategory.APPS && item.packageName != null && item.uri == null) {
                                                if (item.id in selectedIdSet) {
                                                    selected.remove(item.id)
                                                    notice = "${item.name} removed from your basket."
                                                } else {
                                                    selected.add(item.id)
                                                    markRecent(item.id)
                                                    notice = "${item.name} added. Its app files will be prepared when you send."
                                                }
                                            } else if (item.uri != null || item.contactId != null) {
                                                markRecent(item.id)
                                                if (item.id in selectedIdSet) selected.remove(item.id) else selected.add(item.id)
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

        val canLoadAnotherMediaPage = when (category) {
            FileCentreCategory.ALL_FILES -> mediaHasMore.isNotEmpty()
            FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC ->
                category in mediaHasMore
            else -> false
        }
        if (visible.size > displayLimit || canLoadAnotherMediaPage) {
            TextButton(
                onClick = {
                    if (displayLimit < visible.size) {
                        displayLimit = (displayLimit + 60).coerceAtMost(visible.size)
                    } else if (canLoadAnotherMediaPage && !loading) {
                        loading = true
                        notice = "Loading the next group of phone files…"
                        scope.launch {
                            val report = withContext(Dispatchers.IO) {
                                AndroidFileCatalog.scanMediaReport(
                                    context,
                                    category,
                                    pageSize = 120,
                                    offsets = mediaPageOffsets
                                )
                            }
                            report.items.forEach { found ->
                                if (items.none { it.id == found.id }) items.add(found)
                            }
                            mediaPageOffsets = report.nextOffsets
                            mediaHasMore = report.hasMoreCategories
                            val snapshot = items.toList()
                            withContext(Dispatchers.IO) { FileCentreIndexCache.write(context, snapshot) }
                            loading = false
                            notice = if (report.items.isEmpty()) {
                                "No more accessible media files were found."
                            } else {
                                "${report.items.size} more files added to your phone library."
                            }
                        }
                    }
                },
                enabled = !loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (displayLimit < visible.size) "Show more files (${visible.size - displayLimit} remaining)"
                    else if (loading) "Loading more files…"
                    else "Load more phone files",
                    color = Gold,
                    fontWeight = FontWeight.Bold
                )
            }
        }


    }

    // Persistent selection dock: remains visible while the file grid scrolls.
    if (selected.isNotEmpty()) {
        Surface(
            color = Midnight,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, Gold.copy(alpha = 0.5f)),
            shadowElevation = 12.dp,
            modifier = Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(color = Gold, shape = RoundedCornerShape(50), modifier = Modifier.size(30.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("✓", color = Midnight, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        "${selectedItems.size} ready · ${selected.size} selected · ${AndroidFileCatalog.formatSize(selectedItems.sumOf { it.sizeBytes })}",
                        color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1
                    )
                    if (savedItemsRestoreComplete && unavailableSelectionCount > 0) {
                        Text(
                            "$unavailableSelectionCount unavailable saved item(s). Re-select or clear.",
                            color = Color(0xFFFFC66D), fontSize = 9.sp, maxLines = 1
                        )
                    }
                    if (unavailableSelectionCount == 0 && selectedItems.any { it.uri == null && (it.packageName != null || it.contactId != null) }) {
                        Text("Apps and contacts prepared when sending", color = Muted, fontSize = 9.sp, maxLines = 1)
                    }
                }
                TextButton(
                    onClick = { selected.clear(); showBasketItems = false },
                    enabled = !isPreparingShare
                ) {
                    Text("Clear", color = White, fontSize = 12.sp)
                }
                Button(
                    onClick = {
                        if (isPreparingShare) return@Button
                        if (!connected) {
                            notice = "Connect to a nearby NeaRer phone to send directly."
                            onFindNearby()
                        } else {
                            isPreparingShare = true
                            notice = "Preparing and checking every selected file…"
                            val selectionSnapshot = selectedItems.toList()
                            scope.launch {
                                try {
                                    val outcome = withContext(Dispatchers.IO) {
                                        val ready = mutableListOf<FileCentreItem>()
                                        val failures = mutableListOf<String>()
                                        selectionSnapshot.forEach { item ->
                                            try {
                                                val prepared = when {
                                                    item.contactId != null -> null
                                                    item.packageName != null && item.uri == null ->
                                                        AndroidFileCatalog.exportInstalledApp(context, item)
                                                    else -> {
                                                        val uri = requireNotNull(item.uri) { "No file reference" }
                                                        val canRead =
                                                            runCatching { context.contentResolver.openFileDescriptor(uri, "r")?.use { true } }.getOrNull()
                                                                ?: runCatching { context.contentResolver.openInputStream(uri)?.use { true } }.getOrNull()
                                                                ?: false
                                                        check(canRead) { "File is no longer accessible" }
                                                        item
                                                    }
                                                }
                                                if (prepared != null) ready.add(prepared)
                                            } catch (failure: Exception) {
                                                failures.add("${item.name}: ${failure.localizedMessage ?: "unavailable"}")
                                            }
                                        }
                                        val contacts = selectionSnapshot.filter { it.contactId != null }
                                        if (contacts.isNotEmpty()) {
                                            try {
                                                ready.add(AndroidFileCatalog.exportContactsBundle(context, contacts))
                                            } catch (failure: Exception) {
                                                failures.add("Contacts: ${failure.localizedMessage ?: "could not export"}")
                                            }
                                        }
                                        Triple(ready, failures, selectionSnapshot.size)
                                    }
                                    val uris = outcome.first.mapNotNull { it.uri }.distinct()
                                    if (uris.isEmpty()) {
                                        notice = "Nothing could be sent. " + outcome.second.take(2).joinToString("; ")
                                    } else {
                                        val first = outcome.first.firstOrNull { it.uri != null }
                                        val preview = first?.takeIf {
                                            it.category == FileCentreCategory.PICTURES || it.category == FileCentreCategory.VIDEOS
                                        }?.uri
                                        awaitingSendStatus = transferStatus
                                        onSendFilesWithPreview(uris, preview)
                                        notice = buildString {
                                            append("NeaRer is checking the connection and transfer queue for ${uris.size} file(s)…")
                                            if (outcome.second.isNotEmpty()) append(" ${outcome.second.size} item(s) could not be prepared: ${outcome.second.take(3).joinToString("; ")}")
                                        }
                                    }
                                } catch (failure: Exception) {
                                    notice = "Could not prepare selection: ${failure.localizedMessage ?: "please try again"}"
                                } finally {
                                    isPreparingShare = false
                                }
                            }
                        }
                    },
                    enabled = selectedItems.isNotEmpty() && !isPreparingShare,
                    modifier = Modifier.size(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Midnight),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    if (isPreparingShare) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Midnight,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("➤", color = Midnight, fontSize = 25.sp, fontWeight = FontWeight.Black)
                    }
                }
                Button(
                    onClick = {
                        if (isPreparingShare) return@Button
                        isPreparingShare = true
                        notice = "Preparing files for other apps…"
                        val selectionSnapshot = selectedItems.toList()
                        scope.launch {
                            try {
                                val outcome = withContext(Dispatchers.IO) {
                                    val ready = mutableListOf<FileCentreItem>()
                                    val failures = mutableListOf<String>()
                                    selectionSnapshot.forEach { item ->
                                        try {
                                            val prepared = when {
                                                item.contactId != null -> null
                                                item.packageName != null && item.uri == null ->
                                                    AndroidFileCatalog.exportInstalledApp(context, item)
                                                else -> {
                                                    val uri = requireNotNull(item.uri) { "No file reference" }
                                                    val canRead =
                                                        runCatching { context.contentResolver.openFileDescriptor(uri, "r")?.use { true } }.getOrNull()
                                                            ?: runCatching { context.contentResolver.openInputStream(uri)?.use { true } }.getOrNull()
                                                            ?: false
                                                    check(canRead) { "File is no longer accessible" }
                                                    item
                                                }
                                            }
                                            if (prepared != null) ready.add(prepared)
                                        } catch (failure: Exception) {
                                            failures.add("${item.name}: ${failure.localizedMessage ?: "unavailable"}")
                                        }
                                    }
                                    val contacts = selectionSnapshot.filter { it.contactId != null }
                                    if (contacts.isNotEmpty()) {
                                        try {
                                            ready.add(AndroidFileCatalog.exportContactsBundle(context, contacts))
                                        } catch (failure: Exception) {
                                            failures.add("Contacts: ${failure.localizedMessage ?: "could not export"}")
                                        }
                                    }
                                    Triple(ready.mapNotNull { it.uri }.distinct(), failures, selectionSnapshot.size)
                                }
                                if (outcome.first.isEmpty()) {
                                    notice = "No files are available to share. " + outcome.second.take(3).joinToString("; ")
                                } else {
                                    val mimeTypes = outcome.first.mapNotNull { context.contentResolver.getType(it) }.distinct()
                                    val mime = when {
                                        mimeTypes.isEmpty() -> "*/*"
                                        mimeTypes.size == 1 -> mimeTypes.first()
                                        else -> "*/*"
                                    }
                                    val intent = if (outcome.first.size == 1) {
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = context.contentResolver.getType(outcome.first.first()) ?: mime
                                            putExtra(Intent.EXTRA_STREAM, outcome.first.first())
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            clipData = ClipData.newUri(
                                                context.contentResolver,
                                                "NeaRer shared file",
                                                outcome.first.first()
                                            )
                                        }
                                    } else {
                                        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                            type = mime
                                            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(outcome.first))
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            clipData = ClipData.newUri(
                                                context.contentResolver,
                                                "NeaRer shared files",
                                                outcome.first.first()
                                            ).also { clip ->
                                                outcome.first.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
                                            }
                                        }
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share with"))
                                    notice = "Opened Android sharing for ${outcome.first.size} file(s)." +
                                        if (outcome.second.isNotEmpty()) " ${outcome.second.size} item(s) could not be prepared." else ""
                                }
                            } catch (failure: Exception) {
                                notice = "Could not open sharing: ${failure.localizedMessage ?: "no compatible app found"}"
                            } finally {
                                isPreparingShare = false
                            }
                        }
                    },
                    enabled = selectedItems.isNotEmpty() && !isPreparingShare,
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF244B68), contentColor = White),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    if (isPreparingShare) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(19.dp),
                            color = White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("↗", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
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
        Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (item.packageName != null) {
                val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
                    initialValue = null,
                    item.packageName
                ) {
                    value = withContext(Dispatchers.IO) {
                        fileCentreThumbnailSemaphore.withPermit {
                            runCatching {
                            val icon = AndroidFileCatalog.appIcon(context, item.packageName)
                            if (icon == null) null else {
                                val bmp = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
                                val canvas = android.graphics.Canvas(bmp)
                                icon.setBounds(0, 0, 96, 96)
                                icon.draw(canvas)
                                bmp.asImageBitmap()
                            }
                        }.getOrNull()
                        }
                    }
                }
                if (bitmap != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth().aspectRatio(1.28f),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFF101A2B)) {
                            Image(bitmap!!, contentDescription = item.name, modifier = Modifier.size(72.dp).padding(4.dp))
                        }
                    }
                } else {
                    FileTypePreview("APP")
                }
            } else {
                val thumbnail by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
                    initialValue = item.uri?.let { fileCentreThumbnailCache.get(it.toString()) },
                    item.uri,
                    item.mimeType,
                    item.category
                ) {
                    if (value == null) {
                        value = withContext(Dispatchers.IO) {
                            fileCentreThumbnailSemaphore.withPermit {
                                loadFileCentreThumbnail(context, item)
                            }
                        }
                    }
                }
                if (thumbnail != null) {
                    Image(
                        thumbnail!!,
                        contentDescription = item.name,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1.28f).clip(RoundedCornerShape(12.dp)),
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
        modifier = Modifier.fillMaxWidth().aspectRatio(1f)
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
                val appBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
                    initialValue = null,
                    item.packageName
                ) {
                    val packageName = item.packageName
                    value = if (packageName == null) null else withContext(Dispatchers.IO) {
                        fileCentreThumbnailSemaphore.withPermit {
                            runCatching {
                                AndroidFileCatalog.appIcon(context, packageName)?.let { drawable ->
                                    val bitmap = android.graphics.Bitmap.createBitmap(
                                        96, 96, android.graphics.Bitmap.Config.ARGB_8888
                                    )
                                    val canvas = android.graphics.Canvas(bitmap)
                                    drawable.setBounds(0, 0, 96, 96)
                                    drawable.draw(canvas)
                                    bitmap.asImageBitmap()
                                }
                            }.getOrNull()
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
                            Image(appBitmap!!, contentDescription = "${item.name} app icon", modifier = Modifier.size(34.dp))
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