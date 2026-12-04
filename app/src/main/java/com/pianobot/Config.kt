package com.pianobot

import android.content.Context

object Config {
    const val LANES = 4
    const val SCALE = 2              // a captura roda na metade da resolucao (mais rapido)
    const val DARK_LIMIT = 60        // abaixo disso o pixel conta como tecla preta
    const val COOLDOWN_MS = 90L      // tempo minimo entre toques na mesma coluna
    const val TAP_MS = 22L           // duracao do toque curto
    const val LONG_MIN_PX = 150      // tecla mais alta que isso (px reais) = tecla longa

    @Volatile var hitLine = 0.72f        // altura da linha de toque (0.0 topo, 1.0 base)
    @Volatile var scrollPxPerMs = 1.1f   // velocidade da queda, usada p/ calcular quanto segurar

    fun load(c: Context) {
        val p = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)
        hitLine = p.getInt("hit", 72) / 100f
        scrollPxPerMs = p.getInt("speed", 11) / 10f
    }

    fun save(c: Context, hit: Int, speed: Int) {
        c.getSharedPreferences("cfg", Context.MODE_PRIVATE).edit()
            .putInt("hit", hit).putInt("speed", speed).apply()
        load(c)
    }
}
