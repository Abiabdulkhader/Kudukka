package com.kalam100.app.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.math.PI
import kotlin.math.sin

/**
 * Clean Material 3 Expressive wavy progress bar respecting Dynamic Color,
 * Light/Dark themes, and reduced-motion accessibility settings.
 */
class WavyProgressView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private var displayedProgress = 0f
    private var wavePhase = 0f

    private var waveAnimator: ValueAnimator? = null
    private var progressAnimator: ValueAnimator? = null

    private val wavePath = Path()
    private val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    fun setProgress(fraction: Float, animate: Boolean = true) {
        val clamped = fraction.coerceIn(0f, 1f)
        progressAnimator?.cancel()
        if (!animate || !ValueAnimator.areAnimatorsEnabled()) {
            displayedProgress = clamped
            invalidate()
            return
        }
        val start = displayedProgress
        progressAnimator = ValueAnimator.ofFloat(start, clamped).apply {
            duration = 380L
            interpolator = OvershootInterpolator(1.05f)
            addUpdateListener {
                displayedProgress = (it.animatedValue as Float).coerceIn(0f, 1f)
                invalidate()
            }
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!ValueAnimator.areAnimatorsEnabled()) return
        waveAnimator?.cancel()
        waveAnimator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
            duration = 1900L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                wavePhase = it.animatedValue as Float
                if (displayedProgress > 0.005f && displayedProgress < 0.995f) {
                    invalidate()
                }
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        waveAnimator?.cancel()
        progressAnimator?.cancel()
        waveAnimator = null
        progressAnimator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val stroke = 5.0f * density
        val maxAmp = if (ValueAnimator.areAnimatorsEnabled()) 2.6f * density else 0f
        val gap = 7f * density
        val pad = stroke / 2f + 1f * density

        val cy = height / 2f
        val startX = pad
        val endX = (width - pad).coerceAtLeast(startX + 1f)
        val totalLen = endX - startX

        activePaint.color = KalamColors.positive(context)
        activePaint.strokeWidth = stroke
        trackPaint.color = KalamColors.outlineVariant(context)
        trackPaint.strokeWidth = stroke
        dotPaint.color = KalamColors.positive(context)

        val activeEnd = startX + totalLen * displayedProgress
        val ampFactor = when {
            displayedProgress <= 0.02f -> 0f
            displayedProgress >= 0.97f -> ((1f - displayedProgress) / 0.03f).coerceIn(0f, 1f)
            else -> 1f
        }
        val amp = maxAmp * ampFactor
        val wavelength = 28f * density

        val trackStart = if (displayedProgress > 0.005f) activeEnd + gap else startX
        if (trackStart < endX - stroke * 0.5f) {
            canvas.drawLine(trackStart, cy, endX - stroke * 0.5f, cy, trackPaint)
            canvas.drawCircle(endX - stroke * 0.45f, cy, stroke * 0.46f, dotPaint)
        }

        if (displayedProgress > 0.005f) {
            if (amp <= 0.1f) {
                canvas.drawLine(startX, cy, activeEnd, cy, activePaint)
            } else {
                wavePath.reset()
                val step = 2.5f * density
                var x = startX
                var first = true
                while (x < activeEnd) {
                    val y = cy + amp * sin(((x - startX) / wavelength) * (2.0 * PI) - wavePhase).toFloat()
                    if (first) {
                        wavePath.moveTo(x, y)
                        first = false
                    } else {
                        wavePath.lineTo(x, y)
                    }
                    x += step
                }
                val finalY = cy + amp * sin(((activeEnd - startX) / wavelength) * (2.0 * PI) - wavePhase).toFloat()
                if (first) wavePath.moveTo(startX, finalY) else wavePath.lineTo(activeEnd, finalY)
                canvas.drawPath(wavePath, activePaint)
            }
        }
    }
}
