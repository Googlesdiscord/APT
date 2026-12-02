package com.better.lock

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import kotlin.math.max

/** Soft, moving refraction lights used behind the lock keypad in Liquid Glass mode. */
class GlassAmbientView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var accentColor: Int = Color.rgb(20, 155, 184)
    private var phase = 0f
    private var animator: ValueAnimator? = null

    fun start(accent: Int) {
        accentColor = accent
        visibility = VISIBLE
        if (animator?.isStarted == true) return
        animator = ValueAnimator.ofFloat(-1f, 1f).apply {
            duration = 14_000L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun stop() {
        animator?.cancel()
        animator = null
        visibility = GONE
        paint.shader = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val radius = max(w, h) * .46f
        drawBlob(canvas, w * (.20f + .045f * phase), h * (.16f - .025f * phase), radius, Color.rgb(13, 122, 148), .55f)
        drawBlob(canvas, w * (.79f - .055f * phase), h * (.72f + .035f * phase), radius * 1.08f, blend(Color.rgb(20, 155, 184), accentColor, .38f), .52f)
        drawBlob(canvas, w * (.47f + .035f * phase), h * (.48f + .03f * phase), radius * .78f, blend(Color.rgb(11, 82, 99), accentColor, .24f), .38f)
        // Fine highlight gives the moving light a glassy edge without adding a hard shape.
        drawBlob(canvas, w * (.50f + .07f * phase), h * (.32f - .035f * phase), radius * .52f, Color.rgb(106, 225, 244), .12f)
    }

    private fun drawBlob(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int, strength: Float) {
        val center = Color.argb((strength * 255).toInt(), Color.red(color), Color.green(color), Color.blue(color))
        val mid = Color.argb((strength * .42f * 255).toInt(), Color.red(color), Color.green(color), Color.blue(color))
        paint.shader = RadialGradient(
            x, y, radius,
            intArrayOf(center, mid, Color.TRANSPARENT),
            floatArrayOf(0f, .48f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, radius, paint)
    }

    private fun blend(from: Int, to: Int, amount: Float): Int = Color.rgb(
        (Color.red(from) + (Color.red(to) - Color.red(from)) * amount).toInt(),
        (Color.green(from) + (Color.green(to) - Color.green(from)) * amount).toInt(),
        (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * amount).toInt()
    )
}
