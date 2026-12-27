package cu.axel.smartdock.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the auto-hide timing decision (paquete 1 de 4).
 * Pure JUnit: android-free, times are plain millisecond values.
 */
class AutoHideDockTest {
    private fun shouldHide(
        enabled: Boolean = true,
        dockVisible: Boolean = true,
        blocked: Boolean = false,
        lastInteractionMs: Long = 1_000L,
        nowMs: Long = 1_000L + AutoHideDock.DEFAULT_DELAY_MS,
    ) = AutoHideDock.shouldHide(enabled, dockVisible, blocked, lastInteractionMs, nowMs)

    // --- shouldHide ---

    @Test fun hidesAfterFullIdleDelay() {
        assertTrue(shouldHide())
        assertTrue(shouldHide(nowMs = 1_000L + AutoHideDock.DEFAULT_DELAY_MS + 5_000L))
    }

    @Test fun doesNotHideBeforeDelayElapses() {
        assertFalse(shouldHide(nowMs = 1_000L))
        assertFalse(shouldHide(nowMs = 1_000L + AutoHideDock.DEFAULT_DELAY_MS - 1L))
    }

    @Test fun settingOffNeverHides() {
        // Default off: current pin/unpin behaviour must be untouched.
        assertFalse(shouldHide(enabled = false, nowMs = Long.MAX_VALUE / 2))
    }

    @Test fun alreadyHiddenDockIsNotHiddenAgain() {
        assertFalse(shouldHide(dockVisible = false))
    }

    @Test fun blockedByMenuOrDialogNeverHides() {
        assertFalse(shouldHide(blocked = true, nowMs = Long.MAX_VALUE / 2))
    }

    @Test fun interactionResetsTheIdleWindow() {
        // Interaction at t=10s: at t=10s+delay-1 still visible, at +delay hides.
        val last = 10_000L
        assertFalse(shouldHide(lastInteractionMs = last, nowMs = last + AutoHideDock.DEFAULT_DELAY_MS - 1L))
        assertTrue(shouldHide(lastInteractionMs = last, nowMs = last + AutoHideDock.DEFAULT_DELAY_MS))
    }

    // --- nextCheckDelayMs ---

    @Test fun noCheckScheduledWhenOffOrHidden() {
        assertNull(AutoHideDock.nextCheckDelayMs(false, true, false, 0L, 0L))
        assertNull(AutoHideDock.nextCheckDelayMs(true, false, false, 0L, 0L))
    }

    @Test fun nextCheckIsTheRemainingIdleTime() {
        assertEquals(
            AutoHideDock.DEFAULT_DELAY_MS,
            AutoHideDock.nextCheckDelayMs(true, true, false, 1_000L, 1_000L),
        )
        assertEquals(
            1_000L,
            AutoHideDock.nextCheckDelayMs(
                true,
                true,
                false,
                1_000L,
                1_000L + AutoHideDock.DEFAULT_DELAY_MS - 1_000L,
            ),
        )
        assertEquals(
            0L,
            AutoHideDock.nextCheckDelayMs(
                true,
                true,
                false,
                1_000L,
                1_000L + AutoHideDock.DEFAULT_DELAY_MS,
            ),
        )
    }

    @Test fun blockedRetriesAfterAFullDelay() {
        // Closing the menu/dialog must get a fresh idle window.
        assertEquals(
            AutoHideDock.DEFAULT_DELAY_MS,
            AutoHideDock.nextCheckDelayMs(true, true, true, 0L, Long.MAX_VALUE / 2),
        )
    }
}
