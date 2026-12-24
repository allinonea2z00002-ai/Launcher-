package com.allinonea2z.launcher

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View

/** In-app drawn wallpaper per theme + variant. No images, no fake content. */
class WallpaperView(ctx: Context) : View(ctx) {
    var theme: Int = 3
    var variant: Int = 0
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var tickScheduled = false

    private fun palette(): IntArray {
        val v = ((variant % 4) + 4) % 4
        return when (theme) {
            1 -> arrayOf(
                intArrayOf(0xFFDFF2FF.toInt(), 0xFFF6FBFF.toInt(), 0xFFFFE9D6.toInt()),
                intArrayOf(0xFFE3F7E8.toInt(), 0xFFF7FFF9.toInt(), 0xFFD9F0FF.toInt()),
                intArrayOf(0xFFFFE3EC.toInt(), 0xFFFFF7F2.toInt(), 0xFFE3E8FF.toInt()),
                intArrayOf(0xFFE8E3FF.toInt(), 0xFFF8F7FF.toInt(), 0xFFDFF6FF.toInt())
            )[v]
            2 -> arrayOf(
                intArrayOf(0xFF0B1026.toInt(), 0xFF14224D.toInt(), 0xFF0A2E3A.toInt()),
                intArrayOf(0xFF160B26.toInt(), 0xFF2A1450.toInt(), 0xFF0B2A3A.toInt()),
                intArrayOf(0xFF061A14.toInt(), 0xFF0D3325.toInt(), 0xFF10233A.toInt()),
                intArrayOf(0xFF1A0B14.toInt(), 0xFF3A1230.toInt(), 0xFF141A3A.toInt())
            )[v]
            4 -> arrayOf(
                intArrayOf(0xFF6A3DF0.toInt(), 0xFFD6338F.toInt(), 0xFFFF8A3D.toInt()),
                intArrayOf(0xFF0FA3A3.toInt(), 0xFF2E7CF6.toInt(), 0xFF7A3DF0.toInt()),
                intArrayOf(0xFFF0452E.toInt(), 0xFFF59E0B.toInt(), 0xFF2ECC71.toInt()),
                intArrayOf(0xFF2323B8.toInt(), 0xFF0EA5C6.toInt(), 0xFF3ECF8E.toInt())
            )[v]
            else -> arrayOf( // আইফোন aurora
                intArrayOf(0xFF0A0A2E.toInt(), 0xFF2A1A6B.toInt(), 0xFF6B1A5E.toInt()),
                intArrayOf(0xFF02181F.toInt(), 0xFF064E5E.toInt(), 0xFF123A7A.toInt()),
                intArrayOf(0xFF1F0A2E.toInt(), 0xFF5E1A4E.toInt(), 0xFFB83A2E.toInt()),
                intArrayOf(0xFF0A1A0A.toInt(), 0xFF14532D.toInt(), 0xFF0E4E5E.toInt())
            )[v]
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val colors = palette()
        paint.maskFilter = null
        paint.shader = LinearGradient(0f, 0f, w * 0.4f, h, colors, null, Shader.TileMode.CLAMP)
        paint.alpha = 255
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        when (theme) {
            1 -> drawClouds(canvas, w, h)
            3 -> drawAurora(canvas, w, h)
            4 -> drawBubbles(canvas, w, h)
            else -> drawGlow(canvas, w, h)
        }
        if (theme == 1 && !tickScheduled) {
            tickScheduled = true
            postDelayed({
                tickScheduled = false
                if (theme == 1) invalidate()
            }, 90)
        }
    }

    private fun blob(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int, alpha: Int) {
        paint.shader = RadialGradient(
            cx, cy, r,
            Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)),
            Color.argb(0, Color.red(color), Color.green(color), Color.blue(color)),
            Shader.TileMode.CLAMP
        )
        paint.alpha = 255
        canvas.drawCircle(cx, cy, r, paint)
        paint.shader = null
    }

    private fun drawAurora(canvas: Canvas, w: Float, h: Float) {
        // Layered aurora blobs over a darker top, closer to the demo.
        blob(canvas, w * 0.88f, h * 0.06f, w * 0.72f, 0xFFFF5A8A.toInt(), 165)
        blob(canvas, w * 0.08f, h * 0.22f, w * 0.78f, 0xFF4B6BFF.toInt(), 165)
        blob(canvas, w * 0.55f, h * 0.42f, w * 0.62f, 0xFFB45CFF.toInt(), 120)
        blob(canvas, w * 0.82f, h * 0.68f, w * 0.85f, 0xFF8A3DFF.toInt(), 155)
        blob(canvas, w * 0.12f, h * 0.82f, w * 0.72f, 0xFF0EA5C6.toInt(), 130)
        blob(canvas, w * 0.62f, h * 1.02f, w * 0.66f, 0xFFFF8A3D.toInt(), 85)
        // Darken the very top so the status row / island reads cleanly.
        paint.shader = LinearGradient(
            0f, 0f, 0f, h * 0.22f,
            intArrayOf(0x8C05051A.toInt(), 0x0005051A),
            null, Shader.TileMode.CLAMP
        )
        paint.alpha = 255
        canvas.drawRect(0f, 0f, w, h * 0.22f, paint)
        paint.shader = null
    }

    private fun drawGlow(canvas: Canvas, w: Float, h: Float) {
        blob(canvas, w * 0.9f, h * 0.08f, w * 0.7f, 0xFF2E7CF6.toInt(), 110)
        blob(canvas, w * 0.05f, h * 0.55f, w * 0.75f, 0xFF0FA3A3.toInt(), 90)
        blob(canvas, w * 0.85f, h * 0.95f, w * 0.7f, 0xFF7A3DF0.toInt(), 100)
    }

    private fun drawBubbles(canvas: Canvas, w: Float, h: Float) {
        blob(canvas, w * 0.15f, h * 0.15f, w * 0.45f, 0xFFFFFFFF.toInt(), 70)
        blob(canvas, w * 0.9f, h * 0.4f, w * 0.5f, 0xFFFFE29A.toInt(), 90)
        blob(canvas, w * 0.2f, h * 0.85f, w * 0.55f, 0xFF8AFFD1.toInt(), 80)
    }

    private fun drawClouds(canvas: Canvas, w: Float, h: Float) {
        paint.color = Color.WHITE
        paint.maskFilter = BlurMaskFilter(70f, BlurMaskFilter.Blur.NORMAL)
        val t = (System.currentTimeMillis() / 90L).toFloat()
        val rows = floatArrayOf(0.14f, 0.34f, 0.58f, 0.82f)
        for (i in rows.indices) {
            val speed = 0.35f + i * 0.12f
            val span = w + 520f
            var x = (t * speed + i * 340f) % span - 260f
            val y = h * rows[i]
            paint.alpha = 120 - i * 14
            canvas.drawOval(x, y, x + 340f, y + 105f, paint)
            canvas.drawOval(x + 90f, y - 42f, x + 300f, y + 70f, paint)
            x += span * 0.55f
            if (x > w) x -= span
            canvas.drawOval(x, y + 30f, x + 280f, y + 120f, paint)
        }
        paint.maskFilter = null
        paint.alpha = 255
    }
}
