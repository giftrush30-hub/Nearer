package com.nearer.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
