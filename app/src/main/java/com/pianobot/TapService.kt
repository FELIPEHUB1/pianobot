package com.pianobot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

class TapService : AccessibilityService() {

    companion object { var instance: TapService? = null }

    override fun onServiceConnected() { instance = this }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() { instance = null; super.onDestroy() }

    // cada item: x, y, duracao em ms. Todos os toques saem juntos num gesto so.
    fun tapMany(taps: List<Triple<Float, Float, Long>>) {
        if (taps.isEmpty()) return
        val b = GestureDescription.Builder()
        for ((x, y, d) in taps.take(10)) {
            val p = Path().apply { moveTo(x, y) }
            b.addStroke(GestureDescription.StrokeDescription(p, 0, d.coerceAtLeast(1)))
        }
        dispatchGesture(b.build(), null, null)
    }

    // arrastar de um ponto a outro (para a tecla laranja, depois de calibrar)
    fun drag(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long) {
        val p = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(p, 0, ms)).build()
        dispatchGesture(g, null, null)
    }
}
