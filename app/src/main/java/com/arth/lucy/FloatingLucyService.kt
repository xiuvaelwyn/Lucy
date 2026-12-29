package com.arth.lucy

import android.app.Notification
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.ImageView
import androidx.core.app.NotificationCompat

class FloatingLucyService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var root: LinearLayout
    private lateinit var face: TextView
    private lateinit var body: ImageView
    private lateinit var params: WindowManager.LayoutParams
    private val handler = Handler(Looper.getMainLooper())

    private var mood = "idle"
    private var moodUntil = 0L
    private var shown = ""
    private var dir = 1
    private var frame = 0
    private var dragging = false
    private val taps = ArrayList<Long>()

    private val emoji = mapOf("idle" to "🙂", "walk" to "🎵", "happy" to "💖", "angry" to "💢", "sleepy" to "💤")

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun setMood(m: String, ms: Long) {
        mood = m
        moodUntil = SystemClock.uptimeMillis() + ms
        show(m)
    }

    private fun show(m: String) {
        if (m == shown) return
        shown = m
        face.text = emoji[m]
        val files = assets.list("pet") ?: emptyArray()
        val file = listOf(m, "idle").firstNotNullOfOrNull { n ->
            files.firstOrNull { it == "$n.gif" || it == "$n.webp" || it == "$n.png" }
        }
        if (file == null) {
            body.setImageResource(R.drawable.lucy_avatar)
        } else if (Build.VERSION.SDK_INT >= 28) {
            val d = ImageDecoder.decodeDrawable(ImageDecoder.createSource(assets, "pet/$file"))
            body.setImageDrawable(d)
            (d as? AnimatedImageDrawable)?.start()
        } else {
            body.setImageBitmap(assets.open("pet/$file").use { BitmapFactory.decodeStream(it) })
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            frame++
            if (!dragging && SystemClock.uptimeMillis() > moodUntil) {
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                if (hour >= 23 || hour < 7) setMood("sleepy", 10000)
                else if (Math.random() < 0.5) {
                    dir = if (Math.random() < 0.5) 1 else -1
                    setMood("walk", (2000..6000).random().toLong())
                } else setMood("idle", (2000..5000).random().toLong())
            }
            if (!dragging && mood == "walk") {
                val max = resources.displayMetrics.widthPixels - root.width
                params.x += dir * dp(2)
                if (params.x <= 0) dir = 1
                if (params.x >= max) dir = -1
                params.x = params.x.coerceIn(0, maxOf(0, max))
                wm.updateViewLayout(root, params)
            }
            body.scaleX = if (mood == "walk") dir.toFloat() else 1f
            val speed = when (mood) { "walk", "happy" -> 0.6; "angry" -> 1.5; "sleepy" -> 0.08; else -> 0.15 }
            val wave = Math.sin(frame * speed).toFloat()
            body.translationY = wave * dp(4)
            body.rotation = if (mood == "angry" || mood == "walk") wave * 5 else 0f
            handler.postDelayed(this, 40)
        }
    }

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager

        face = TextView(this).apply { textSize = 20f; gravity = Gravity.CENTER }
        body = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(face, LinearLayout.LayoutParams(dp(110), dp(30)))
            addView(body, LinearLayout.LayoutParams(dp(110), dp(220)))
        }

        @Suppress("DEPRECATION")
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                   else WindowManager.LayoutParams.TYPE_PHONE
        params = WindowManager.LayoutParams(dp(110), dp(250), type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 60
            y = resources.displayMetrics.heightPixels / 2
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        val openApp = Runnable {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        root.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x; startY = params.y
                    touchX = e.rawX; touchY = e.rawY
                    dragging = false
                    handler.postDelayed(openApp, 600)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - touchX).toInt()
                    val dy = (e.rawY - touchY).toInt()
                    if (dragging || Math.abs(dx) > dp(8) || Math.abs(dy) > dp(8)) {
                        dragging = true
                        handler.removeCallbacks(openApp)
                        params.x = startX + dx
                        params.y = startY + dy
                        wm.updateViewLayout(root, params)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(openApp)
                    if (e.action == MotionEvent.ACTION_UP && !dragging && e.eventTime - e.downTime < 600) {
                        val now = SystemClock.uptimeMillis()
                        taps.add(now)
                        taps.removeAll { now - it > 3000 }
                        setMood(if (taps.size >= 4) "angry" else "happy", 3000)
                    }
                    dragging = false
                }
            }
            true
        }

        wm.addView(root, params)
        handler.post(tick)
    }

    private fun startForegroundNotification() {
        val channelId = "lucy_overlay_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Lucy Overlay Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Lucy Assistant")
            .setContentText("Lucy sedang menemani di skrin awak.")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        startForeground(1, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        if (::root.isInitialized) wm.removeView(root)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
