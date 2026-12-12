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
}
