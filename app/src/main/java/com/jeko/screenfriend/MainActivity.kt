package com.jeko.screenfriend

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private var intervalSeconds = 30
    private var startAfterPermission = false

    override fun onResume() {
        super.onResume()
        if (startAfterPermission) {
            startAfterPermission = false
            if (Settings.canDrawOverlays(this)) {
                startOverlayService()
            }
        }
    }

    private fun startOverlayService() {
        val interval = getSharedPreferences("settings", MODE_PRIVATE)
            .getInt("interval", intervalSeconds).coerceIn(10, 300)
        val serviceIntent = Intent(this, JekoOverlayService::class.java)
            .putExtra("interval", interval)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        Toast.makeText(this, "სიურპრიზი ჩაირთო!", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 42, 28, 28)
            setBackgroundColor(0xFF111116.toInt())
        }

        fun label(value: String, size: Float, color: Int = 0xFFFFFFFF.toInt()) =
            TextView(this).apply {
                text = value
                textSize = size
                setTextColor(color)
                gravity = Gravity.CENTER
            }

        root.addView(label("JEKO", 34f))
        root.addView(label("SECRET SCREEN FRIEND", 11f, 0xFFB8B8C2.toInt()))
        root.addView(Space(this), LinearLayout.LayoutParams(1, 34))
        root.addView(label("შენი პატარა სიურპრიზი", 22f))
        root.addView(label("პერსონაჟი ამ ეკრანზე არ გამოჩნდება.", 14f, 0xFFB8B8C2.toInt()))
        root.addView(Space(this), LinearLayout.LayoutParams(1, 38))
        root.addView(label("გამოჩენის ინტერვალი", 16f))

        val saved = getSharedPreferences("settings", MODE_PRIVATE)
        intervalSeconds = saved.getInt("interval", 30).coerceIn(10, 300)
        val intervalLabel = label("$intervalSeconds წამი", 28f)
        root.addView(intervalLabel)

        val slider = SeekBar(this).apply {
            max = 290
            progress = intervalSeconds - 10
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    intervalSeconds = 10 + progress
                    intervalLabel.text = "$intervalSeconds წამი"
                    saved.edit().putInt("interval", intervalSeconds).apply()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        root.addView(slider, LinearLayout.LayoutParams(-1, -2))
        root.addView(label("10 წამი                                      300 წამი", 11f, 0xFFB8B8C2.toInt()))
        root.addView(Space(this), LinearLayout.LayoutParams(1, 32))

        val start = Button(this).apply {
            text = "დაწყება"
            textSize = 17f
        }
        root.addView(start, LinearLayout.LayoutParams(-1, 56))

        val stop = Button(this).apply {
            text = "გამორთვა"
            textSize = 17f
        }
        root.addView(stop, LinearLayout.LayoutParams(-1, 56))
        root.addView(Space(this), LinearLayout.LayoutParams(1, 18))
        root.addView(label("ეკრანზე გამოჩენისთვის საჭიროა სპეციალური ნებართვა.", 12f, 0xFFB8B8C2.toInt()))
        setContentView(root)

        start.setOnClickListener {
            val artworkReady = try {
                assets.open("jeko_original.webp").use { true }
            } catch (_: Exception) {
                false
            }
            if (!artworkReady) {
                Toast.makeText(
                    this,
                    "ჯერ დაამატე app/src/main/assets/jeko_original.webp პერსონაჟის ორიგინალი ფოტო.",
                    Toast.LENGTH_LONG
                ).show()
                return@setOnClickListener
            }
            if (!Settings.canDrawOverlays(this)) {
                startAfterPermission = true
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
                Toast.makeText(this, "ჩართე სხვა აპებზე გამოჩენის უფლება.", Toast.LENGTH_LONG).show()
            } else {
                saved.edit().putInt("interval", intervalSeconds).apply()
                startOverlayService()
            }
        }

        stop.setOnClickListener {
            stopService(Intent(this, JekoOverlayService::class.java))
            Toast.makeText(this, "შეჩერებულია", Toast.LENGTH_SHORT).show()
        }
    }
}
