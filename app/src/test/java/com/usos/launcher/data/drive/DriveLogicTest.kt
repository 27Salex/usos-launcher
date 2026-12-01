package com.usos.launcher.data.drive

import com.usos.launcher.domain.AppEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class DriveLogicTest {
    private val mainSerial = 0L
    private val noCategory = -1
    private val dialer = "com.google.android.dialer"

    private fun app(packageName: String) = AppEntry(packageName, "Main", mainSerial, packageName, noCategory, null)
    private fun key(packageName: String) = AppEntry.configKey(packageName, mainSerial)

    @Test fun defaultsPickTheFirstInstalledOfEachKind() {
        val installed = listOf(app("com.google.android.apps.maps"), app("com.waze"), app("com.spotify.music"), app(dialer), app("com.whatsapp"))
        assertEquals(
            listOf(key("com.waze"), key("com.spotify.music"), key(dialer), key("com.whatsapp")),
            DriveLogic.defaultSlots(installed, dialer),
        )
    }

    @Test fun missingKindsLeaveAnEmptySlot() {
        val defaults = DriveLogic.defaultSlots(listOf(app("com.google.android.apps.maps")), dialerPackage = null)
        assertEquals(listOf(key("com.google.android.apps.maps"), "", "", ""), defaults)
    }

    @Test fun savedSlotsWinOverDefaultsAndAlwaysHaveFourSlots() {
        val defaults = listOf("a/0", "b/0", "c/0", "d/0")
        assertEquals(defaults, DriveLogic.resolve(saved = null, defaults))
        assertEquals(listOf("x/0", "", "", ""), DriveLogic.resolve(saved = "x/0", defaults))
        val changed = DriveLogic.replace(defaults, index = 1, key = "")
        assertEquals(changed, DriveLogic.decode(DriveLogic.encode(changed)))
    }
}
