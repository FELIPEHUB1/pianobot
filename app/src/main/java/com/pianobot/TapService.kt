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

    fun tapMany(taps: List<Triple<Float, Float, Long>>) {
        if (taps.isEmpty()) return
        val b = GestureDescription.Builder()
        for ((x, y, d) in taps.take(10)) {
            val p = Path().apply { moveTo(x, y) }
            b.addStroke(GestureDescription.StrokeDescription(p, 0L, d.coerceAtLeast(10L)))
        }
        dispatchGesture(b.build(), null, null)
    }

    fun drag(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long) {
        val p = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(p, 0L, ms.coerceAtLeast(10L))).build()
        dispatchGesture(g, null, null)
    }
}
.Builder()
            .addStroke(GestureDescription.StrokeDescription(p, 0, ms)).build()
        dispatchGesture(g, null, null)
    }
}
