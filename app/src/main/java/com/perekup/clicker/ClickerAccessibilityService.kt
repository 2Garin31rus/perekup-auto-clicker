package com.perekup.clicker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

class ClickerAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val captchaSolver = CaptchaSolver()
    private val shiftScanner = ShiftScanner()

    private var lastTapAtMs: Long = 0L

    private val loopRunnable = object : Runnable {
        override fun run() {
            if (isRunning) {
                tick()
            }
            handler.postDelayed(this, 1500L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        handler.post(loopRunnable)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacks(loopRunnable)
        instance = null
        super.onDestroy()
    }

    private fun tick() {
        val now = System.currentTimeMillis()
        if (now - lastTapAtMs < 1200L) return

        // 1. Высший приоритет: окно капчи
        val captchaCode = captchaSolver.detectAndReadCodeStub()
        if (captchaCode != null) {
            val taps = captchaSolver.mapKeypadTapsStub(captchaCode)
            taps.forEach { (x, y) -> tap(x, y) }
            lastTapAtMs = System.currentTimeMillis()
            return
        }

        val root = rootInActiveWindow ?: return

        // 2. Если смена уже активна — ждём
        if (shiftScanner.isWorking(root)) return

        // 3. Иначе выбираем самую выгодную доступную смену
        val bestShift = shiftScanner.findBestAvailableShiftButton(root)
        if (bestShift != null) {
            tap(bestShift.x, bestShift.y)
            lastTapAtMs = System.currentTimeMillis()
        }
    }

    fun tap(x: Float, y: Float, durationMs: Long = 60L) {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, durationMs))
            .build()
        dispatchGesture(gesture, null, null)
    }

    companion object {
        private var instance: ClickerAccessibilityService? = null
        private var isRunning: Boolean = false

        fun setRunning(running: Boolean) {
            isRunning = running
        }
    }
}
