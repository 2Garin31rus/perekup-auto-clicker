package com.perekup.clicker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class ClickerAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val shiftScanner = ShiftScanner()

    private val loopRunnable = object : Runnable {
        override fun run() {
            if (isRunning && !calibrationArmed) {
                tick()
            }
            handler.postDelayed(this, 1600L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        loadSavedTarget(applicationContext)
        handler.post(loopRunnable)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (calibrationArmed && event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            val source = event.source
            val rect = Rect()
            source?.getBoundsInScreen(rect)
            if (rect.width() > 0 && rect.height() > 0) {
                setTarget(applicationContext, rect.exactCenterX(), rect.exactCenterY())
                calibrationArmed = false
                Toast.makeText(
                    applicationContext,
                    "Точка сохранена: ${targetX.toInt()}, ${targetY.toInt()}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacks(loopRunnable)
        instance = null
        super.onDestroy()
    }

    private fun tick() {
        val root = rootInActiveWindow
        if (root != null && shiftScanner.isWorking(root)) {
            return
        }

        val bestShift = if (root != null) shiftScanner.findBestAvailableShiftButton(root) else null
        if (bestShift != null) {
            tap(bestShift.x, bestShift.y)
            return
        }

        val x = targetX
        val y = targetY
        if (x > 0f && y > 0f) {
            tap(x, y)
        }
    }

    fun tap(x: Float, y: Float, durationMs: Long = 60L) {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs))
            .build()
        dispatchGesture(gesture, null, null)
        tapCount++
    }

    companion object {
        private const val PREFS_NAME = "perekup_prefs"
        private const val KEY_X = "target_x"
        private const val KEY_Y = "target_y"

        private var instance: ClickerAccessibilityService? = null
        private var isRunning: Boolean = false
        private var calibrationArmed: Boolean = false
        private var targetX: Float = -1f
        private var targetY: Float = -1f
        private var tapCount: Int = 0

        fun setRunning(running: Boolean) {
            isRunning = running
        }

        fun armCalibration(context: Context) {
            calibrationArmed = true
            Toast.makeText(
                context,
                "Нажмите на зелёную кнопку «Выйти на смену» в игре",
                Toast.LENGTH_LONG
            ).show()
        }

        fun isCalibrationArmed(): Boolean = calibrationArmed

        fun testTap() {
            val svc = instance ?: return
            if (targetX > 0f && targetY > 0f) {
                svc.tap(targetX, targetY)
            } else {
                val dm = svc.resources.displayMetrics
                val fallbackX = dm.widthPixels * 0.5f
                val fallbackY = dm.heightPixels * 0.72f
                svc.tap(fallbackX, fallbackY)
            }
        }

        fun getTargetSummary(): String {
            return if (targetX > 0f && targetY > 0f) {
                "${targetX.toInt()},${targetY.toInt()}"
            } else {
                "нет"
            }
        }

        fun getTapCount(): Int = tapCount

        private fun setTarget(context: Context, x: Float, y: Float) {
            targetX = x
            targetY = y
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putFloat(KEY_X, x)
                .putFloat(KEY_Y, y)
                .apply()
        }

        private fun loadSavedTarget(context: Context) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            targetX = prefs.getFloat(KEY_X, -1f)
            targetY = prefs.getFloat(KEY_Y, -1f)
        }
    }
}
