package com.nearer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AppShareFileNamePolicyTest {
    @Test
    fun standaloneApkNameIncludesAppAndPackageIdentity() {
        assertEquals(
            "Maps-com.example.maps-v42.apk",
            AppShareFileNamePolicy.standaloneApkFileName("Maps", "com.example.maps", 42L)
        )
    }

    @Test
    fun unsafeLabelCharactersCannotCreateDirectoriesOrChangeExtension() {
        val name = AppShareFileNamePolicy.standaloneApkFileName("../../My App/Tools", "com.example.tools", 7L)

        assertEquals("My_App_Tools-com.example.tools-v7.apk", name)
        assertFalse(name.contains('/'))
        assertFalse(name.contains('\\'))
        assertFalse(name.contains(".."))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidPackageNameIsRejected() {
        AppShareFileNamePolicy.standaloneApkFileName("App", "../outside", 1L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeVersionCodeIsRejected() {
        AppShareFileNamePolicy.standaloneApkFileName("App", "com.example.app", -1L)
    }
}
