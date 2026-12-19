package com.jeko.touchline

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

class MainActivity : Activity() {
    private var thickness = 4
    private lateinit var thicknessLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 36, 28, 28)
        }
        root.addView(TextView(this).apply {
            text = "TOUCH LINE"
            textSize = 28f
            gravity = Gravity.CENTER
        }, match(WRAP))
        root.addView(TextView(this).apply {
            text = "ერთი შეხება — ფიქსირებული წერტილი. მეორე შეხება — მოძრავი ბოლო."
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 24)
        }, match(WRAP))
        thicknessLabel = TextView(this).apply { text = "ხაზის სისქე: $thickness"; textSize = 18f }
        root.addView(thicknessLabel, match(WRAP))
        root.addView(SeekBar(this).apply {
            max = 30
            progress = thickness
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, value: Int, fromUser: Boolean) {
                    thickness = value.coerceAtLeast(1)
                    thicknessLabel.text = "ხაზის სისქე: $thickness"
                    getSharedPreferences("touchline", MODE_PRIVATE).edit().putInt("thickness", thickness).apply()
                    sendUpdate()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }, match(WRAP))
        root.addView(button("Accessibility-ის ჩართვა") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(button("Overlay ნებართვა") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        root.addView(button("START") {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                startForegroundService(Intent(this, LineOverlayService::class.java).putExtra("thickness", thickness))
            }
        })
        root.addView(button("STOP") { stopService(Intent(this, LineOverlayService::class.java)) })
        root.addView(TextView(this).apply {
            text = "გამოყენება: ჩართე Accessibility და Overlay ნებართვები, დააჭირე START-ს. პირველი შეხება აფიქსირებს საწყის წერტილს; მეორე შეხება ქმნის მოძრავ ბოლოს. ორმაგი შეხება ხაზს შლის."
            textSize = 14f
            setPadding(0, 24, 0, 0)
        }, match(WRAP))
        setContentView(root)
    }

    private fun sendUpdate() {
        sendBroadcast(Intent(LineOverlayService.ACTION_THICKNESS).setPackage(packageName).putExtra("thickness", thickness))
    }
    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { action() }
        isAllCaps = false
    }
    private fun match(height: Int) = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, height)
    companion object { private const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT }
}
