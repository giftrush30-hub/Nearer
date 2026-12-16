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
        val base = temporaryFolder.newFile("base.apk").apply { writeBytes(byteArrayOf(1)) }
        val config = temporaryFolder.newFile("split_config.apk").apply { writeBytes(byteArrayOf(2)) }
        val language = temporaryFolder.newFile("split_language.apk").apply { writeBytes(byteArrayOf(3)) }

        val result = AppSharePackageFilesPolicy.readablePackageFiles(base, listOf(config, language))

        assertEquals(listOf(base, config, language), result)
    }

    @Test
    fun rejectsPackageWhenAnySplitIsMissingInsteadOfSilentlyDroppingIt() {
        val base = temporaryFolder.newFile("base.apk").apply { writeBytes(byteArrayOf(1)) }
        val missingSplit = File(temporaryFolder.root, "split_missing.apk")

        assertNull(AppSharePackageFilesPolicy.readablePackageFiles(base, listOf(missingSplit)))
    }

    @Test
    fun allowsSingleApkAndDeduplicatesRepeatedSplitPath() {
        val base = temporaryFolder.newFile("base.apk").apply { writeBytes(byteArrayOf(1)) }

        val single = AppSharePackageFilesPolicy.readablePackageFiles(base, emptyList())
        val duplicate = AppSharePackageFilesPolicy.readablePackageFiles(base, listOf(base))

        assertEquals(listOf(base), single)
        assertEquals(listOf(base), duplicate)
        assertNotNull(single)
    }

    @Test
    fun rejectsEmptyBaseAndSplitApks() {
        val emptyBase = temporaryFolder.newFile("empty-base.apk")
        val nonEmptyBase = temporaryFolder.newFile("non-empty-base.apk").apply { writeBytes(byteArrayOf(1)) }
        val emptySplit = temporaryFolder.newFile("empty-split.apk")

        assertNull(AppSharePackageFilesPolicy.readablePackageFiles(emptyBase, emptyList()))
        assertNull(AppSharePackageFilesPolicy.readablePackageFiles(nonEmptyBase, listOf(emptySplit)))
    }

    @Test
    fun rejectsMissingBaseApk() {
        val missingBase = File(temporaryFolder.root, "missing-base.apk")

        assertNull(AppSharePackageFilesPolicy.readablePackageFiles(missingBase, emptyList()))
    }
    @Test
    fun cleanupOnlyRecognizesUuidPreparedDirectories() {
        assertTrue(AppShareCacheCleanupPolicy.isPreparedDirectoryName("550e8400-e29b-41d4-a716-446655440000"))
        assertFalse(AppShareCacheCleanupPolicy.isPreparedDirectoryName("outgoing"))
        assertFalse(AppShareCacheCleanupPolicy.isPreparedDirectoryName("incoming"))
        assertFalse(AppShareCacheCleanupPolicy.isPreparedDirectoryName("nearer-folder-shares"))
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
