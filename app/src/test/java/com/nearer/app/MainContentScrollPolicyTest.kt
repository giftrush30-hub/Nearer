package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainContentScrollPolicyTest {
    @Test
    fun independentlyScrollableDepartmentsDoNotReceiveParentVerticalScroll() {
        listOf(
            "Share", "Share Hub", "Studio", "Academy", "Library",
            "Business Center", "Movies", "File Hub", "Chats", "Scanner", "Backup & Restore", "People"
        ).forEach { destination ->
            assertFalse("$destination owns its vertical scrolling", MainContentScrollPolicy.shouldUseParentVerticalScroll(destination))
        }
    }

    @Test
    fun simpleContentDepartmentsKeepParentVerticalScroll() {
        listOf("Home", "Nearby", "Community", "Games", "Wallet", "Unknown")
            .forEach { destination ->
                assertTrue("$destination uses the activity scroll container", MainContentScrollPolicy.shouldUseParentVerticalScroll(destination))
            }
    }
}
