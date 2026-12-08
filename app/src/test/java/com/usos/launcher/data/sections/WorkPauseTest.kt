package com.usos.launcher.data.sections

import com.usos.launcher.domain.Section
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkPauseTest {
    @Test fun profilePauseHidesOnlyProfileAppsByDefault() {
        assertTrue(WorkPause.hides(isQuiet = true, Section.WORK, profilePaused = true, manual = false, hideAll = false))
        assertFalse(WorkPause.hides(isQuiet = false, Section.WORK, profilePaused = true, manual = false, hideAll = false))
    }

    @Test fun hideAllHidesWholeWorkSectionWhenProfilePaused() {
        assertTrue(WorkPause.hides(false, Section.WORK, profilePaused = true, manual = false, hideAll = true))
        assertFalse(WorkPause.hides(false, Section.WORK, profilePaused = false, manual = false, hideAll = true))
        assertFalse(WorkPause.hides(false, Section.LEISURE, profilePaused = true, manual = false, hideAll = true))
    }

    @Test fun manualPauseAlwaysHidesWorkSection() {
        assertTrue(WorkPause.hides(false, Section.WORK, profilePaused = false, manual = true, hideAll = false))
        assertFalse(WorkPause.hides(false, Section.NONE, profilePaused = false, manual = true, hideAll = false))
        assertTrue(WorkPause.paused(profilePaused = false, manual = true))
        assertFalse(WorkPause.paused(profilePaused = false, manual = false))
    }
}
