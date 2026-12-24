package com.allinonea2z.launcher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View

/**
 * Premium aurora wallpaper, drawn in-app. Four colourways:
 * ০ বেগুনি, ১ নীল, ২ সবুজ, ৩ কালো-সোনালি. No images, no fake content.
 */
class WallpaperView(ctx: Context) : View(ctx) {
    var variant: Int = 0
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private class Colourway(val base: IntArray, val blobs: IntArray)

    private fun colourway(): Colourway {
        val v = ((variant % 4) + 4) % 4
        return arrayOf(
            // বেগুনি
            Colourway(
                intArrayOf(0xFF0A0A2E.toInt(), 0xFF2A1A6B.toInt(), 0xFF6B1A5E.toInt()),
                intArrayOf(
                    0xFFFF5A8A.toInt(), 0xFF4B6BFF.toInt(), 0xFFB45CFF.toInt(),
                    0xFF8A3DFF.toInt(), 0xFF0EA5C6.toInt(), 0xFFFF8A3D.toInt()
                )
            ),
            // নীল
            Colourway(
                intArrayOf(0xFF02101F.toInt(), 0xFF0A2A5E.toInt(), 0xFF064E5E.toInt()),
                intArrayOf(
                    0xFF2E7CF6.toInt(), 0xFF0EA5C6.toInt(), 0xFF3ECF8E.toInt(),
                    0xFF4B6BFF.toInt(), 0xFF7CC4FF.toInt(), 0xFFB45CFF.toInt()
                )
            ),
            // সবুজ
            Colourway(
                intArrayOf(0xFF04140C.toInt(), 0xFF0D3325.toInt(), 0xFF0E4E5E.toInt()),
                intArrayOf(
                    0xFF3ECF8E.toInt(), 0xFF0FA3A3.toInt(), 0xFF7CE8A8.toInt(),
                    0xFF2ECC71.toInt(), 0xFF0EA5C6.toInt(), 0xFFFFC24B.toInt()
                )
            ),
            // কালো-সোনালি
            Colourway(
                intArrayOf(0xFF0A0906.toInt(), 0xFF241A08.toInt(), 0xFF3A2A0A.toInt()),
                intArrayOf(
                    0xFFFFC24B.toInt(), 0xFFFF8A3D.toInt(), 0xFFE8B84B.toInt(),
                    0xFFB8860B.toInt(), 0xFFFFE29A.toInt(), 0xFF8A5A2E.toInt()
                )
            )
        )[v]
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val c = colourway()
        paint.maskFilter = null
        paint.shader = LinearGradient(0f, 0f, w * 0.4f, h, c.base, null, Shader.TileMode.CLAMP)
        paint.alpha = 255
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // Layered aurora blobs over a darker top.
        blob(canvas, w * 0.88f, h * 0.06f, w * 0.72f, c.blobs[0], 150)
        blob(canvas, w * 0.08f, h * 0.22f, w * 0.78f, c.blobs[1], 150)
        blob(canvas, w * 0.55f, h * 0.42f, w * 0.62f, c.blobs[2], 110)
        blob(canvas, w * 0.82f, h * 0.68f, w * 0.85f, c.blobs[3], 140)
        blob(canvas, w * 0.12f, h * 0.82f, w * 0.72f, c.blobs[4], 120)
        blob(canvas, w * 0.62f, h * 1.02f, w * 0.66f, c.blobs[5], 80)

        // Darken the very top so the status bar reads cleanly.
        paint.shader = LinearGradient(
            0f, 0f, 0f, h * 0.20f,
            intArrayOf(0x8C05051A.toInt(), 0x0005051A),
            null, Shader.TileMode.CLAMP
        )
        paint.alpha = 255
        canvas.drawRect(0f, 0f, w, h * 0.20f, paint)
        paint.shader = null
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
}
