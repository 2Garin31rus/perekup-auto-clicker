package com.perekup.clicker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

class ClickerAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val shiftScanner = ShiftScanner()

    private val loopRunnable = object : Runnable {
        override fun run() {
            if (isRunning) {
                tick()
            }
            handler.postDelayed(this, 1600L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        loadSavedTarget(applicationContext)
        lastGestureStatus = "SVC:OK"
        handler.removeCallbacks(loopRunnable)
        handler.post(loopRunnable)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacks(loopRunnable)
        instance = null
        lastGestureStatus = "SVC:OFF"
        super.onDestroy()
    }

    private fun tick() {
        val root = rootInActiveWindow
        if (root != null && shiftScanner.isWorking(root)) {
            lastGestureStatus = "WAIT_SHIFT"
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
        } else {
            lastGestureStatus = "NO_TARGET"
        }
    }

    fun tap(x: Float, y: Float, durationMs: Long = 70L) {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs))
            .build()

        val sent = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                tapCount++
                lastGestureStatus = "TAP:OK"
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                lastGestureStatus = "TAP:CANCEL"
            }
        }, null)

        if (!sent) {
            lastGestureStatus = "TAP:REJECT"
        }
    }

    companion object {
        private const val PREFS_NAME = "perekup_prefs"
        private const val KEY_X = "target_x"
        private const val KEY_Y = "target_y"

        private var instance: ClickerAccessibilityService? = null
        private var isRunning: Boolean = false
        private var targetX: Float = -1f
        private var targetY: Float = -1f
        private var tapCount: Int = 0
        private var lastGestureStatus: String = "SVC:OFF"

        fun isServiceConnected(): Boolean = instance != null

        fun setRunning(running: Boolean) {
            isRunning = running
            if (running && instance != null) {
                loadSavedTarget(instance!!.applicationContext)
            }
        }

        fun setTargetFromOverlay(context: Context, x: Float, y: Float) {
            targetX = x
            targetY = y
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putFloat(KEY_X, x)
                .putFloat(KEY_Y, y)
                .apply()
            lastGestureStatus = "SAVED"
        }

        fun testTap() {
            val svc = instance
            if (svc == null) {
                lastGestureStatus = "SVC:OFF"
                return
            }
            loadSavedTarget(svc.applicationContext)
            if (targetX > 0f && targetY > 0f) {
                svc.tap(targetX, targetY)
            } else {
                val dm = svc.resources.displayMetrics
                svc.tap(dm.widthPixels * 0.5f, dm.heightPixels * 0.72f)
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
        fun getLastGestureStatus(): String = lastGestureStatus

        private fun loadSavedTarget(context: Context) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            targetX = prefs.getFloat(KEY_X, -1f)
            targetY = prefs.getFloat(KEY_Y, -1f)
        }
    }
}
