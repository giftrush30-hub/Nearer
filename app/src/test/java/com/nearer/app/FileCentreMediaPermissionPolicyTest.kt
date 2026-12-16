package com.nearer.app

import android.Manifest
import org.junit.Assert.assertEquals
import org.junit.Test

class FileCentreMediaPermissionPolicyTest {
    @Test
    fun preAndroid13RequiresLegacyExternalStoragePermissionForAllMedia() {
        val allMedia = setOf(
            FileCentreCategory.PICTURES,
            FileCentreCategory.VIDEOS,
            FileCentreCategory.MUSIC
        )

        assertEquals(allMedia, FileCentreMediaPermissionPolicy.missingCategories(32, emptySet()))
        assertEquals(
            emptySet<FileCentreCategory>(),
            FileCentreMediaPermissionPolicy.missingCategories(
                32,
                setOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            )
        )
    }

    @Test
    fun android13TracksImageVideoAndAudioPermissionsIndependently() {
        assertEquals(
            setOf(FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC),
            FileCentreMediaPermissionPolicy.missingCategories(
                33,
                setOf(Manifest.permission.READ_MEDIA_IMAGES)
            )
        )
        assertEquals(
            setOf(FileCentreCategory.PICTURES, FileCentreCategory.MUSIC),
            FileCentreMediaPermissionPolicy.missingCategories(
                33,
                setOf(Manifest.permission.READ_MEDIA_VIDEO)
            )
        )
        assertEquals(
            setOf(FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS),
            FileCentreMediaPermissionPolicy.missingCategories(
                33,
                setOf(Manifest.permission.READ_MEDIA_AUDIO)
            )
        )
    }

    @Test
    fun android14SelectedVisualAccessDoesNotPretendToGrantFullLibraryAccess() {
        assertEquals(
            setOf(FileCentreCategory.PICTURES, FileCentreCategory.VIDEOS, FileCentreCategory.MUSIC),
            FileCentreMediaPermissionPolicy.missingCategories(
                34,
                setOf(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            )
        )
    }

    @Test
    fun refreshReplacesOnlyCategoriesWhoseQueriesSucceeded() {
        assertEquals(
            setOf(FileCentreCategory.PICTURES, FileCentreCategory.MUSIC),
            FileCentreMediaPermissionPolicy.refreshedCategories(
                FileCentreCategory.ALL_FILES,
                unavailableCategories = setOf(FileCentreCategory.VIDEOS),
                failedCategories = emptySet()
            )
        )
        assertEquals(
            emptySet<FileCentreCategory>(),
            FileCentreMediaPermissionPolicy.refreshedCategories(
                FileCentreCategory.PICTURES,
                unavailableCategories = emptySet(),
                failedCategories = setOf(FileCentreCategory.PICTURES)
            )
        )
        assertEquals(
            setOf(FileCentreCategory.VIDEOS),
            FileCentreMediaPermissionPolicy.refreshedCategories(
                FileCentreCategory.VIDEOS,
                unavailableCategories = emptySet(),
                failedCategories = emptySet()
            )
        )
    }
}
