package com.kalam100.app.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.min

/**
 * Minimal Material 3 Expressive circular progress ring displaying % saved.
 * Respects system reduced-motion settings.
 */
class ProgressRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private var displayed = 0f
    private var animator: ValueAnimator? = null
    private val arcRect = RectF()

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    fun setProgress(fraction: Float, animate: Boolean = true) {
        val target = fraction.coerceIn(0f, 1f)
        animator?.cancel()
        val motionAllowed = animate && ValueAnimator.areAnimatorsEnabled()
        if (!motionAllowed) {
            displayed = target
            invalidate()
            return
        }
        val start = displayed
        animator = ValueAnimator.ofFloat(start, target).apply {
            duration = 380L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                displayed = (it.animatedValue as Float).coerceIn(0f, 1f)
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width, height).toFloat()
        if (size <= 0f) return
        val stroke = (size * 0.105f).coerceIn(4.2f * density, 7f * density)
        val pad = stroke / 2f + 2f * density
        val left = (width - size) / 2f + pad
        val top = (height - size) / 2f + pad
        val right = (width + size) / 2f - pad
        val bottom = (height + size) / 2f - pad
        arcRect.set(left, top, right, bottom)

        trackPaint.color = KalamColors.outlineVariant(context)
        trackPaint.strokeWidth = stroke
        progressPaint.color = KalamColors.positive(context)
        progressPaint.strokeWidth = stroke
        textPaint.color = KalamColors.onSurface(context)

        canvas.drawArc(arcRect, 0f, 360f, false, trackPaint)
        if (displayed > 0.002f) {
            canvas.drawArc(arcRect, -90f, displayed * 360f, false, progressPaint)
        }

        val pctInt = (displayed * 100f).toInt().coerceIn(0, 100)
        textPaint.textSize = (size * 0.25f).coerceIn(10f * density, 16f * density)
        val baseline = height / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText("$pctInt%", width / 2f, baseline, textPaint)
    }
}
