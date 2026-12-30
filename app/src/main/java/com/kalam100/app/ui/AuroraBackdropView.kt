package com.kalam100.app.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ultra-calm, battery-friendly ambient aurora glow behind the hero area.
 * Gently drifts with progress and active Appearance theme; completely pauses
 * off-screen and stays static when reduced-motion is enabled.
 */
class AuroraBackdropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var progress = 0f
    private var driftPhase = 0f
    private var animator: ValueAnimator? = null
    private val paint1 = Paint(Paint.ANTI_ALIAS_FLAG)
    private val paint2 = Paint(Paint.ANTI_ALIAS_FLAG)

    fun setProgress(fraction: Float) {
        progress = fraction.coerceIn(0f, 1f)
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startIfAllowed()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) startIfAllowed() else stop()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    private fun startIfAllowed() {
        if (!ValueAnimator.areAnimatorsEnabled() || animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
            duration = 14000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                driftPhase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stop() {
        animator?.cancel()
        animator = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val dark = KalamColors.isDark(context)
        val accent = KalamColors.positive(context)
        val tick = KalamColors.tickFill(context)

        val motion = ValueAnimator.areAnimatorsEnabled()
        val dx = if (motion) sin(driftPhase.toDouble()).toFloat() * w * 0.08f else 0f
        val dy = if (motion) cos(driftPhase.toDouble()).toFloat() * h * 0.04f else 0f

        val alpha1 = if (dark) (30 + (progress * 18).toInt()) else (22 + (progress * 14).toInt())
        val alpha2 = if (dark) (24 + (progress * 20).toInt()) else (16 + (progress * 16).toInt())

        val c1 = Color.argb(alpha1, Color.red(accent), Color.green(accent), Color.blue(accent))
        val c2 = Color.argb(alpha2, Color.red(tick), Color.green(tick), Color.blue(tick))

        val r1 = w * 0.72f
        val cx1 = w * 0.18f + dx
        val cy1 = h * 0.10f + dy
        paint1.shader = RadialGradient(cx1, cy1, r1, c1, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx1, cy1, r1, paint1)

        val r2 = w * 0.65f
        val cx2 = w * 0.85f - dx * 0.8f
        val cy2 = h * 0.22f - dy
        paint2.shader = RadialGradient(cx2, cy2, r2, c2, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx2, cy2, r2, paint2)
    }
}
