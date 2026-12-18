package com.perekup.clicker

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button

class OverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var floatingButton: Button? = null
    private var isRunning = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 320
        }

        floatingButton = Button(this).apply {
            text = "Старт"
            setOnClickListener {
                isRunning = !isRunning
                text = if (isRunning) "Работа..." else "Старт"
                ClickerAccessibilityService.setRunning(isRunning)
            }
        }

        windowManager?.addView(floatingButton, params)
    }

    override fun onDestroy() {
        floatingButton?.let { windowManager?.removeView(it) }
        super.onDestroy()
    }
}
