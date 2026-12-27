package cu.axel.smartdock.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AltTabSwitcherTest {
    @Test fun emptyListNeverOpens() {
        val switcher = AltTabSwitcher(emptyList<String>())
        assertFalse(switcher.isOpenable)
        assertNull(switcher.confirm())
        switcher.advance()
        switcher.retreat()
        assertNull(switcher.selected())
    }

    @Test fun openingPreselectsTheNextTask() {
        val switcher = AltTabSwitcher(listOf("actual", "anterior", "vieja"))
        assertTrue(switcher.isOpenable)
        assertEquals("anterior", switcher.selected())
        assertEquals("anterior", switcher.confirm())
    }

    @Test fun singleTaskPreselectsItself() {
        val switcher = AltTabSwitcher(listOf("única"))
        assertEquals("única", switcher.confirm())
    }

    @Test fun advanceWrapsAround() {
        val switcher = AltTabSwitcher(listOf("a", "b", "c"))
        switcher.advance()
        assertEquals("c", switcher.selected())
        switcher.advance()
        assertEquals("a", switcher.selected())
        switcher.advance()
        assertEquals("b", switcher.selected())
    }

    @Test fun retreatWrapsAround() {
        val switcher = AltTabSwitcher(listOf("a", "b", "c"))
        switcher.retreat()
        assertEquals("a", switcher.selected())
        switcher.retreat()
        assertEquals("c", switcher.selected())
    }

    @Test fun cancelConfirmsNothing() {
        val switcher = AltTabSwitcher(listOf("a", "b"))
        switcher.cancel()
        assertNull(switcher.confirm())
    }

    @Test fun duplicatesCollapseKeepingMruOrder() {
        val switcher = AltTabSwitcher(listOf("a", "b", "a", "c", "b"))
        assertEquals(listOf("a", "b", "c"), switcher.tasks)
    }

    // --- workspace filter (FIX1, Situs observation on PR #6) ---

    private data class Row(
        val name: String,
        val ws: Int?,
        val pinned: Boolean = false,
    )

    @Test fun workspacesOnHidesOtherDesktops() {
        val rows = listOf(Row("a", 0), Row("b", 1), Row("c", 0), Row("nueva", null))
        val visible =
            AltTabSwitcher.visibleTasks(
                rows,
                workspacesEnabled = true,
                activeWorkspace = 0,
                workspaceOf = { it.ws },
                isPinned = { it.pinned },
            )
        assertEquals(listOf("a", "c", "nueva"), visible.map { it.name })
    }

    @Test fun workspacesOffShowsEverything() {
        val rows = listOf(Row("a", 0), Row("b", 1))
        val visible =
            AltTabSwitcher.visibleTasks(
                rows,
                workspacesEnabled = false,
                activeWorkspace = 0,
                workspaceOf = { it.ws },
                isPinned = { it.pinned },
            )
        assertEquals(listOf("a", "b"), visible.map { it.name })
    }

    @Test fun pinnedTaskShowsInAnyWorkspace() {
        val rows = listOf(Row("a", 0), Row("fijada", 2, pinned = true), Row("b", 1))
        val visible =
            AltTabSwitcher.visibleTasks(
                rows,
                workspacesEnabled = true,
                activeWorkspace = 0,
                workspaceOf = { it.ws },
                isPinned = { it.pinned },
            )
        assertEquals(listOf("a", "fijada"), visible.map { it.name })
    }
}
