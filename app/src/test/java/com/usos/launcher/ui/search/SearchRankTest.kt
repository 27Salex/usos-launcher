package com.usos.launcher.ui.search

import com.usos.launcher.domain.AppEntry
import com.usos.launcher.domain.Section
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchRankTest {
    private fun item(label: String, section: Section) = SearchItem(
        AppEntry("p." + label.filter { it.isLetterOrDigit() }, "A", 0, label, 0, null),
        AppEntry.defaultCodeFor(label), section, frozen = false,
    )

    @Test fun exactStartFirstThenContainsThenLettersInOrderAcrossSections() {
        val items = listOf(
            item("Madium", Section.WORK),
            item("Lamar", Section.TALK),
            item("AmazingTV", Section.LEISURE),
            item("Amazon", Section.PERSONAL),
            item("Spotify", Section.NONE),
        )
        val labels = SearchFilter.ranked(items, "AM").map { it.app.label }
        assertEquals(listOf("AmazingTV", "Amazon", "Lamar", "Madium"), labels)
    }
}
