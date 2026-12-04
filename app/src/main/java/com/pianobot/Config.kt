package com.pianobot

import android.content.Context

object Config {
    const val LANES = 4
    const val SCALE = 2               // resolução reduzida para leitura mais rápida
    const val DARK_LIMIT = 95         // margem maior para apanhar teclas com brilho/efeito
    const val COOLDOWN_MS = 45L       // intervalo curto para não falhar notas rápidas na mesma faixa
    const val TAP_MS = 16L            // toque curto e rápido
    const val LONG_MIN_PX = 160       // altura mínima real para tratar como nota longa
    const val MAX_HOLD_MS = 2500L     // limite de segurança para não prender a faixa por demasiado tempo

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
