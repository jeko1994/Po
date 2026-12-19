package com.jeko.touchline

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityEvent
import android.graphics.PointF

class TouchCaptureService : AccessibilityService() {
    private var anchor: PointF? = null
    private var end: PointF? = null
    private var lineVisible = false
    private var activePointerId = -1
    private var lastTapAt = 0L
    private var lastTapX = 0f
    private var lastTapY = 0f

    override fun onServiceConnected() {
        val info = serviceInfo
        info.flags = info.flags or AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE
        if (Build.VERSION.SDK_INT >= 34) info.flags = info.flags or 0x8000 // FLAG_SEND_MOTION_EVENTS
        serviceInfo = info
    }

    override fun onMotionEvent(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val x = event.rawX
                val y = event.rawY
                if (lineVisible && isDoubleTap(x, y)) {
                    anchor = null; end = null; lineVisible = false
                    sendClear()
                    activePointerId = -1
                    return
                }
                if (anchor == null) {
                    anchor = PointF(x, y)
                } else if (!lineVisible) {
                    end = PointF(x, y)
                    activePointerId = event.getPointerId(0)
                    lineVisible = true
                    updateLine()
                } else {
                    activePointerId = event.getPointerId(0)
                    end = PointF(x, y)
                    updateLine()
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (anchor == null && event.pointerCount >= 1) anchor = PointF(event.getRawX(0), event.getRawY(0))
                if (event.pointerCount >= 2) {
                    val index = event.actionIndex
                    activePointerId = event.getPointerId(index)
                    end = PointF(event.getRawX(index), event.getRawY(index))
                    lineVisible = true
                    updateLine()
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (activePointerId != -1 && lineVisible) {
                    val index = event.findPointerIndex(activePointerId)
                    if (index >= 0) {
                        end = PointF(event.getRawX(index), event.getRawY(index))
                        updateLine()
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                if (event.getPointerId(event.actionIndex.coerceAtMost(event.pointerCount - 1)) == activePointerId) activePointerId = -1
                if (lineVisible) updateLine()
            }
        }
    }

    private fun isDoubleTap(x: Float, y: Float): Boolean {
        val now = SystemClock.uptimeMillis()
        val double = now - lastTapAt < 350 && kotlin.math.hypot((x-lastTapX).toDouble(), (y-lastTapY).toDouble()) < 90
        lastTapAt = now; lastTapX = x; lastTapY = y
        return double
    }
    private fun updateLine() {
        val a = anchor ?: return
        val b = end ?: return
        val intent = Intent(this, LineOverlayService::class.java).setAction(ACTION_DRAW)
            .putExtra("ax", a.x).putExtra("ay", a.y).putExtra("bx", b.x).putExtra("by", b.y)
        startService(intent)
    }
    private fun sendClear() { startService(Intent(this, LineOverlayService::class.java).setAction(ACTION_CLEAR)) }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    companion object {
        const val ACTION_DRAW = "com.jeko.touchline.DRAW"
        const val ACTION_CLEAR = "com.jeko.touchline.CLEAR"
    }
}
