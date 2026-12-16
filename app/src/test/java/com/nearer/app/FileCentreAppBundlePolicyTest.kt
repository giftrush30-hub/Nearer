package com.nearer.app

import org.junit.Assert.assertDoesNotThrow
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

class FileCentreAppBundlePolicyTest {
    @Test
    fun acceptsReadableBaseApkAndEveryDeclaredSplit() {
        val base = apkFile("base")
        val split = apkFile("split")
        try {
            assertDoesNotThrow {
                FileCentreAppBundlePolicy.validateSourceFiles(base, listOf(split))
            }
        } finally {
            base.delete()
            split.delete()
        }
    }

    @Test
    fun rejectsMissingRequiredSplitInsteadOfSilentlyDroppingIt() {
        val base = apkFile("base")
        val missingSplit = File(base.parentFile, "missing-split.apk")
        try {
            assertThrows(IllegalArgumentException::class.java) {
                FileCentreAppBundlePolicy.validateSourceFiles(base, listOf(missingSplit))
            }
        } finally {
            base.delete()
        }
    }

    @Test
    fun rejectsEmptyBaseApk() {
        val base = File.createTempFile("nearer-empty-base-", ".apk")
        try {
            assertThrows(IllegalArgumentException::class.java) {
                FileCentreAppBundlePolicy.validateSourceFiles(base, emptyList())
            }
        } finally {
            base.delete()
        }
    }

    private fun apkFile(prefix: String): File =
        File.createTempFile("nearer-$prefix-", ".apk").apply {
            writeBytes(byteArrayOf(0x50, 0x4b, 0x03, 0x04))
        }
}
