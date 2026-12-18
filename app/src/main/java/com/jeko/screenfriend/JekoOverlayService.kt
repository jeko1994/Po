package com.jeko.screenfriend

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import androidx.core.app.NotificationCompat

/**
 * Surprise animation sequence:
 *  - walk across the full screen
 *  - pause near the far edge and make a friendly body-sway gesture
 *  - exit completely
 *  - after the selected delay, peek from that edge and hide
 *  - after the selected delay, peek from the opposite edge and hide
 *  - after the selected delay, walk back across the display
 *
 * The supplied character art is one flattened WEBP image, so this starter
 * animates the complete cutout. It does not deform individual limbs.
 */
class JekoOverlayService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var character: ImageView? = null
    private var intervalSeconds = 30
    private var walkDirection = 1
    private var completedPeeks = 0
    private val channelId = "screen_surprise"

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intervalSeconds = (intent?.getIntExtra("interval", 30) ?: 30).coerceIn(10, 300)
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        handler.removeCallbacksAndMessages(null)
        removeCharacter()
        walkDirection = 1
        completedPeeks = 0
        runFullWalk()
        return START_STICKY
    }

    private fun createNotification() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "ეკრანის სიურპრიზი", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("სიურპრიზი ჩართულია")
            .setContentText("პატარა სტუმარი პერიოდულად გამოჩნდება ეკრანზე")
            .setOngoing(true)
            .build()
        startForeground(7, notification)
    }

    private fun loadOriginal(): Bitmap =
        assets.open("jeko_original.webp").use { BitmapFactory.decodeStream(it) }

    private fun loadPeek(): Bitmap {
        val original = loadOriginal()
        // The supplied image itself is used: this crop shows the face and raised arm.
        val left = (original.width * 0.10f).toInt().coerceAtLeast(0)
        val width = (original.width * 0.78f).toInt().coerceAtMost(original.width - left)
        val height = (original.height * 0.53f).toInt().coerceAtMost(original.height)
        return Bitmap.createBitmap(original, left, 0, width, height)
    }

    @Suppress("DEPRECATION")
    private fun makeOverlayParams(width: Int, height: Int, y: Int): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }
        return WindowManager.LayoutParams(
            width,
            height,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.y = y
        }
    }

    private fun showCharacter(peeking: Boolean): ImageView {
        removeCharacter()
        val bitmap = if (peeking) loadPeek() else loadOriginal()
        val metrics = resources.displayMetrics
        val width = (metrics.widthPixels * if (peeking) 0.44f else 0.34f).toInt()
        val height = (width * bitmap.height.toFloat() / bitmap.width).toInt()
        val y = (metrics.heightPixels * 0.52f).toInt().coerceAtLeast(0)

        val image = ImageView(this).apply {
            setImageBitmap(bitmap)
            scaleType = ImageView.ScaleType.FIT_CENTER
            alpha = 1f
        }
        windowManager?.addView(image, makeOverlayParams(width, height, y))
        character = image
        return image
    }

    private fun removeCharacter() {
        character?.let { view ->
            view.animate().cancel()
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
                // The system may already have removed the overlay.
            }
        }
        character = null
    }

    /** Move the overlay window itself from one X coordinate to another. */
    private fun animateWindowX(
        view: View,
        fromX: Int,
        toX: Int,
        durationMs: Long,
        interpolator: android.animation.TimeInterpolator,
        withFootprints: Boolean = false,
        onEnd: () -> Unit
    ) {
        val params = view.layoutParams as WindowManager.LayoutParams
        params.x = fromX
        try {
            windowManager?.updateViewLayout(view, params)
        } catch (_: Exception) {
            return
        }

        var lastFootprintAt = 0L
        ValueAnimator.ofInt(fromX, toX).apply {
            duration = durationMs
            this.interpolator = interpolator
            addUpdateListener { animator ->
                params.x = animator.animatedValue as Int
                try {
                    windowManager?.updateViewLayout(view, params)
                } catch (_: Exception) {
                    cancel()
                    return@addUpdateListener
                }
                if (withFootprints) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastFootprintAt >= 340L) {
                        lastFootprintAt = now
                        addTinyFootprint(params.x, params.y, params.width, params.height)
                    }
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (character === view) onEnd()
                }
            })
            start()
        }
    }

    private fun addTinyFootprint(characterX: Int, characterY: Int, characterWidth: Int, characterHeight: Int) {
        val density = resources.displayMetrics.density
        val markWidth = (10f * density).toInt().coerceAtLeast(6)
        val markHeight = (9f * density).toInt().coerceAtLeast(5)
        val trailingSide = if (walkDirection > 0) 0.38f else 0.62f
        val markX = characterX + (characterWidth * trailingSide).toInt()
        val markY = characterY + characterHeight - (2f * density).toInt()
        val mark = FootprintStamp(this).apply { alpha = 0.42f }
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val footprintParams = WindowManager.LayoutParams(
            markWidth,
            markHeight,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = markX
            y = markY
        }
        try {
            windowManager?.addView(mark, footprintParams)
            mark.animate().alpha(0f).setStartDelay(360L).setDuration(700L)
                .withEndAction {
                    try { windowManager?.removeView(mark) } catch (_: Exception) { }
                }.start()
        } catch (_: Exception) {
            // A print is decorative only; skip it if the system rejects its overlay.
        }
    }

    private fun runFullWalk() {
        val image = showCharacter(peeking = false)
        val screenWidth = resources.displayMetrics.widthPixels
        val viewWidth = image.layoutParams.width
        val startX = if (walkDirection > 0) -viewWidth else screenWidth
        val pauseX = if (walkDirection > 0) screenWidth - (viewWidth * 0.58f).toInt()
            else -(viewWidth * 0.42f).toInt()
        val exitX = if (walkDirection > 0) screenWidth else -viewWidth

        // Mild vertical bob while crossing, without changing the supplied artwork.
        val bob = ValueAnimator.ofFloat(0f, -5f, 0f, -5f, 0f).apply {
            duration = 1700L
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { image.translationY = it.animatedValue as Float }
            start()
        }

        animateWindowX(image, startX, pauseX, 8500L, LinearInterpolator(), withFootprints = true) {
            bob.cancel()
            image.translationY = 0f
            // A short friendly pause/sway at the far edge before exiting.
            image.animate().rotationBy(4f).setDuration(240L).withEndAction {
                image.animate().rotationBy(-8f).setDuration(300L).withEndAction {
                    image.animate().rotationBy(4f).setDuration(240L).withEndAction {
                        animateWindowX(image, pauseX, exitX, 900L, DecelerateInterpolator()) {
                            removeCharacter()
                            completedPeeks = 0
                            handler.postDelayed(
                                { runPeek(walkDirection) },
                                intervalSeconds * 1000L
                            )
                        }
                    }.start()
                }.start()
            }.start()
        }
    }

    /** edge = +1: right side; edge = -1: left side. */
    private fun runPeek(edge: Int) {
        val image = showCharacter(peeking = true)
        val screenWidth = resources.displayMetrics.widthPixels
        val viewWidth = image.layoutParams.width

        val hiddenX: Int
        val visibleX: Int
        if (edge > 0) {
            hiddenX = screenWidth - (viewWidth * 0.10f).toInt()
            visibleX = screenWidth - (viewWidth * 0.53f).toInt()
        } else {
            hiddenX = -(viewWidth * 0.90f).toInt()
            visibleX = -(viewWidth * 0.47f).toInt()
        }

        image.alpha = 0f
        // Fade in as the face and raised arm slide into view.
        image.animate().alpha(1f).setDuration(650L).start()
        animateWindowX(image, hiddenX, visibleX, 650L, DecelerateInterpolator()) {
            image.animate().rotationBy(5f).setDuration(220L).withEndAction {
                image.animate().rotationBy(-10f).setDuration(300L).withEndAction {
                    image.animate().rotationBy(5f).setDuration(220L).withEndAction {
                        image.animate().alpha(0f).setDuration(220L).withEndAction {
                            animateWindowX(image, visibleX, hiddenX, 500L, DecelerateInterpolator()) {
                                removeCharacter()
                                completedPeeks += 1
                                if (completedPeeks == 1) {
                                    handler.postDelayed(
                                        { runPeek(-edge) },
                                        intervalSeconds * 1000L
                                    )
                                } else {
                                    walkDirection = -walkDirection
                                    handler.postDelayed(
                                        { runFullWalk() },
                                        intervalSeconds * 1000L
                                    )
                                }
                            }
                        }.start()
                    }.start()
                }.start()
            }.start()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        removeCharacter()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}


/** Small, discreet paw-like prints left beneath the character while it walks. */
private class FootprintStamp(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(145, 150, 18, 24)
        style = Paint.Style.FILL
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val unit = width.coerceAtMost(height).toFloat()
        val cx = width / 2f
        val cy = height * 0.72f
        canvas.drawOval(RectF(cx - unit * 0.20f, cy - unit * 0.05f, cx + unit * 0.20f, cy + unit * 0.24f), paint)
        val toeRadius = unit * 0.075f
        canvas.drawCircle(cx - unit * 0.21f, cy - unit * 0.20f, toeRadius, paint)
        canvas.drawCircle(cx - unit * 0.07f, cy - unit * 0.29f, toeRadius, paint)
        canvas.drawCircle(cx + unit * 0.07f, cy - unit * 0.29f, toeRadius, paint)
        canvas.drawCircle(cx + unit * 0.21f, cy - unit * 0.20f, toeRadius, paint)
    }
}
