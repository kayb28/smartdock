package cu.axel.smartdock.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the workspaces model (F11): task-to-workspace
 * membership, active-workspace switching, visible tasks and the JSON
 * persistence round-trip with its degradation contract.
 *
 * Pure JUnit: android-free — membership is by task id (Int), the real
 * system freeform tasks, never by package name or overlay.
 */
class WorkspacesTest {
    private fun modelWithTasks(): Workspaces {
        val w = Workspaces()
        w.assignTask(7, 0)
        w.assignTask(9, 2)
        w.assignTask(11, 2)
        w.assignTask(13, 3)
        return w
    }

    // --- fresh state ---

    @Test fun freshModelHasNoTasksAndActiveZero() {
        val w = Workspaces()
        assertEquals(Workspaces.DEFAULT_WORKSPACE, w.activeWorkspace)
        assertEquals(0, w.taskCount())
        assertEquals(emptyList<Int>(), w.visibleTasks())
        assertEquals(emptyList<Int>(), w.tasksIn(0))
    }

    @Test fun workspaceCountIsFour() {
        assertEquals(4, Workspaces.WORKSPACE_COUNT)
        assertTrue(Workspaces.isValidWorkspace(0))
        assertTrue(Workspaces.isValidWorkspace(3))
        assertFalse(Workspaces.isValidWorkspace(-1))
        assertFalse(Workspaces.isValidWorkspace(4))
    }

    // --- assign / move ---

    @Test fun assignTaskStoresMembership() {
        val w = Workspaces()
        assertTrue(w.assignTask(7, 2))
        assertEquals(2, w.workspaceOf(7))
        assertTrue(w.containsTask(7))
        assertEquals(listOf(7), w.tasksIn(2))
        assertEquals(1, w.taskCount())
    }

    @Test fun assignTaskMovesTaskBetweenWorkspaces() {
        // Assign is the move operation: re-assigning a tracked task moves
        // it, it never ends up in two workspaces at once.
        val w = modelWithTasks()
        assertTrue(w.assignTask(9, 1))
        assertEquals(1, w.workspaceOf(9))
        assertEquals(listOf(11), w.tasksIn(2))
        assertEquals(listOf(9), w.tasksIn(1))
        assertEquals(4, w.taskCount())
    }

    @Test fun assignTaskRejectsInvalidWorkspace() {
        val w = Workspaces()
        assertFalse(w.assignTask(7, -1))
        assertFalse(w.assignTask(7, 4))
        assertFalse(w.assignTask(7, 99))
        assertNull(w.workspaceOf(7))
        assertEquals(0, w.taskCount())
    }

    @Test fun assignTaskRejectsNegativeTaskId() {
        val w = Workspaces()
        assertFalse(w.assignTask(-1, 0))
        assertFalse(w.assignTask(-42, 2))
        assertEquals(0, w.taskCount())
    }

    @Test fun assignTaskAcceptsBoundaryWorkspaces() {
        val w = Workspaces()
        assertTrue(w.assignTask(1, 0))
        assertTrue(w.assignTask(2, 3))
        assertEquals(0, w.workspaceOf(1))
        assertEquals(3, w.workspaceOf(2))
    }

    // --- remove / lookup ---

    @Test fun removeTaskRemovesAndReturnsTrue() {
        val w = modelWithTasks()
        assertTrue(w.removeTask(9))
        assertNull(w.workspaceOf(9))
        assertFalse(w.containsTask(9))
        assertEquals(listOf(11), w.tasksIn(2))
        assertEquals(3, w.taskCount())
    }

    @Test fun removeAbsentTaskReturnsFalse() {
        val w = modelWithTasks()
        assertFalse(w.removeTask(99))
        assertFalse(w.removeTask(-1))
        assertEquals(4, w.taskCount())
    }

    @Test fun workspaceOfReturnsNullForUnknownTask() {
        val w = modelWithTasks()
        assertNull(w.workspaceOf(99))
        assertNull(w.workspaceOf(-1))
    }

    @Test fun tasksInReturnsOnlyThatWorkspace() {
        val w = modelWithTasks()
        assertEquals(listOf(7), w.tasksIn(0))
        assertEquals(listOf(9, 11), w.tasksIn(2))
        assertEquals(listOf(13), w.tasksIn(3))
        assertEquals(emptyList<Int>(), w.tasksIn(1))
    }

    @Test fun tasksInEmptyForOutOfRangeWorkspace() {
        val w = modelWithTasks()
        assertEquals(emptyList<Int>(), w.tasksIn(-1))
        assertEquals(emptyList<Int>(), w.tasksIn(4))
    }

    // --- switching / visibility ---

    @Test fun switchToChangesActiveWorkspace() {
        val w = modelWithTasks()
        assertTrue(w.switchTo(2))
        assertEquals(2, w.activeWorkspace)
        assertEquals(listOf(9, 11), w.visibleTasks())
        assertTrue(w.switchTo(3))
        assertEquals(listOf(13), w.visibleTasks())
    }

    @Test fun switchToRejectsInvalidWorkspaceAndKeepsActive() {
        val w = modelWithTasks()
        assertTrue(w.switchTo(2))
        assertFalse(w.switchTo(-1))
        assertFalse(w.switchTo(4))
        assertFalse(w.switchTo(99))
        assertEquals(2, w.activeWorkspace)
        assertEquals(listOf(9, 11), w.visibleTasks())
    }

    @Test fun switchToSameWorkspaceIsNoopTrue() {
        val w = modelWithTasks()
        assertTrue(w.switchTo(0))
        assertEquals(0, w.activeWorkspace)
        assertEquals(listOf(7), w.visibleTasks())
    }

    @Test fun visibleTasksEmptyWhenActiveHasNoTasks() {
        val w = modelWithTasks()
        assertTrue(w.switchTo(1))
        assertEquals(emptyList<Int>(), w.visibleTasks())
    }

    @Test fun clearEmptiesMembershipAndResetsActive() {
        val w = modelWithTasks()
        assertTrue(w.switchTo(3))
        w.clear()
        assertEquals(0, w.activeWorkspace)
        assertEquals(0, w.taskCount())
        assertEquals(emptyList<Int>(), w.visibleTasks())
        assertNull(w.workspaceOf(7))
    }

    // --- JSON persistence ---

    @Test fun jsonRoundTrip() {
        val w = modelWithTasks()
        assertTrue(w.switchTo(2))
        val text = w.toJson()
        assertEquals(
            """{"active":2,"tasks":[{"task":7,"ws":0},{"task":9,"ws":2},{"task":11,"ws":2},{"task":13,"ws":3}],"pkgs":[]}""",
            text
        )
        val parsed = Workspaces.fromJson(text)
        assertEquals(2, parsed.activeWorkspace)
        assertEquals(4, parsed.taskCount())
        assertEquals(0, parsed.workspaceOf(7))
        assertEquals(2, parsed.workspaceOf(9))
        assertEquals(2, parsed.workspaceOf(11))
        assertEquals(3, parsed.workspaceOf(13))
        assertEquals(listOf(9, 11), parsed.visibleTasks())
    }

    @Test fun jsonRoundTripEmpty() {
        val w = Workspaces()
        assertEquals("""{"active":0,"tasks":[],"pkgs":[]}""", w.toJson())
        val parsed = Workspaces.fromJson(w.toJson())
        assertEquals(0, parsed.activeWorkspace)
        assertEquals(0, parsed.taskCount())
    }

    @Test fun jsonDegradesToEmptyOnGarbage() {
        for (text in listOf<String?>(null, "", "  ", "not json", "{}", "[{", "[]")) {
            val parsed = Workspaces.fromJson(text)
            assertEquals(0, parsed.activeWorkspace)
            assertEquals(0, parsed.taskCount())
        }
    }

    @Test fun jsonSkipsEntriesWithOutOfRangeWorkspace() {
        val text =
            """{"active":0,"tasks":[{"task":7,"ws":0},{"task":9,"ws":4},{"task":11,"ws":-1}]}"""
        val parsed = Workspaces.fromJson(text)
        assertEquals(1, parsed.taskCount())
        assertEquals(0, parsed.workspaceOf(7))
        assertNull(parsed.workspaceOf(9))
        assertNull(parsed.workspaceOf(11))
    }

    @Test fun jsonSkipsEntriesWithNegativeTaskId() {
        val text =
            """{"active":0,"tasks":[{"task":-5,"ws":1},{"task":7,"ws":1}]}"""
        val parsed = Workspaces.fromJson(text)
        assertEquals(1, parsed.taskCount())
        assertEquals(1, parsed.workspaceOf(7))
    }

    @Test fun jsonSkipsEntriesMissingFields() {
        val text =
            """{"active":0,"tasks":[{"task":7},{"ws":1},{"task":9,"ws":2}]}"""
        val parsed = Workspaces.fromJson(text)
        assertEquals(1, parsed.taskCount())
        assertEquals(2, parsed.workspaceOf(9))
    }

    @Test fun jsonInvalidActiveFallsBackToZero() {
        val text = """{"active":9,"tasks":[{"task":7,"ws":1}]}"""
        val parsed = Workspaces.fromJson(text)
        assertEquals(0, parsed.activeWorkspace)
        assertEquals(1, parsed.workspaceOf(7))
    }

    @Test fun jsonKeepsValidEntriesAroundBrokenOnes() {
        // A truncated tail must not discard earlier entries.
        val text = """{"active":1,"tasks":[{"task":7,"ws":1},{"task":"""
        val parsed = Workspaces.fromJson(text)
        assertEquals(1, parsed.activeWorkspace)
        assertEquals(1, parsed.taskCount())
        assertEquals(1, parsed.workspaceOf(7))
    }

    @Test fun jsonDuplicateTaskIdLastWins() {
        val text =
            """{"active":0,"tasks":[{"task":7,"ws":0},{"task":7,"ws":3}]}"""
        val parsed = Workspaces.fromJson(text)
        assertEquals(1, parsed.taskCount())
        assertEquals(3, parsed.workspaceOf(7))
    }

    @Test fun parsedModelIsUsableForAssignAndSwitch() {
        val parsed = Workspaces.fromJson(
            """{"active":1,"tasks":[{"task":7,"ws":1}]}"""
        )
        assertTrue(parsed.assignTask(9, 1))
        assertTrue(parsed.switchTo(1))
        assertEquals(listOf(7, 9), parsed.visibleTasks())
        assertTrue(parsed.removeTask(7))
        assertEquals(listOf(9), parsed.visibleTasks())
    }

    // --- stable package membership (F11 runtime) ---

    @Test fun packageMembershipRoundTrips() {
        val ws = Workspaces()
        assertTrue(ws.assignPackage("com.example.app", 2))
        assertTrue(ws.assignPackage("org.other", 0))
        val back = Workspaces.fromJson(ws.toJson())
        assertEquals(2, back.workspaceOfPackage("com.example.app"))
        assertEquals(listOf("com.example.app"), back.packagesIn(2))
    }

    @Test fun packageMembershipRejectsGarbage() {
        val ws = Workspaces()
        assertFalse(ws.assignPackage("", 0))
        assertFalse(ws.assignPackage("bad pkg!", 0))
        assertFalse(ws.assignPackage("com.ok", 9))
        val back = Workspaces.fromJson(
            "{\"active\":0,\"tasks\":[],\"pkgs\":[{\"pkg\":\"bad pkg\",\"ws\":1},{\"pkg\":\"com.ok\",\"ws\":1}]}"
        )
        assertEquals(null, back.workspaceOfPackage("bad pkg"))
        assertEquals(1, back.workspaceOfPackage("com.ok"))
    }

    @Test fun oldJsonWithoutPkgsStillParses() {
        val back = Workspaces.fromJson("{\"active\":1,\"tasks\":[{\"task\":7,\"ws\":1}]}")
        assertEquals(1, back.activeWorkspace)
        assertEquals(1, back.workspaceOf(7))
        assertEquals(null, back.workspaceOfPackage("com.any"))
    }
}
