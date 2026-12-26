package com.example.daylens

import com.example.daylens.data.AppUsage
import com.example.daylens.data.History
import com.example.daylens.data.ScreenUsage
import com.example.daylens.data.Unlock
import com.example.daylens.data.changedUsageDays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudChangesTest {
    private val app = AppUsage("2026-12-01", "example.app", 10, 20, true)
    private val screen = ScreenUsage("2026-12-02", 30, 40)
    private val unlock = Unlock(50, "2026-12-03")

    @Test fun unchangedRecordsAndOrderingDoNotQueueDates() {
        val other = app.copy(packageName = "other.app")
        val before = History(listOf(app, other), listOf(screen), listOf(unlock))
        val after = History(listOf(other, app), listOf(screen), listOf(unlock))
        assertTrue(changedUsageDays(before, after).isEmpty())
    }

    @Test fun additionsEditsAndDeletionsQueueTheirDates() {
        val before = History(listOf(app), listOf(screen), listOf(unlock))
        val after = History(listOf(app.copy(end = 25)), emptyList(), listOf(Unlock(60, "2026-12-04")))
        assertEquals(setOf("2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04"),
            changedUsageDays(before, after))
    }
}
