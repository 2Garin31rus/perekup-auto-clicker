package com.perekup.clicker

import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

class OverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var panelView: LinearLayout? = null
    private var captureView: View? = null
    private var statusText: TextView? = null
    private var toggleBtn: Button? = null
    private var isRunning = false
    private var isCapturing = false

    private val uiHandler = Handler(Looper.getMainLooper())
    private val statusUpdater = object : Runnable {
        override fun run() {
            refreshStatus()
            uiHandler.postDelayed(this, 500L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("ClickableViewAccessibility")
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
            x = 24
            y = 260
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 12, 16, 12)
            setBackgroundColor(Color.parseColor("#E6181A1F"))
        }

        val dragHandle = TextView(this).apply {
            text = "☰ Perekup"
            setTextColor(Color.WHITE)
            textSize = 12f
            setPadding(4, 0, 4, 4)
        }

        statusText = TextView(this).apply {
            text = "SVC:OFF | Цель: нет | Тапов: 0"
            setTextColor(Color.parseColor("#A5F3FC"))
            textSize = 11f
            setPadding(4, 0, 4, 8)
        }

        toggleBtn = Button(this).apply {
            text = "Старт"
            setOnClickListener {
                isRunning = !isRunning
                text = if (isRunning) "Пауза" else "Старт"
                ClickerAccessibilityService.setRunning(isRunning)
                refreshStatus()
            }
        }

        val calibrateBtn = Button(this).apply {
            text = "Задать точку"
            setOnClickListener {
                isRunning = false
                toggleBtn?.text = "Старт"
                ClickerAccessibilityService.setRunning(false)
                openCaptureOverlay()
                refreshStatus()
            }
        }

        val testTapBtn = Button(this).apply {
            text = "Тест тап"
            setOnClickListener {
                ClickerAccessibilityService.testTap()
                refreshStatus()
            }
        }

        var startRawX = 0f
        var startRawY = 0f
        var startX = 0
        var startY = 0
        var moved = false

        val dragListener = View.OnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startRawX = event.rawX
                    startRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - startRawX).toInt()
                    val dy = (event.rawY - startRawY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = (startX + dx).coerceAtLeast(0)
                    params.y = (startY + dy).coerceAtLeast(0)
                    windowManager?.updateViewLayout(root, params)
                    true
                }
                MotionEvent.ACTION_UP -> moved
                else -> false
            }
        }

        dragHandle.setOnTouchListener(dragListener)
        statusText?.setOnTouchListener(dragListener)

        root.addView(dragHandle)
        root.addView(statusText)
        root.addView(toggleBtn)
        root.addView(calibrateBtn)
        root.addView(testTapBtn)

        panelView = root
        windowManager?.addView(panelView, params)
        uiHandler.post(statusUpdater)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun openCaptureOverlay() {
        if (isCapturing) return
        isCapturing = true

        val captureParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )

        val container = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#55000000"))
        }

        val hint = TextView(this).apply {
            text = "ТАПНИТЕ ПО КНОПКЕ «ВЫЙТИ НА СМЕНУ»"
            setTextColor(Color.WHITE)
            textSize = 15f
            setBackgroundColor(Color.parseColor("#DD0F766E"))
            setPadding(24, 18, 24, 18)
            gravity = Gravity.CENTER
        }
        container.addView(
            hint,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        )

        container.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP) {
                ClickerAccessibilityService.setTargetFromOverlay(
                    this@OverlayService,
                    event.rawX,
                    event.rawY
                )
                closeCaptureOverlay()
                refreshStatus()
                true
            } else {
                true
            }
        }

        captureView = container
        windowManager?.addView(captureView, captureParams)
    }

    private fun closeCaptureOverlay() {
        captureView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        captureView = null
        isCapturing = false
    }

    private fun refreshStatus() {
        val svc = if (ClickerAccessibilityService.isServiceConnected()) "SVC:OK" else "SVC:OFF"
        val target = ClickerAccessibilityService.getTargetSummary()
        val taps = ClickerAccessibilityService.getTapCount()
        val last = ClickerAccessibilityService.getLastGestureStatus()
        val mode = if (isCapturing) "КАЛИБРОВКА" else if (isRunning) "РАБОТА" else "ПАУЗА"
        statusText?.text = "$mode | $svc | $last | Цель:$target | Тапов:$taps"
    }

    override fun onDestroy() {
        uiHandler.removeCallbacks(statusUpdater)
        closeCaptureOverlay()
        panelView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        super.onDestroy()
    }
}
