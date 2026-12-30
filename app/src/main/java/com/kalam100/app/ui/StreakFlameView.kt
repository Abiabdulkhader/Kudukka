package com.kalam100.app.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Minimal geometric streak flame that scales and brightens as the user's
 * current streak grows (0 = calm ember, 1-2 = small, 3-6 = medium, 7+ = full glow).
 */
class StreakFlameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var streakDays = 0
    private var pulsePhase = 0f
    private var animator: ValueAnimator? = null
    private val outerPath = Path()
    private val innerPath = Path()
    private val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    fun setStreak(days: Int) {
        streakDays = days.coerceAtLeast(0)
        if (streakDays > 0) startIfAllowed() else stop()
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (streakDays > 0) startIfAllowed()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    private fun startIfAllowed() {
        if (!ValueAnimator.areAnimatorsEnabled() || animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
            duration = 1700L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                pulsePhase = it.animatedValue as Float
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
        val size = min(width, height).toFloat()
        if (size <= 0f) return
        val cx = width / 2f
        val cy = height / 2f

        val growth = when {
            streakDays >= 7 -> 1.0f
            streakDays >= 3 -> 0.86f
            streakDays >= 1 -> 0.72f
            else -> 0.56f
        }
        val sway = if (streakDays > 0 && ValueAnimator.areAnimatorsEnabled()) {
            sin(pulsePhase.toDouble()).toFloat() * 0.06f
        } else 0f

        val s = size * 0.44f * growth * (1f + sway)
        val bottom = cy + s * 0.92f
        val top = cy - s * 1.05f

        outerPath.reset()
        outerPath.moveTo(cx, bottom)
        outerPath.cubicTo(cx - s * 0.95f, cy + s * 0.65f, cx - s * 0.82f, cy - s * 0.25f, cx, top)
        outerPath.cubicTo(cx + s * 0.82f, cy - s * 0.25f, cx + s * 0.95f, cy + s * 0.65f, cx, bottom)
        outerPath.close()

        if (streakDays == 0) {
            outerPaint.shader = null
            outerPaint.color = KalamColors.outlineVariant(context)
            canvas.drawPath(outerPath, outerPaint)
            return
        }

        val topColor = if (streakDays >= 7) Color.parseColor("#FB923C") else Color.parseColor("#F59E0B")
        val baseColor = if (streakDays >= 7) Color.parseColor("#EA580C") else Color.parseColor("#D97706")
        outerPaint.shader = LinearGradient(cx, top, cx, bottom, topColor, baseColor, Shader.TileMode.CLAMP)
        canvas.drawPath(outerPath, outerPaint)
        outerPaint.shader = null

        val is_ = s * 0.46f
        innerPath.reset()
        innerPath.moveTo(cx, bottom - s * 0.14f)
        innerPath.cubicTo(cx - is_ * 0.9f, cy + s * 0.45f, cx - is_ * 0.6f, cy - s * 0.05f, cx, cy - is_ * 0.65f)
        innerPath.cubicTo(cx + is_ * 0.6f, cy - s * 0.05f, cx + is_ * 0.9f, cy + s * 0.45f, cx, bottom - s * 0.14f)
        innerPath.close()
        innerPaint.color = Color.parseColor("#FEF08A")
        canvas.drawPath(innerPath, innerPaint)
    }
}
