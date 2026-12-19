package com.jeko.touchline

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.View
import android.view.WindowManager

class LineOverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var lineView: LineView
    private var thickness = 4f
    private val thicknessReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            thickness = (intent?.getIntExtra("thickness", 4) ?: 4).toFloat()
            if (::lineView.isInitialized) lineView.invalidate()
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        thickness = getSharedPreferences("touchline", MODE_PRIVATE).getInt("thickness", 4).toFloat()
        lineView = LineView(this)
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type, flags, PixelFormat.TRANSLUCENT
        )
        wm.addView(lineView, params)
        val filter = IntentFilter(ACTION_THICKNESS)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(thicknessReceiver, filter, RECEIVER_NOT_EXPORTED) else registerReceiver(thicknessReceiver, filter)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotification()
        startForeground(77, buildNotification())
        when (intent?.action) {
            TouchCaptureService.ACTION_DRAW -> drawLine(
                intent.getFloatExtra("ax", 0f), intent.getFloatExtra("ay", 0f),
                intent.getFloatExtra("bx", 0f), intent.getFloatExtra("by", 0f)
            )
            TouchCaptureService.ACTION_CLEAR -> clearLine()
        }
        return START_STICKY
    }

    private fun createNotification() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel("touch_line", "Touch Line", NotificationManager.IMPORTANCE_LOW))
        }
    }
    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "touch_line") else Notification.Builder(this)
        return builder.setContentTitle("Touch Line is active").setContentText("Touch overlay is running").setSmallIcon(android.R.drawable.ic_menu_crop).build()
    }

    fun drawLine(ax: Float, ay: Float, bx: Float, by: Float) {
        lineView.setLine(ax, ay, bx, by, thickness)
    }
    fun clearLine() { lineView.clear() }

    override fun onDestroy() {
        try { unregisterReceiver(thicknessReceiver) } catch (_: Exception) {}
        if (::lineView.isInitialized) wm.removeView(lineView)
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null

    inner class LineView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; strokeCap = Paint.Cap.ROUND; style = Paint.Style.STROKE }
        private var coords: FloatArray? = null
        fun setLine(ax: Float, ay: Float, bx: Float, by: Float, width: Float) {
            coords = floatArrayOf(ax, ay, bx, by); paint.strokeWidth = width; invalidate()
        }
        fun clear() { coords = null; invalidate() }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            coords?.let { canvas.drawLine(it[0], it[1], it[2], it[3], paint) }
        }
    }
    companion object {
        const val ACTION_THICKNESS = "com.jeko.touchline.THICKNESS"
    }
}
