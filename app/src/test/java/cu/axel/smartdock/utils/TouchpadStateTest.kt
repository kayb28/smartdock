package cu.axel.smartdock.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchpadStateTest {

    private fun state() = TouchpadState(maxX = 1000f, maxY = 2000f, startX = 500f, startY = 1000f)

    @Test fun oneFingerDragMovesPointer() {
        val s = state()
        s.onDown(100f, 100f, 1, 0L)
        val actions = s.onMove(140f, 100f, 1, 16L)
        assertEquals(1, actions.size)
        val move = actions[0] as TouchpadState.Action.Move
        assertTrue(move.x > 500f)
        assertEquals(1000f, move.y, 0.01f)
    }

    @Test fun pointerClampsToEdges() {
        val s = state()
        s.onDown(0f, 0f, 1, 0L)
        repeat(20) { s.onMove(500f * (it + 1), 500f * (it + 1), 1, 16L * it) }
        assertEquals(1000f, s.pointerX, 0.01f)
        assertEquals(2000f, s.pointerY, 0.01f)
        s.onDown(10000f, 10000f, 1, 1000L)
        repeat(20) { s.onMove(10000f - 500f * (it + 1), 10000f - 500f * (it + 1), 1, 1016L + 16L * it) }
        assertEquals(0f, s.pointerX, 0.01f)
        assertEquals(0f, s.pointerY, 0.01f)
    }

    @Test fun accelerationCurveSlowPreciseFastJumps() {
        assertEquals(1f, TouchpadState.accelerationGain(0f), 0.01f)
        assertTrue(TouchpadState.accelerationGain(40f) > TouchpadState.accelerationGain(4f))
        assertEquals(3f, TouchpadState.accelerationGain(10000f), 0.01f)
    }

    @Test fun oneFingerTapIsLeftClick() {
        val s = state()
        s.onDown(100f, 100f, 1, 0L)
        val actions = s.onUp(102f, 101f, 120L)
        assertEquals(
            listOf(TouchpadState.Action.Click(TouchpadState.Button.LEFT, 500f, 1000f)),
            actions,
        )
    }

    @Test fun twoFingerTapIsRightClick() {
        val s = state()
        s.onDown(100f, 100f, 1, 0L)
        s.onPointerDown(2)
        val actions = s.onUp(100f, 100f, 150L)
        assertEquals(TouchpadState.Button.RIGHT, (actions[0] as TouchpadState.Action.Click).button)
    }

    @Test fun twoFingerDragScrollsWithoutMovingPointer() {
        val s = state()
        s.onDown(100f, 100f, 2, 0L)
        val actions = s.onMove(100f, 160f, 2, 16L)
        val scroll = actions[0] as TouchpadState.Action.Scroll
        assertEquals(-60f, scroll.dy, 0.01f)
        assertEquals(500f, s.pointerX, 0.01f)
        assertEquals(1000f, s.pointerY, 0.01f)
    }

    @Test fun longPressIsNotATap() {
        val s = state()
        s.onDown(100f, 100f, 1, 0L)
        assertTrue(s.onUp(100f, 100f, 900L).isEmpty())
    }

    @Test fun dragThenReleaseIsNotAClick() {
        val s = state()
        s.onDown(100f, 100f, 1, 0L)
        s.onMove(200f, 100f, 1, 16L)
        assertTrue(s.onUp(200f, 100f, 120L).isEmpty())
    }
}
