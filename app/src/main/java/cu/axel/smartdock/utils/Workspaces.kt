package cu.axel.smartdock.utils

/**
 * Virtual desktops / workspaces (F11): membership of freeform windows in
 * workspaces, the active workspace, and JSON persistence.
 *
 * Membership is by **task id** (Int) — the real system freeform tasks —
 * never by package name and never by overlay: switching workspaces means
 * moving/hiding those system tasks with the privileged wrapper calls,
 * not manipulating the dock's own windows (ROADMAP F11 triage, corrected
 * 2026-11-24). This file is only the model; the runtime that hides/shows
 * tasks, the UI and the F8 shortcut switching all live in later commits.
 *
 * v1 scope, fixed here and documented so later commits do not drift:
 * - Exactly [WORKSPACE_COUNT] (4) workspaces, indices 0..3.
 * - Workspaces are **global**, not per-display: the multi-display
 * question (global workspace vs one per display) is still open in the
 * ROADMAP triage and is NOT decided here.
 * - Membership is runtime state in memory; [toJson]/[fromJson] persist
 * it in the same hand-rolled JSON discipline as [ShortcutBindings]
 * (no org.json — android.jar stubs it out in JVM tests).
 * - This is a different axis from F7 (per-app geometry in the DB,
 * pixels) and F5 (named presets in SharedPreferences, percents):
 * workspaces partition windows, nothing else.
 *
 * Pure JVM — no android.* imports, no android.jar: the model and its
 * tests run under plain JUnit, the same discipline as [SnapZones] and
 * [KeyboardModifiers].
 *
 * Degradation contract (same as [ShortcutBindings]/[WindowPresets]):
 * invalid input degrades, never crashes — a negative task id or an
 * out-of-range workspace returns false/null/empty; garbage JSON parses
 * to an empty model and broken entries are skipped while valid ones
 * survive.
 */
class Workspaces {
    /** Task id → workspace index, in assignment order. */
    private val membership = LinkedHashMap<Int, Int>()

    /**
     * Package name → workspace index: the stable key that survives task
     * ids being recycled across reboots/service restarts (F11 runtime).
     * A task with no entry here is assigned to the active workspace when
     * first seen; a package entry places its next task back where it was.
     */
    private val packageMembership = LinkedHashMap<String, Int>()

    /** The workspace whose tasks are currently visible. Defaults to 0. */
    var activeWorkspace: Int = DEFAULT_WORKSPACE
        private set

    companion object {
        /** Number of workspaces in v1. */
        const val WORKSPACE_COUNT = 4

        /** Workspace a fresh model starts on, and where [clear] returns. */
        const val DEFAULT_WORKSPACE = 0

        /** True for a workspace index this model accepts (0..3). */
        fun isValidWorkspace(workspace: Int): Boolean =
            workspace in DEFAULT_WORKSPACE until WORKSPACE_COUNT

        /**
         * Parse a model back from [Workspaces.toJson] output.
         * Garbage → empty model; broken entries skipped; an out-of-range
         * active workspace falls back to [DEFAULT_WORKSPACE].
         */
        fun fromJson(text: String?): Workspaces {
            val out = Workspaces()
            if (text.isNullOrBlank()) return out
            val active = text.intField("active")
            if (active != null && isValidWorkspace(active)) out.activeWorkspace = active
            val tasksIdx = text.indexOf("\"tasks\"")
            if (tasksIdx < 0) return out
            val open = text.indexOf('[', tasksIdx)
            if (open < 0) return out
            val close = text.indexOf(']', open)
            // No closing bracket: parse what is there, truncated tail and all.
            val body = text.substring(open + 1, if (close < 0) text.length else close)
            var i = 0
            while (i < body.length) {
                val objStart = body.indexOf('{', i)
                if (objStart < 0) break
                val objEnd = body.indexOf('}', objStart)
                if (objEnd < 0) break // truncated entry: keep what parsed
                val entry = body.substring(objStart + 1, objEnd)
                i = objEnd + 1
                val task = entry.intField("task") ?: continue
                val ws = entry.intField("ws") ?: continue
                if (task < 0 || !isValidWorkspace(ws)) continue
                out.membership[task] = ws
            }
            val pkgsIdx = text.indexOf("\"pkgs\"")
            if (pkgsIdx >= 0) {
                val pOpen = text.indexOf('[', pkgsIdx)
                val pClose = if (pOpen < 0) -1 else text.indexOf(']', pOpen)
                if (pOpen >= 0) {
                    val pBody = text.substring(
                        pOpen + 1, if (pClose < 0) text.length else pClose
                    )
                    var k = 0
                    while (k < pBody.length) {
                        val objStart = pBody.indexOf('{', k)
                        if (objStart < 0) break
                        val objEnd = pBody.indexOf('}', objStart)
                        if (objEnd < 0) break
                        val entry = pBody.substring(objStart + 1, objEnd)
                        k = objEnd + 1
                        val pkg = entry.stringField("pkg") ?: continue
                        val ws = entry.intField("ws") ?: continue
                        if (!isValidPackageKey(pkg) || !isValidWorkspace(ws)) continue
                        out.packageMembership[pkg] = ws
                    }
                }
            }
            return out
        }

        /** Package keys are plain dotted identifiers; anything else is garbage. */
        fun isValidPackageKey(pkg: String): Boolean =
            pkg.isNotEmpty() && pkg.all { it.isLetterOrDigit() || it == '.' || it == '_' }

        /** One flat `"name": "value"` field; null when absent or malformed. */
        private fun String.stringField(name: String): String? {
            val idx = indexOf("\"$name\"")
            if (idx < 0) return null
            val colon = indexOf(':', idx + name.length + 2)
            if (colon < 0) return null
            val open = indexOf('"', colon)
            if (open < 0) return null
            val close = indexOf('"', open + 1)
            if (close < 0) return null
            return substring(open + 1, close)
        }

        /** One flat `"name": <int>` field; null when absent or malformed. */
        private fun String.intField(name: String): Int? {
            val idx = indexOf("\"$name\"")
            if (idx < 0) return null
            val colon = indexOf(':', idx + name.length + 2)
            if (colon < 0) return null
            var j = colon + 1
            while (j < length && this[j].isWhitespace()) j++
            var end = j
            if (end < length && this[end] == '-') end++
            while (end < length && this[end].isDigit()) end++
            if (end == j || (end == j + 1 && this[j] == '-')) return null
            return substring(j, end).toIntOrNull()
        }
    }

    /**
     * Assign [taskId] to [workspace]. Assigning a task that already
     * belongs somewhere **moves** it — assign is the move operation, there
     * is no separate move call. Returns false (and changes nothing) for a
     * negative task id or an out-of-range workspace.
     */
    fun assignTask(taskId: Int, workspace: Int): Boolean {
        if (taskId < 0 || !isValidWorkspace(workspace)) return false
        membership[taskId] = workspace
        return true
    }

    /** Forget [taskId]'s workspace. False when the task was not tracked. */
    fun removeTask(taskId: Int): Boolean =
        membership.remove(taskId) != null

    /** The workspace [taskId] belongs to, or null when untracked. */
    fun workspaceOf(taskId: Int): Int? =
        if (taskId < 0) null else membership[taskId]

    /** Assign a package (stable key) to [workspace]; false on garbage. */
    fun assignPackage(packageName: String, workspace: Int): Boolean {
        if (!isValidPackageKey(packageName) || !isValidWorkspace(workspace)) return false
        packageMembership[packageName] = workspace
        return true
    }

    /** The workspace a package belongs to, or null when untracked. */
    fun workspaceOfPackage(packageName: String): Int? =
        packageMembership[packageName]

    /** Package keys in [workspace], in assignment order. */
    fun packagesIn(workspace: Int): List<String> {
        if (!isValidWorkspace(workspace)) return emptyList()
        return packageMembership.entries.filter { it.value == workspace }.map { it.key }
    }

    /** True when [taskId] is tracked in any workspace. */
    fun containsTask(taskId: Int): Boolean =
        taskId >= 0 && membership.containsKey(taskId)

    /**
     * Task ids in [workspace], in assignment order. Empty (never an
     * exception) for an out-of-range workspace.
     */
    fun tasksIn(workspace: Int): List<Int> {
        if (!isValidWorkspace(workspace)) return emptyList()
        return membership.entries
            .filter { it.value == workspace }
            .map { it.key }
    }

    /** The tasks of the [activeWorkspace] — the ones currently visible. */
    fun visibleTasks(): List<Int> = tasksIn(activeWorkspace)

    /** Number of tasks tracked across all workspaces. */
    fun taskCount(): Int = membership.size

    /**
     * Switch the active workspace. Returns false (and leaves the active
     * workspace unchanged) for an out-of-range index; switching to the
     * already-active workspace is a no-op that returns true.
     */
    fun switchTo(workspace: Int): Boolean {
        if (!isValidWorkspace(workspace)) return false
        activeWorkspace = workspace
        return true
    }

    /** Forget every assignment and return to workspace 0. */
    fun clear() {
        membership.clear()
        packageMembership.clear()
        activeWorkspace = DEFAULT_WORKSPACE
    }

    /**
     * Deterministic compact JSON, tasks sorted by id:
     * `{"active":2,"tasks":[{"task":7,"ws":2},{"task":9,"ws":0}]}`.
     * Hand-rolled instead of org.json so the round-trip is unit-testable
     * on the JVM (android.jar stubs org.json out there); the format is
     * written and read only by this class.
     */
    fun toJson(): String {
        val tasks = membership.entries
            .sortedBy { it.key }
            .joinToString(separator = ",") { (task, ws) ->
                """{"task":$task,"ws":$ws}"""
            }
        val pkgs = packageMembership.entries
            .sortedBy { it.key }
            .joinToString(separator = ",") { (pkg, ws) ->
                """{"pkg":"$pkg","ws":$ws}"""
            }
        return """{"active":$activeWorkspace,"tasks":[$tasks],"pkgs":[$pkgs]}"""
    }
}
