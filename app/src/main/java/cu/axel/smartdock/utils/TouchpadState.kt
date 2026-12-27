package cu.axel.smartdock.utils

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/**
 * On-screen trackpad state (F10, package 4 of 4): pointer position,
 * acceleration curve, edge clamping and the gesture state machine.
 * Pure JVM, same discipline as [AltTabSwitcher] — DockService feeds
 * touch samples and injects the actions this returns; nothing here
 * touches Android, so the whole gesture vocabulary is unit-testable.
 *
 * Gestures (v1):
 * - one-finger drag: move the pointer (accelerated, clamped);
 * - one-finger tap: left click;
 * - two-finger tap: right click;
 * - two-finger drag: scroll.
 */
class TouchpadState(
    private val maxX: Float,
    private val maxY: Float,
    startX: Float = maxX / 2f,
    startY: Float = maxY / 2f,
) {
    var pointerX: Float = startX.coerceIn(0f, maxX)
        private set
    var pointerY: Float = startY.coerceIn(0f, maxY)
        private set

    enum class Button { LEFT, RIGHT }

    sealed interface Action {
        data class Move(
            val x: Float,
            val y: Float,
        ) : Action

        data class Click(
            val button: Button,
            val x: Float,
            val y: Float,
        ) : Action

        data class Scroll(
            val dx: Float,
            val dy: Float,
            val x: Float,
            val y: Float,
        ) : Action
    }

    private var downTimeMs: Long = 0L
    private var downX: Float = 0f
    private var downY: Float = 0f
    private var lastX: Float = 0f
    private var lastY: Float = 0f
    private var maxPointers: Int = 0
    private var dragging: Boolean = false
    private var active: Boolean = false

    fun onDown(
        x: Float,
        y: Float,
        pointers: Int,
        timeMs: Long,
    ): List<Action> {
        active = true
        dragging = false
        maxPointers = pointers
        downTimeMs = timeMs
        downX = x
        downY = y
        lastX = x
        lastY = y
        return emptyList()
    }

    fun onPointerDown(pointers: Int) {
        if (active) maxPointers = maxOf(maxPointers, pointers)
    }

    fun onMove(
        x: Float,
        y: Float,
        pointers: Int,
        timeMs: Long,
    ): List<Action> {
        if (!active) return emptyList()
        maxPointers = maxOf(maxPointers, pointers)
        val dx = x - lastX
        val dy = y - lastY
        lastX = x
        lastY = y
        if (hypot(x - downX, y - downY) > TAP_SLOP_PX) dragging = true
        if (!dragging) return emptyList()
        return if (maxPointers >= 2) {
            // Two-finger drag scrolls; content follows the fingers, so
            // the wheel delta is the finger delta negated by convention
            // of the injected axis (positive = scroll down/right).
            listOf(Action.Scroll(-dx, -dy, pointerX, pointerY))
        } else {
            val gain = accelerationGain(hypot(dx, dy))
            pointerX = (pointerX + dx * gain).coerceIn(0f, maxX)
            pointerY = (pointerY + dy * gain).coerceIn(0f, maxY)
            listOf(Action.Move(pointerX, pointerY))
        }
    }

    fun onUp(
        x: Float,
        y: Float,
        timeMs: Long,
    ): List<Action> {
        if (!active) return emptyList()
        active = false
        val isTap =
            !dragging && timeMs - downTimeMs <= TAP_TIMEOUT_MS &&
                hypot(x - downX, y - downY) <= TAP_SLOP_PX
        if (!isTap) return emptyList()
        val button = if (maxPointers >= 2) Button.RIGHT else Button.LEFT
        return listOf(Action.Click(button, pointerX, pointerY))
    }

    fun onCancel() {
        active = false
        dragging = false
    }

    companion object {
        const val TAP_TIMEOUT_MS = 250L
        const val TAP_SLOP_PX = 24f

        /**
         * Slow finger = precise (gain ~1), fast finger = jumps further
         * (gain up to 3). Linear in per-sample distance, capped.
         */
        fun accelerationGain(distancePx: Float): Float = 1f + min(abs(distancePx) / 40f, 2f)
    }
}
