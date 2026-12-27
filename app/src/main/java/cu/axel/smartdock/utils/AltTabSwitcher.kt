package cu.axel.smartdock.utils

/**
 * Visual Alt+Tab switcher state (package 3 of 4): the MRU task list,
 * the selected index, advance/retreat with wrap, and cancel. Pure JVM,
 * same discipline as [Workspaces] and [AutoHideDock] — DockService owns
 * the overlay and the key events, this owns the decisions.
 *
 * The list is most-recent-first as the dock already keeps it; opening
 * preselects the NEXT task (index 1), so a quick Alt+Tab tap toggles to
 * the previous window like every desktop. A single task preselects
 * itself; an empty list never opens.
 */
class AltTabSwitcher<T>(
    tasks: List<T>,
) {
    /** MRU order, duplicates by identity removed, first wins. */
    val tasks: List<T> = tasks.distinct()

    var selectedIndex: Int = if (this.tasks.size > 1) 1 else 0
        private set

    var cancelled: Boolean = false
        private set

    val isOpenable: Boolean
        get() = tasks.isNotEmpty()

    fun selected(): T? = tasks.getOrNull(selectedIndex)

    /** Tab: next task, wrapping past the end back to the current one. */
    fun advance() {
        if (tasks.isEmpty()) return
        selectedIndex = (selectedIndex + 1) % tasks.size
    }

    /** Shift+Tab: previous task, wrapping past the start to the end. */
    fun retreat() {
        if (tasks.isEmpty()) return
        selectedIndex = (selectedIndex - 1 + tasks.size) % tasks.size
    }

    /** Esc / outside touch: close without switching. */
    fun cancel() {
        cancelled = true
    }

    /** What releasing Alt confirms: the selection, or null if cancelled. */
    fun confirm(): T? = if (cancelled) null else selected()

    companion object {
        /**
         * The switcher's list under F11 (Situs observation, PR #6): with
         * workspaces on, only the active workspace's tasks — plus pinned
         * ones, which the dock always shows — so Alt+Tab never surfaces
         * or fronts another desktop's window. An unassigned task (null
         * workspace) counts as active: the dock assigns it to the active
         * workspace on its next pass. Workspaces off: the full MRU list.
         */
        fun <T> visibleTasks(
            tasks: List<T>,
            workspacesEnabled: Boolean,
            activeWorkspace: Int,
            workspaceOf: (T) -> Int?,
            isPinned: (T) -> Boolean,
        ): List<T> {
            if (!workspacesEnabled) return tasks
            return tasks.filter { task ->
                isPinned(task) || (workspaceOf(task) ?: activeWorkspace) == activeWorkspace
            }
        }
    }
}
