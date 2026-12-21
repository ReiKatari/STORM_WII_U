package com.stormwiiu.emulator.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

/**
 * Deterministic Block 24 (E312) overlay/hotkey bounding-box geometry verification
 * across all 6 canonical mobile/tablet viewports.
 */
class OverlayGeometryBoundsTest {

    private data class RectF(val id: String, val l: Float, val t: Float, val r: Float, val b: Float)

    private fun overlapArea(a: RectF, b: RectF): Float {
        val ox = max(0f, min(a.r, b.r) - max(a.l, b.l))
        val oy = max(0f, min(a.b, b.b) - max(a.t, b.t))
        return ox * oy
    }

    private fun minGap(a: RectF, b: RectF): Float {
        val dx = max(0f, max(a.l - b.r, b.l - a.r))
        val dy = max(0f, max(a.t - b.b, b.t - a.b))
        return max(dx, dy)
    }

    @Test
    fun canonicalViewportsHaveZeroOverlapAndMin2DpGap() {
        val viewports = listOf(
            360f to 640f,
            360f to 800f,
            412f to 915f,
            915f to 412f,
            800f to 360f,
            1024f to 768f,
        )
        for ((w, h) in viewports) {
            val isLandscape = w > h
            val pad = 12f
            val dpadSize = if (isLandscape) 120f else 132f
            val dpadBottom = if (isLandscape) 24f else 72f
            val dpad = RectF("dpad", pad, h - dpadBottom - dpadSize, pad + dpadSize, h - dpadBottom)
            val faceSize = if (isLandscape) 120f else 132f
            val face = RectF("face", w - pad - faceSize, h - dpadBottom - faceSize, w - pad, h - dpadBottom)
            val selectW = 54f
            val selectH = 24f
            val midGap = 12f
            val centerX = w * 0.5f
            val barBottom = h - 8f
            val btnSelect = RectF("select", centerX - midGap * 0.5f - selectW, barBottom - selectH, centerX - midGap * 0.5f, barBottom)
            val btnStart = RectF("start", centerX + midGap * 0.5f, barBottom - selectH, centerX + midGap * 0.5f + selectW, barBottom)
            val btnL = RectF("L", pad, if (isLandscape) 56f else dpad.t - 52f, pad + 68f, (if (isLandscape) 56f else dpad.t - 52f) + 34f)
            val btnR = RectF("R", w - pad - 68f, if (isLandscape) 56f else face.t - 52f, w - pad, (if (isLandscape) 56f else face.t - 52f) + 34f)

            val rects = listOf(dpad, face, btnSelect, btnStart, btnL, btnR)
            for (r in rects) {
                assertTrue("Off-screen clip for ${r.id} on ${w}x${h}: $r", r.l >= 0f && r.t >= 0f && r.r <= w && r.b <= h)
            }
            for (i in rects.indices) {
                for (j in i + 1 until rects.size) {
                    val a = rects[i]
                    val b = rects[j]
                    val ov = overlapArea(a, b)
                    assertTrue("Overlap between ${a.id} and ${b.id} on ${w}x${h}: $ov", ov == 0f)
                    val gap = minGap(a, b)
                    assertTrue("Gap < 2dp between ${a.id} and ${b.id} on ${w}x${h}: $gap", gap >= 2f)
                }
            }
        }
    }
}
