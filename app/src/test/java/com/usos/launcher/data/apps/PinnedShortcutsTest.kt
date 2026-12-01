package com.usos.launcher.data.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PinnedShortcutsTest {
    private val browserPackage = "com.android.chrome"
    private val webAppShortcutId = "https://example.com/app/?source=pwa#start"

    @Test fun virtualPackageRoundTripsAndHasNoKeySeparators() {
        val virtual = PinnedShortcuts.virtualPackage(browserPackage, webAppShortcutId)
        assertTrue(PinnedShortcuts.isPinned(virtual))
        assertFalse(virtual.contains('/'))
        assertFalse(virtual.contains('\n'))
        assertEquals(browserPackage to webAppShortcutId, PinnedShortcuts.decode(virtual))
    }

    @Test fun realPackagesAreNotPinned() {
        assertFalse(PinnedShortcuts.isPinned(browserPackage))
        assertNull(PinnedShortcuts.decode(browserPackage))
        assertNull(PinnedShortcuts.decode(PinnedShortcuts.PACKAGE_PREFIX + "not base64!"))
    }
}
