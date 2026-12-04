package com.pianobot

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.nio.ByteBuffer

class CaptureService : Service() {

    companion object { @Volatile var paused = false }

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var thread: HandlerThread? = null
    private var wm: WindowManager? = null
    private var overlay: View? = null
    private val last = LongArray(Config.LANES)
    private var w = 0
    private var h = 0
    private var rw = 0
    private var rh = 0

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") { stopSelf(); return START_NOT_STICKY }
        if (projection != null) return START_NOT_STICKY

        Config.load(this)
        paused = false

        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("bot", "Piano Bot", NotificationManager.IMPORTANCE_LOW)
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, CaptureService::class.java).setAction("STOP"),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, "bot")
            .setContentTitle("Piano Bot ligado")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .addAction(Notification.Action.Builder(null, "PARAR", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(1, n)
        }

        val code = intent?.getIntExtra("code", 0) ?: 0
        @Suppress("DEPRECATION")
        val data = intent?.getParcelableExtra<Intent>("data") ?: return START_NOT_STICKY
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = mpm.getMediaProjection(code, data)

        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(dm)
        w = dm.widthPixels
        h = dm.heightPixels
        rw = w / Config.SCALE
        rh = h / Config.SCALE

        thread = HandlerThread("cap").also { it.start() }
        val handler = Handler(thread!!.looper)
        projection!!.registerCallback(object : MediaProjection.Callback() {}, handler)

        reader = ImageReader.newInstance(rw, rh, PixelFormat.RGBA_8888, 3)
        display = projection!!.createVirtualDisplay(
            "cap", rw, rh, dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader!!.surface, null, handler
        )
        reader!!.setOnImageAvailableListener({ r -> analyze(r) }, handler)

        addOverlay()
        return START_NOT_STICKY
    }

    private fun rgb(buf: ByteBuffer, x: Int, y: Int, rs: Int, px: Int): Triple<Int, Int, Int>? {
        if (x < 0 || y < 0 || x >= rw || y >= rh) return null
        val o = y * rs + x * px
        if (o + 2 >= buf.limit()) return null
        val r = buf.get(o).toInt() and 0xFF
        val g = buf.get(o + 1).toInt() and 0xFF
        val b = buf.get(o + 2).toInt() and 0xFF
        return Triple(r, g, b)
    }

    private fun dark(buf: ByteBuffer, x: Int, y: Int, rs: Int, px: Int): Boolean {
        val (r, g, b) = rgb(buf, x, y, rs, px) ?: return false
        return r < Config.DARK_LIMIT && g < Config.DARK_LIMIT && b < Config.DARK_LIMIT
    }

    private fun purple(buf: ByteBuffer, x: Int, y: Int, rs: Int, px: Int): Boolean {
        val (r, g, b) = rgb(buf, x, y, rs, px) ?: return false
        return r > 95 && b > 95 && g < 85
    }

    private fun laneDark(buf: ByteBuffer, cx: Int, y: Int, spread: Int, rs: Int, px: Int): Boolean {
        var c = 0
        if (dark(buf, cx - spread, y, rs, px)) c++
        if (dark(buf, cx, y, rs, px)) c++
        if (dark(buf, cx + spread, y, rs, px)) c++
        return c >= 2
    }

    private fun lanePurple(buf: ByteBuffer, cx: Int, y: Int, spread: Int, rs: Int, px: Int): Boolean {
        var c = 0
        if (purple(buf, cx - spread, y, rs, px)) c++
        if (purple(buf, cx, y, rs, px)) c++
        if (purple(buf, cx + spread, y, rs, px)) c++
        return c >= 2
    }

    private fun analyze(r: ImageReader) {
        val img = r.acquireLatestImage() ?: return
        try {
            if (paused) return
            val plane = img.planes[0]
            val buf = plane.buffer
            val rs = plane.rowStride
            val px = plane.pixelStride
            val hitY = (rh * 0.50f).toInt().coerceIn(10, rh - 1)
            val now = System.currentTimeMillis()
            val taps = ArrayList<Triple<Float, Float, Long>>()
            val spread = rw / Config.LANES / 4

            for (i in 0 until Config.LANES) {
                if (now - last[i] < Config.COOLDOWN_MS) continue
                val cx = ((i + 0.5f) * rw / Config.LANES).toInt()

                val hitDark = laneDark(buf, cx, hitY, spread, rs, px) ||
                    laneDark(buf, cx, hitY - 6, spread, rs, px) ||
                    laneDark(buf, cx, hitY + 6, spread, rs, px)

                val hitPurple = !hitDark && (
                    lanePurple(buf, cx, hitY, spread, rs, px) ||
                        lanePurple(buf, cx, hitY - 6, spread, rs, px) ||
                        lanePurple(buf, cx, hitY + 6, spread, rs, px)
                    )

                if (!hitDark && !hitPurple) continue

                val realX = (cx * Config.SCALE).toFloat()
                val realY = (hitY * Config.SCALE).toFloat()

                if (hitPurple) {
                    val endX = (realX + (w / Config.LANES) * 0.35f).coerceAtMost((w - 20).toFloat())
                    val endY = (realY - (h * 0.08f)).coerceAtLeast(40f)
                    TapService.instance?.drag(realX, realY, endX, endY, 90L)
                    last[i] = now + 70L
                } else {
                    taps.add(Triple(realX, realY, Config.TAP_MS))
                    last[i] = now
                }
            }

            if (taps.isNotEmpty()) {
                TapService.instance?.tapMany(taps)
            }
        } finally {
            img.close()
        }
    }

    private fun addOverlay() {
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(14, 10, 14, 10)
            background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(Color.parseColor("#E614532D"))
                setStroke(3, Color.parseColor("#804ADE80"))
            }
        }

        val handle = TextView(this).apply {
            text = "⋮⋮"
            textSize = 18f
            setTextColor(Color.parseColor("#BBF7D0"))
            setPadding(18, 0, 14, 0)
        }

        val pauseBtn = mkBtn("⏸ Pausar", "#16A34A")
        val stopBtn = mkBtn("✕", "#15803D")

        row.addView(handle)
        row.addView(pauseBtn)
        row.addView(stopBtn)

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 120
        }

        pauseBtn.setOnClickListener {
            paused = !paused
            if (paused) {
                pauseBtn.text = "▶ Continuar"
                pauseBtn.background = mkBtnBg("#059669")
            } else {
                pauseBtn.text = "⏸ Pausar"
                pauseBtn.background = mkBtnBg("#16A34A")
            }
        }

        stopBtn.setOnClickListener { stopSelf() }

        handle.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0f; var sy = 0f; var ox = 0; var oy = 0
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = lp.x; oy = lp.y }
                    MotionEvent.ACTION_MOVE -> {
                        lp.x = ox + (e.rawX - sx).toInt()
                        lp.y = oy + (e.rawY - sy).toInt()
                        wm?.updateViewLayout(row, lp)
                    }
                }
                return true
            }
        })

        wm?.addView(row, lp)
        overlay = row
    }

    private fun mkBtnBg(colorHex: String): GradientDrawable = GradientDrawable().apply {
        cornerRadius = 999f
        setColor(Color.parseColor(colorHex))
    }

    private fun mkBtn(t: String, colorHex: String): Button = Button(this).apply {
        text = t
        isAllCaps = false
        setTextColor(Color.WHITE)
        textSize = 14f
        minHeight = 0
        minimumHeight = 0
        minWidth = 0
        minimumWidth = 0
        setPadding(28, 12, 28, 12)
        background = mkBtnBg(colorHex)
    }

    override fun onDestroy() {
        try { overlay?.let { wm?.removeView(it) } } catch (_: Exception) {}
        display?.release(); reader?.close(); projection?.stop(); thread?.quitSafely()
        super.onDestroy()
    }
}
