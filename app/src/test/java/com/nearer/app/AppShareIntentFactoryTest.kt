package com.nearer.app

import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class AppShareIntentFactoryTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test
    fun singleApkIsSharedAsAnActualPackageAttachment() {
        val apk = Uri.parse("content://com.nearer.app.files/appshare/nearer.apk")

        val intent = AppShareIntentFactory.create(
            context,
            listOf(AppShareAttachment(apk, "application/vnd.android.package-archive"))
        )

        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals("application/vnd.android.package-archive", intent.type)
        assertEquals(apk, intent.getParcelableExtra(Intent.EXTRA_STREAM) as Uri?)
        assertEquals(1, intent.clipData?.itemCount)
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test
    fun splitApkBundleIsSharedAsZipAndNotMislabelledAsApk() {
        val bundle = Uri.parse("content://com.nearer.app.files/nearer-share/split-app.zip")

        val intent = AppShareIntentFactory.create(
            context,
            listOf(AppShareAttachment(bundle, "application/zip"))
        )

        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals("application/zip", intent.type)
        assertEquals(bundle, intent.getParcelableExtra(Intent.EXTRA_STREAM) as Uri?)
    }

    @Test
    fun multipleAppAttachmentsKeepEveryUriAndReadGrant() {
        val first = Uri.parse("content://com.nearer.app.files/appshare/one.apk")
        val second = Uri.parse("content://com.nearer.app.files/nearer-share/two.zip")

        val intent = AppShareIntentFactory.create(
            context,
            listOf(
                AppShareAttachment(first, "application/vnd.android.package-archive"),
                AppShareAttachment(second, "application/zip")
            )
        )

        assertEquals(Intent.ACTION_SEND_MULTIPLE, intent.action)
        assertEquals("*/*", intent.type)
        assertEquals(listOf(first, second), intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM))
        assertEquals(2, intent.clipData?.itemCount)
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test
    fun duplicateUrisAreOnlyAttachedOnce() {
        val apk = Uri.parse("content://com.nearer.app.files/appshare/nearer.apk")
        val intent = AppShareIntentFactory.create(
            context,
            listOf(
                AppShareAttachment(apk, "application/vnd.android.package-archive"),
                AppShareAttachment(apk, "application/vnd.android.package-archive")
            )
        )

        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals(apk, intent.getParcelableExtra(Intent.EXTRA_STREAM) as Uri?)
        assertFalse(intent.action == Intent.ACTION_SEND_MULTIPLE)
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptySelectionCannotCreateAnEmptyShareIntent() {
        AppShareIntentFactory.create(context, emptyList())
    }
}
