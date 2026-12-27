package cu.axel.smartdock.wrappers

import android.hardware.input.IInputManager
import android.os.IBinder
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import cu.axel.smartdock.utils.CrashLog
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

/**
 * F10 trackpad injection through the existing Shizuku bridge, same
 * pattern and degradation contract as [ActivityManagerWrapper]: a dead
 * binder, a missing framework method or a refused injection all degrade
 * to false, never throw to the caller. The caller probes once when the
 * trackpad opens and marks the bridge incapable instead of retrying in
 * a loop. No accessibility dispatchGesture anywhere: that does not move
 * a system pointer and presenting it as a trackpad would be a lie.
 *
 * v1 targets the main display (displayId 0 in the events); external
 * display injection is a declared limit in the setting summary.
 */
class InputManagerWrapper {
    private var binder: ShizukuBinderWrapper? = null
    private var inputManager: IInputManager? = null

    private val deathRecipient =
        IBinder.DeathRecipient {
            synchronized(this) {
                inputManager = null
                binder = null
            }
        }

    init {
        init()
    }

    fun init() {
        synchronized(this) {
            if (inputManager != null) {
                return
            }
            val shizukuBinder =
                ShizukuBinderWrapper(SystemServiceHelper.getSystemService("input"))
            try {
                shizukuBinder.linkToDeath(deathRecipient, 0)
            } catch (_: Throwable) {
            }
            binder = shizukuBinder
            try {
                inputManager = IInputManager.Stub.asInterface(shizukuBinder)
            } catch (t: Throwable) {
                CrashLog.log(TAG, "IInputManager unavailable", t)
                inputManager = null
            }
        }
    }

    fun isAlive() = binder?.isBinderAlive == true && inputManager != null

    private fun inject(event: MotionEvent): Boolean {
        val im = inputManager ?: return false
        return try {
            // INJECT_INPUT_EVENT_MODE_ASYNC = 0 (the constant itself is
            // not public API on every framework; the value is frozen).
            im.injectInputEvent(event, 0)
        } catch (t: Throwable) {
            Log.e(TAG, "injectInputEvent failed: $t")
            false
        } finally {
            event.recycle()
        }
    }

    private fun mouseEvent(
        action: Int,
        x: Float,
        y: Float,
        buttonState: Int = 0,
        scrollX: Float = 0f,
        scrollY: Float = 0f,
    ): MotionEvent {
        val now = android.os.SystemClock.uptimeMillis()
        val props =
            arrayOf(
                MotionEvent.PointerProperties().apply {
                    id = 0
                    toolType = MotionEvent.TOOL_TYPE_MOUSE
                },
            )
        val coords =
            arrayOf(
                MotionEvent.PointerCoords().apply {
                    this.x = x
                    this.y = y
                    pressure = if (buttonState != 0) 1f else 0f
                    size = 1f
                    setAxisValue(MotionEvent.AXIS_HSCROLL, scrollX)
                    setAxisValue(MotionEvent.AXIS_VSCROLL, scrollY)
                },
            )
        return MotionEvent.obtain(
            now,
            now,
            action,
            1,
            props,
            coords,
            0,
            buttonState,
            1f,
            1f,
            0,
            0,
            InputDevice.SOURCE_MOUSE,
            0,
        )
    }

    /** Hover move: also the capability probe when the trackpad opens. */
    fun movePointer(
        x: Float,
        y: Float,
    ): Boolean = inject(mouseEvent(MotionEvent.ACTION_HOVER_MOVE, x, y))

    fun click(
        x: Float,
        y: Float,
        rightButton: Boolean,
    ): Boolean {
        val button =
            if (rightButton) {
                MotionEvent.BUTTON_SECONDARY
            } else {
                MotionEvent.BUTTON_PRIMARY
            }
        val press =
            inject(
                mouseEvent(MotionEvent.ACTION_BUTTON_PRESS, x, y, buttonState = button),
            )
        val release =
            inject(
                mouseEvent(MotionEvent.ACTION_BUTTON_RELEASE, x, y, buttonState = 0),
            )
        return press && release
    }

    fun scroll(
        x: Float,
        y: Float,
        dx: Float,
        dy: Float,
    ): Boolean =
        inject(
            mouseEvent(
                MotionEvent.ACTION_SCROLL,
                x,
                y,
                scrollX = dx / SCROLL_UNIT_PX,
                scrollY = dy / SCROLL_UNIT_PX,
            ),
        )

    companion object {
        private const val TAG = "SmartDock"
        private const val SCROLL_UNIT_PX = 40f
    }
}
