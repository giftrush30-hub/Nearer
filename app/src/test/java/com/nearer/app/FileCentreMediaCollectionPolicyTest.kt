package com.nearer.app

import android.provider.MediaStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class FileCentreMediaCollectionPolicyTest {
    @Test
    @Config(sdk = [26])
    fun minimumSupportedAndroidUsesSupportedExternalCollections() {
        assertEquals(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            AndroidFileCatalog.mediaCollectionUri(FileCentreCategory.PICTURES, 26)
        )
        assertEquals(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            AndroidFileCatalog.mediaCollectionUri(FileCentreCategory.VIDEOS, 26)
        )
        assertEquals(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            AndroidFileCatalog.mediaCollectionUri(FileCentreCategory.MUSIC, 26)
        )
    }

    @Test
    @Config(sdk = [29])
    fun android10AndNewerUseMergedExternalVolumeCollections() {
        assertEquals(
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
            AndroidFileCatalog.mediaCollectionUri(FileCentreCategory.PICTURES, 29)
        )
        assertEquals(
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
            AndroidFileCatalog.mediaCollectionUri(FileCentreCategory.VIDEOS, 29)
        )
        assertEquals(
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
            AndroidFileCatalog.mediaCollectionUri(FileCentreCategory.MUSIC, 29)
        )
    }

    @Test
    fun nonMediaCategoriesDoNotProduceMediaStoreCollections() {
        assertNull(AndroidFileCatalog.mediaCollectionUri(FileCentreCategory.APPS, 35))
        assertNull(AndroidFileCatalog.mediaCollectionUri(FileCentreCategory.DOCUMENTS, 35))
    }
    @Test
    fun providerFailureIsNotReportedAsAnEmptyLibrary() {
        val report = AndroidFileCatalog.MediaScanReport(
            items = emptyList(),
            unavailableCategories = emptySet(),
            failedCategories = setOf(FileCentreCategory.PICTURES)
        )
        assertEquals(
            "NeaRer couldn't read your phone's media library. Check storage access or try again.",
            report.userMessage()
        )
    }

    @Test
    fun partialAccessIsExplainedWithoutHidingLoadedFiles() {
        val report = AndroidFileCatalog.MediaScanReport(
            items = emptyList(),
            unavailableCategories = setOf(FileCentreCategory.VIDEOS),
            failedCategories = emptySet()
        )
        assertEquals(
            "Allow access to the media categories you want to browse. You can still choose documents and share installed apps.",
            report.userMessage()
        )
    }

    @Test
    fun genuinelyEmptySuccessfulScanHasDifferentMessageFromProviderFailure() {
        val report = AndroidFileCatalog.MediaScanReport(
            items = emptyList(),
            unavailableCategories = emptySet(),
            failedCategories = emptySet()
        )
        assertEquals("No accessible photos, videos or music were found yet.", report.userMessage())
    }

    @Test
    fun partialProviderFailureKeepsLoadedLibraryAndOffersRecovery() {
        val report = AndroidFileCatalog.MediaScanReport(
            items = emptyList(),
            unavailableCategories = setOf(FileCentreCategory.MUSIC),
            failedCategories = setOf(FileCentreCategory.PICTURES)
        )
        assertEquals(
            "Some media categories could not be read and others are not accessible yet. Check access and try again.",
            report.userMessage()
        )
    }


    @Test
    fun android13PartialMediaPermissionDoesNotHideMissingCategories() {
        val missing = FileCentreMediaPermissionPolicy.missingCategories(
            33,
            setOf(android.Manifest.permission.READ_MEDIA_IMAGES)
        )
        assertEquals(setOf(FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC), missing)
    }

    @Test
    fun android14SelectedVisualAccessStillOffersFullVisualLibraryAccess() {
        val missing = FileCentreMediaPermissionPolicy.missingCategories(
            34,
            setOf(
                android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                android.Manifest.permission.READ_MEDIA_AUDIO
            )
        )
        assertEquals(setOf(FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS), missing)
    }

    @Test
    fun android14SelectedVisualAccessDoesNotHideMissingVisualCategories() {
        val missing = FileCentreMediaPermissionPolicy.missingCategories(
            34,
            setOf(
                android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                android.Manifest.permission.READ_MEDIA_IMAGES,
                android.Manifest.permission.READ_MEDIA_AUDIO
            )
        )
        assertEquals(setOf(FileCentreCategory.VIDEOS), missing)
    }

    @Test
    fun preAndroid13UsesLegacyStoragePermissionForAllMedia() {
        assertEquals(
            emptySet<FileCentreCategory>(),
            FileCentreMediaPermissionPolicy.missingCategories(
                32,
                setOf(android.Manifest.permission.READ_EXTERNAL_STORAGE)
            )
        )
        assertEquals(
            setOf(FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC),
            FileCentreMediaPermissionPolicy.missingCategories(32, emptySet())
        )
    }

    @Test
    fun partialAllFilesRefreshReplacesOnlySuccessfullyScannedCategories() {
        val refreshed = FileCentreMediaPermissionPolicy.refreshedCategories(
            FileCentreCategory.ALL_FILES,
            setOf(FileCentreCategory.VIDEOS),
            setOf(FileCentreCategory.MUSIC)
        )
        assertEquals(setOf(FileCentreCategory.PICTURES), refreshed)
    }

    @Test
    fun failedSingleCategoryRefreshDoesNotDeletePreviouslyIndexedFiles() {
        val refreshed = FileCentreMediaPermissionPolicy.refreshedCategories(
            FileCentreCategory.PICTURES,
            emptySet(),
            setOf(FileCentreCategory.PICTURES)
        )
        assertEquals(emptySet<FileCentreCategory>(), refreshed)
    }

    @Test
    fun successfulAllFilesRefreshCanReplaceAllMediaCategories() {
        val refreshed = FileCentreMediaPermissionPolicy.refreshedCategories(
            FileCentreCategory.ALL_FILES,
            emptySet(),
            emptySet()
        )
        assertEquals(
            setOf(FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC),
            refreshed
        )
    }
}
