package com.nearer.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppSharePackageFilesPolicyTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun keepsBaseAndEveryReadableSplitInInstallerOrder() {
        val base = temporaryFolder.newFile("base.apk")
        val config = temporaryFolder.newFile("split_config.apk")
        val language = temporaryFolder.newFile("split_language.apk")

        val result = AppSharePackageFilesPolicy.readablePackageFiles(base, listOf(config, language))

        assertEquals(listOf(base, config, language), result)
    }

    @Test
    fun rejectsPackageWhenAnySplitIsMissingInsteadOfSilentlyDroppingIt() {
        val base = temporaryFolder.newFile("base.apk")
        val missingSplit = File(temporaryFolder.root, "split_missing.apk")

        assertNull(AppSharePackageFilesPolicy.readablePackageFiles(base, listOf(missingSplit)))
    }

    @Test
    fun allowsSingleApkAndDeduplicatesRepeatedSplitPath() {
        val base = temporaryFolder.newFile("base.apk")

        val single = AppSharePackageFilesPolicy.readablePackageFiles(base, emptyList())
        val duplicate = AppSharePackageFilesPolicy.readablePackageFiles(base, listOf(base))

        assertEquals(listOf(base), single)
        assertEquals(listOf(base), duplicate)
        assertNotNull(single)
    }

    @Test
    fun rejectsMissingBaseApk() {
        val missingBase = File(temporaryFolder.root, "missing-base.apk")

        assertNull(AppSharePackageFilesPolicy.readablePackageFiles(missingBase, emptyList()))
    }
    @Test
    fun cacheCleanupExpiresOnlyAfterRetentionWindow() {
        val retention = AppShareCacheCleanupPolicy.DEFAULT_RETENTION_MILLIS
        val now = 10L * retention

        assertFalse(AppShareCacheCleanupPolicy.isExpired(now - retention + 1L, now, retention))
        assertTrue(AppShareCacheCleanupPolicy.isExpired(now - retention, now, retention))
    }

    @Test
    fun cacheCleanupKeepsUnknownFutureAndInvalidTimestamps() {
        assertFalse(AppShareCacheCleanupPolicy.isExpired(0L, 10_000L, 1_000L))
        assertFalse(AppShareCacheCleanupPolicy.isExpired(11_000L, 10_000L, 1_000L))
        assertFalse(AppShareCacheCleanupPolicy.isExpired(1_000L, 10_000L, 0L))
    }

}
