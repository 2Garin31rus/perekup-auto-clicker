package com.perekup.clicker

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var panelBtn: Button
    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 64, 40, 40)
        }

        val title = TextView(this).apply {
            text = "Perekup Clicker"
            textSize = 24f
            setPadding(0, 0, 0, 24)
        }

        statusView = TextView(this).apply {
            textSize = 14f
            setPadding(0, 0, 0, 24)
        }

        val overlayPermBtn = Button(this).apply {
            text = "1. Разрешить оверлей"
            setOnClickListener {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }

        val accessibilityBtn = Button(this).apply {
            text = "2. Открыть спецвозможности"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        panelBtn = Button(this).apply {
            text = "3. Запустить панель"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                    return@setOnClickListener
                }

                if (OverlayService.isActive) {
                    val stopIntent = Intent(this@MainActivity, OverlayService::class.java).apply {
                        action = OverlayService.ACTION_STOP
                    }
                    startService(stopIntent)
                    stopService(Intent(this@MainActivity, OverlayService::class.java))
                } else {
                    startService(Intent(this@MainActivity, OverlayService::class.java))
                }
                refreshUi()
            }
        }

        root.addView(title)
        root.addView(statusView)
        root.addView(overlayPermBtn)
        root.addView(accessibilityBtn)
        root.addView(panelBtn)

        setContentView(root)
        refreshUi()
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun refreshUi() {
        val overlayOk = Settings.canDrawOverlays(this)
        val svcOk = ClickerAccessibilityService.isServiceConnected()
        statusView.text = "Оверлей: ${if (overlayOk) "ОК" else "нет"} | Служба: ${if (svcOk) "ОК" else "выкл"}"
        panelBtn.text = if (OverlayService.isActive) "3. Выключить панель" else "3. Запустить панель"
    }
}
