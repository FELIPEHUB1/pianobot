package com.pianobot

import android.content.Context

object Config {
    const val LANES = 4
    const val SCALE = 2
    const val DARK_LIMIT = 80
    const val COOLDOWN_MS = 55L
    const val TAP_MS = 18L
    const val LONG_MIN_PX = 999999   // desativa cálculo de nota longa

    @Volatile var hitLine = 0.50f      // metade da tela (50%)
    @Volatile var scrollPxPerMs = 1.0f

    fun load(c: Context) {
        hitLine = 0.50f
        scrollPxPerMs = 1.0f
    }

    fun save(c: Context, hit: Int, speed: Int) {
        hitLine = 0.50f
        scrollPxPerMs = 1.0f
    }
}
 segurança para não prender a faixa por demasiado tempo

    @Volatile var hitLine = 0.72f        // altura da linha de toque (0.0 topo, 1.0 base)
    @Volatile var scrollPxPerMs = 1.2f   // velocidade base da queda

    fun load(c: Context) {
        val p = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)
        hitLine = p.getInt("hit", 72) / 100f
        scrollPxPerMs = (p.getInt("speed", 12).coerceAtLeast(1)) / 10f
    }

    fun save(c: Context, hit: Int, speed: Int) {
        c.getSharedPreferences("cfg", Context.MODE_PRIVATE).edit()
            .putInt("hit", hit).putInt("speed", speed).apply()
        load(c)
    }
}
