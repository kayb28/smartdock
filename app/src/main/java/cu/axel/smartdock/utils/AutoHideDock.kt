package cu.axel.smartdock.utils

/**
 * Auto-hide dock (paquete 1 de 4): with the setting on, the dock hides
 * itself after a stretch without interaction with it and comes back
 * through the existing edge paths (hover enter, swipe up, handle).
 *
 * This is only the timing/state decision, kept pure JVM so it can be
 * unit-tested without android.jar (the Calculator/KeyboardModifiers/
 * UpdateChecker pattern). DockService owns the Handler, reads the
 * preference and the blocked flags (app menu / power menu / quick
 * settings / a dock dialog open) and calls the existing hideDock/showDock
 * paths; this object just answers "hide now?" and "when do I check again?".
 *
 * The setting defaults to off: with it off, [shouldHide] is always false
 * and the current pin/unpin behaviour is untouched.
 */
object AutoHideDock {
    /** Idle time before the dock hides itself, once the setting is on. */
    const val DEFAULT_DELAY_MS = 3_000L

    /**
     * True only when every condition holds: setting enabled, dock
     * currently visible, nothing blocking (app menu, a dock dialog or an
     * active interaction), and at least [delayMs] elapsed since the last
     * interaction with the dock.
     */
    fun shouldHide(
        enabled: Boolean,
        dockVisible: Boolean,
        blocked: Boolean,
        lastInteractionMs: Long,
        nowMs: Long,
        delayMs: Long = DEFAULT_DELAY_MS,
    ): Boolean {
        if (!enabled || !dockVisible || blocked) return false
        if (delayMs <= 0L) return false
        return nowMs - lastInteractionMs >= delayMs
    }

    /**
     * How long until the next check is worth running, or null when no
     * check should be scheduled at all (setting off or dock already
     * hidden). While blocked, the check retries after a full delay so
     * closing the menu/dialog gets a fresh idle window instead of an
     * instant hide.
     */
    fun nextCheckDelayMs(
        enabled: Boolean,
        dockVisible: Boolean,
        blocked: Boolean,
        lastInteractionMs: Long,
        nowMs: Long,
        delayMs: Long = DEFAULT_DELAY_MS,
    ): Long? {
        if (!enabled || !dockVisible || delayMs <= 0L) return null
        if (blocked) return delayMs
        val remaining = delayMs - (nowMs - lastInteractionMs)
        return if (remaining <= 0L) 0L else remaining
    }

    /**
     * Counts dock dialogs/context menus that are REALLY attached, so
     * auto-hide never fires under an open dialog — and never dies
     * silently either: a view that is created but never attached (or
     * whose addView fails) must not leak the count positive forever
     * (Situs review on PR #4). Attach/detach are idempotent per token,
     * so a double callback cannot drive the count negative or double it.
     */
    class OverlayTracker {
        private val attached = mutableSetOf<Any>()

        fun onAttached(token: Any) {
            attached.add(token)
        }

        fun onDetached(token: Any) {
            attached.remove(token)
        }

        val count: Int
            get() = attached.size

        val blocked: Boolean
            get() = attached.isNotEmpty()
    }
}
