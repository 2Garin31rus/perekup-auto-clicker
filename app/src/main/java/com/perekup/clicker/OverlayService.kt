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
    private var panelView: View? = null
    private var captureView: View? = null
    private var statusText: TextView? = null
    private var toggleBtn: Button? = null
    private var isRunning = false
    private var isMinimized = false
    private var isCapturing = false

    private val panelParams = WindowManager.LayoutParams(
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

    private val uiHandler = Handler(Looper.getMainLooper())
    private val statusUpdater = object : Runnable {
        override fun run() {
            refreshStatus()
            uiHandler.postDelayed(this, 500L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            ClickerAccessibilityService.setRunning(false)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onCreate() {
        super.onCreate()
        isActive = true
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        renderPanel()
        uiHandler.post(statusUpdater)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun renderPanel() {
        removePanelView()

        val dragListener = createDragListener()

        val view: View = if (isMinimized) {
            TextView(this).apply {
                text = "Perekup"
                setTextColor(Color.WHITE)
                textSize = 12f
                setPadding(22, 14, 22, 14)
                setBackgroundColor(Color.parseColor("#E60F766E"))
                setOnTouchListener(dragListener)
                setOnClickListener {
                    isMinimized = false
                    renderPanel()
                    refreshStatus()
                }
            }
        } else {
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(16, 12, 16, 12)
                setBackgroundColor(Color.parseColor("#E6181A1F"))

                val header = LinearLayout(this@OverlayService).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(4, 0, 4, 4)
                }

                val dragHandle = TextView(this@OverlayService).apply {
                    text = "☰ Perekup"
                    setTextColor(Color.WHITE)
                    textSize = 12f
                    setOnTouchListener(dragListener)
                }

                val minimizeBtn = Button(this@OverlayService).apply {
                    text = "—"
                    textSize = 12f
                    setPadding(18, 2, 18, 2)
                    setOnClickListener {
                        isMinimized = true
                        renderPanel()
                    }
                }

                val hideBtn = Button(this@OverlayService).apply {
                    text = "✕"
                    textSize = 12f
                    setPadding(18, 2, 18, 2)
                    setOnClickListener {
                        ClickerAccessibilityService.setRunning(false)
                        stopSelf()
                    }
                }

                header.addView(dragHandle)
                header.addView(minimizeBtn)
                header.addView(hideBtn)

                statusText = TextView(this@OverlayService).apply {
                    text = "SVC:OFF | Цель: нет | Тапов: 0"
                    setTextColor(Color.parseColor("#A5F3FC"))
                    textSize = 11f
                    setPadding(4, 0, 4, 8)
                    setOnTouchListener(dragListener)
                }

                toggleBtn = Button(this@OverlayService).apply {
                    text = if (isRunning) "Пауза" else "Старт"
                    setOnClickListener {
                        isRunning = !isRunning
                        text = if (isRunning) "Пауза" else "Старт"
                        ClickerAccessibilityService.setRunning(isRunning)
                        refreshStatus()
                    }
                }

                val calibrateBtn = Button(this@OverlayService).apply {
                    text = "Задать точку"
                    setOnClickListener {
                        isRunning = false
                        toggleBtn?.text = "Старт"
                        ClickerAccessibilityService.setRunning(false)
                        openCaptureOverlay()
                        refreshStatus()
                    }
                }

                val testTapBtn = Button(this@OverlayService).apply {
                    text = "Тест тап"
                    setOnClickListener {
                        ClickerAccessibilityService.testTap()
                        refreshStatus()
                    }
                }

                addView(header)
                addView(statusText)
                addView(toggleBtn)
                addView(calibrateBtn)
                addView(testTapBtn)
            }
        }

        panelView = view
        windowManager?.addView(panelView, panelParams)
        refreshStatus()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createDragListener(): View.OnTouchListener {
        var startRawX = 0f
        var startRawY = 0f
        var startX = 0
        var startY = 0
        var moved = false

        return View.OnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startRawX = event.rawX
                    startRawY = event.rawY
                    startX = panelParams.x
                    startY = panelParams.y
                    moved = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - startRawX).toInt()
                    val dy = (event.rawY - startRawY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    panelParams.x = (startX + dx).coerceAtLeast(0)
                    panelParams.y = (startY + dy).coerceAtLeast(0)
                    try {
                        windowManager?.updateViewLayout(panelView, panelParams)
                    } catch (_: Exception) {
                    }
                    moved
                }
                MotionEvent.ACTION_UP -> moved
                else -> false
            }
        }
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

    private fun removePanelView() {
        panelView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        panelView = null
        statusText = null
        toggleBtn = null
    }

    private fun refreshStatus() {
        if (isMinimized) return
        val svc = if (ClickerAccessibilityService.isServiceConnected()) "SVC:OK" else "SVC:OFF"
        val target = ClickerAccessibilityService.getTargetSummary()
        val taps = ClickerAccessibilityService.getTapCount()
        val last = ClickerAccessibilityService.getLastGestureStatus()
        val mode = if (isCapturing) "КАЛИБРОВКА" else if (isRunning) "РАБОТА" else "ПАУЗА"
        statusText?.text = "$mode | $svc | $last | Цель:$target | Тапов:$taps"
    }

    override fun onDestroy() {
        isActive = false
        uiHandler.removeCallbacks(statusUpdater)
        closeCaptureOverlay()
        removePanelView()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.perekup.clicker.ACTION_STOP"
        @Volatile var isActive: Boolean = false
            private set
    }
}
