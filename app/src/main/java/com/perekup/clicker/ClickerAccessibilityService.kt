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
        // 1. Высший приоритет: проверка окна «Проверка: вы не бот?»
        // 2. Если активна смена («Вы на смене») — ждём
        // 3. Иначе выбираем самую оплачиваемую доступную должность и нажимаем
        val captchaCode = captchaSolver.detectAndReadCodeStub()
        if (captchaCode != null) {
            val taps = captchaSolver.mapKeypadTapsStub(captchaCode)
            taps.forEach { (x, y) -> tap(x, y) }
            return
        }

        if (shiftScanner.isWorkingStub()) return

        val bestButton = shiftScanner.findBestAvailableShiftButtonStub()
        if (bestButton != null) {
            tap(bestButton.first, bestButton.second)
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
