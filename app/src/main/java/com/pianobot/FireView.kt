package com.pianobot

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.sin
import kotlin.random.Random

// Fundo animado de fogo
class FireView(c: Context) : View(c) {
    private val n = 170
    private val px = FloatArray(n); private val py = FloatArray(n)
    private val vx = FloatArray(n); private val vy = FloatArray(n)
    private val life = FloatArray(n); private val decay = FloatArray(n)
    private val size = FloatArray(n); private val ph = FloatArray(n)
    private val bg = Paint()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
    }
    private var lastT = 0L

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        bg.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(0xFF050508.toInt(), 0xFF1C0603.toInt(), 0xFF5C1500.toInt()),
            floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP
        )
        for (i in 0 until n) spawn(i, true)
    }

    private fun spawn(i: Int, first: Boolean) {
        px[i] = Random.nextFloat() * width
        py[i] = height + Random.nextFloat() * 30f
        vy[i] = -(140f + Random.nextFloat() * 280f)
        vx[i] = (Random.nextFloat() - 0.5f) * 40f
        decay[i] = 0.28f + Random.nextFloat() * 0.45f
        life[i] = if (first) Random.nextFloat() else 1f
        size[i] = 16f + Random.nextFloat() * 40f
        ph[i] = Random.nextFloat() * 6.28f
        if (first) py[i] = height - Random.nextFloat() * height * 0.6f
    }

    override fun onDraw(c: Canvas) {
        val now = System.nanoTime()
        val dt = if (lastT == 0L) 0.016f else ((now - lastT) / 1e9f).coerceAtMost(0.05f)
        lastT = now
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bg)
        for (i in 0 until n) {
            life[i] -= decay[i] * dt
            if (life[i] <= 0f) { spawn(i, false); continue }
            py[i] += vy[i] * dt
            px[i] += (vx[i] + sin(ph[i] + life[i] * 9f) * 40f) * dt
            val t = life[i]
            val g = (40 + 190 * t * t).toInt().coerceIn(0, 255)
            val a = (t * 150).toInt().coerceIn(0, 255)
            p.color = Color.argb(a, 255, g, 10)
            c.drawCircle(px[i], py[i], size[i] * (0.35f + 0.65f * t), p)
        }
        postInvalidateOnAnimation()
    }
}
