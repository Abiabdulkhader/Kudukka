package com.kalam100.app.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Living animated savings pot (കുടുക്ക) vessel that fills smoothly with a wavy
 * always-green liquid level matching % saved. Features gentle idle breathing,
 * milestone celebration morph, and full reduced-motion compliance.
 */
class KudukkaPotView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private var displayedProgress = 0f
    private var targetProgress = 0f
    private var wavePhase = 0f
    private var breathPhase = 0f
    private var celebrationScale = 1f

    private var fillAnimator: ValueAnimator? = null
    private var idleAnimator: ValueAnimator? = null
    private var celebrateAnimator: ValueAnimator? = null

    private val potPath = Path()
    private val neckPath = Path()
    private val liquidPath = Path()
    private val rimRect = RectF()

    private val potBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val potStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val liquidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val liquidBackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val shinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    fun setProgress(fraction: Float, animate: Boolean = true) {
        val clamped = fraction.coerceIn(0f, 1f)
        targetProgress = clamped
        fillAnimator?.cancel()
        if (!animate || !ValueAnimator.areAnimatorsEnabled()) {
            displayedProgress = clamped
            invalidate()
            return
        }
        val start = displayedProgress
        fillAnimator = ValueAnimator.ofFloat(start, clamped).apply {
            duration = 520L
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener {
                displayedProgress = (it.animatedValue as Float).coerceIn(0f, 1f)
                invalidate()
            }
            start()
        }
    }

    fun celebrateMilestone() {
        if (!ValueAnimator.areAnimatorsEnabled()) return
        celebrateAnimator?.cancel()
        celebrateAnimator = ValueAnimator.ofFloat(1.18f, 1f).apply {
            duration = 460L
            interpolator = OvershootInterpolator(2.6f)
            addUpdateListener {
                celebrationScale = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startIdleIfAllowed()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) startIdleIfAllowed() else stopIdle()
    }

    override fun onDetachedFromWindow() {
        stopIdle()
        fillAnimator?.cancel()
        celebrateAnimator?.cancel()
        super.onDetachedFromWindow()
    }

    private fun startIdleIfAllowed() {
        if (!ValueAnimator.areAnimatorsEnabled() || idleAnimator?.isRunning == true) return
        idleAnimator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
            duration = 2800L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                val v = it.animatedValue as Float
                wavePhase = v * 2f
                breathPhase = v
                invalidate()
            }
            start()
        }
    }

    private fun stopIdle() {
        idleAnimator?.cancel()
        idleAnimator = null
    }

    var showCenterPercent: Boolean = true
    var accentOverride: String? = null
    var floatingHero: Boolean = false

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val size = min(w, h)
        if (size <= 4f) return

        val motion = ValueAnimator.areAnimatorsEnabled()
        val ampPx = if (floatingHero) 3.6f * density else 1.4f * density
        val bobY = if (motion) sin(breathPhase.toDouble()).toFloat() * ampPx else 0f
        val scaleBreath = if (motion) 1f + sin(breathPhase.toDouble()).toFloat() * (if (floatingHero) 0.022f else 0.015f) else 1f
        val finalScale = scaleBreath * celebrationScale

        val pal = KalamColors.colorsFor(context, accentOverride)
        val tickFill = KalamColors.tickFill(context)
        val tickBright = KalamColors.tickBright(context)
        val onTick = KalamColors.onTick(context)
        val dark = KalamColors.isDark(context)

        val cx = w / 2f
        val cy = h / 2f - (if (floatingHero) size * 0.03f else 0f)
        val fillFrac = displayedProgress.coerceIn(0f, 1f)

        // Soft floating ground shadow & milestone glow halo for Home hero pot
        if (floatingHero) {
            val shadowScale = (1f - (bobY / (16f * density))).coerceIn(0.84f, 1.12f)
            val shadowAlpha = if (dark) 90 else 38
            shadowPaint.color = Color.argb(shadowAlpha, 0, 0, 0)
            val shW = size * 0.28f * shadowScale
            val shH = size * 0.048f * shadowScale
            val shY = cy + size * 0.48f
            canvas.drawOval(cx - shW, shY - shH, cx + shW, shY + shH, shadowPaint)

            val glowColor = if (fillFrac >= 0.25f) tickFill else pal.accent
            val glowAlpha = if (fillFrac >= 0.99f) 76 else if (fillFrac >= 0.25f) 52 else 34
            glowPaint.shader = android.graphics.RadialGradient(
                cx, cy + size * 0.06f, size * 0.48f,
                Color.argb(glowAlpha, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy + size * 0.06f, size * 0.48f, glowPaint)
            glowPaint.shader = null
        }

        canvas.save()
        canvas.translate(0f, bobY)
        canvas.scale(finalScale, finalScale, cx, cy)

        // Classic rounded clay pot (കുടുക്ക) proportions
        val potW = size * 0.78f
        val potTop = cy - size * 0.24f
        val potBottom = cy + size * 0.42f
        val bodyH = potBottom - potTop
        val halfW = potW / 2f
        val neckHalfW = potW * 0.28f
        val rimTop = cy - size * 0.40f
        val rimH = size * 0.11f

        potPath.reset()
        potPath.moveTo(cx - neckHalfW, potTop + bodyH * 0.02f)
        potPath.cubicTo(
            cx - halfW * 1.06f, potTop + bodyH * 0.16f,
            cx - halfW * 1.06f, potBottom - bodyH * 0.14f,
            cx - potW * 0.26f, potBottom
        )
        potPath.quadTo(cx, potBottom + bodyH * 0.06f, cx + potW * 0.26f, potBottom)
        potPath.cubicTo(
            cx + halfW * 1.06f, potBottom - bodyH * 0.14f,
            cx + halfW * 1.06f, potTop + bodyH * 0.16f,
            cx + neckHalfW, potTop + bodyH * 0.02f
        )
        potPath.close()

        // Pot neck silhouette
        neckPath.reset()
        neckPath.moveTo(cx - neckHalfW * 1.06f, rimTop + rimH * 0.7f)
        neckPath.lineTo(cx - neckHalfW * 0.94f, potTop + bodyH * 0.04f)
        neckPath.lineTo(cx + neckHalfW * 0.94f, potTop + bodyH * 0.04f)
        neckPath.lineTo(cx + neckHalfW * 1.06f, rimTop + rimH * 0.7f)
        neckPath.close()

        // Subtle empty vessel background
        potBodyPaint.color = pal.containerHigh
        canvas.drawPath(neckPath, potBodyPaint)
        canvas.drawPath(potPath, potBodyPaint)

        // Clipped wavy liquid fill (always green!)
        if (fillFrac > 0.004f) {
            val fillBottom = potBottom + bodyH * 0.04f
            val fillTop = potTop + (bodyH * (1f - fillFrac))
            val waveAmp = if (motion && fillFrac in 0.02f..0.96f) size * 0.045f else 0f

            canvas.save()
            canvas.clipPath(potPath)

            // Back wave (lighter green depth)
            liquidPath.reset()
            val startX = cx - halfW * 1.15f
            val endX = cx + halfW * 1.15f
            val step = (endX - startX) / 22f
            liquidPath.moveTo(startX, fillBottom)
            var x = startX
            while (x <= endX + 0.5f) {
                val nx = (x - startX) / (endX - startX)
                val y = fillTop + sin(nx * 2.0 * PI + wavePhase + 1.3).toFloat() * waveAmp * 0.9f
                liquidPath.lineTo(x, y)
                x += step
            }
            liquidPath.lineTo(endX, fillBottom)
            liquidPath.close()
            liquidBackPaint.color = Color.argb(
                if (dark) 115 else 130,
                Color.red(tickBright),
                Color.green(tickBright),
                Color.blue(tickBright)
            )
            canvas.drawPath(liquidPath, liquidBackPaint)

            // Front main wave
            liquidPath.reset()
            liquidPath.moveTo(startX, fillBottom)
            x = startX
            while (x <= endX + 0.5f) {
                val nx = (x - startX) / (endX - startX)
                val y = fillTop + sin(nx * 2.0 * PI - wavePhase).toFloat() * waveAmp
                liquidPath.lineTo(x, y)
                x += step
            }
            liquidPath.lineTo(endX, fillBottom)
            liquidPath.close()
            liquidPaint.shader = LinearGradient(
                cx, fillTop, cx, fillBottom,
                tickBright, tickFill, Shader.TileMode.CLAMP
            )
            canvas.drawPath(liquidPath, liquidPaint)
            liquidPaint.shader = null

            canvas.restore()
        }

        // Flared pot rim
        rimRect.set(cx - neckHalfW * 1.24f, rimTop, cx + neckHalfW * 1.24f, rimTop + rimH)
        rimPaint.color = if (fillFrac >= 0.995f) tickFill else pal.outlineVariant
        canvas.drawRoundRect(rimRect, rimH / 2f, rimH / 2f, rimPaint)

        // Subtle crisp vessel outline
        potStrokePaint.strokeWidth = 2.0f * density
        potStrokePaint.color = if (fillFrac >= 0.995f) KalamColors.tickRim(context) else pal.outlineVariant
        canvas.drawPath(potPath, potStrokePaint)

        // Subtle specular glass/clay sheen on left shoulder
        shinePaint.strokeWidth = 2.1f * density
        shinePaint.color = Color.argb(if (dark) 62 else 110, 255, 255, 255)
        canvas.drawLine(
            cx - halfW * 0.56f, potTop + bodyH * 0.28f,
            cx - halfW * 0.56f, potTop + bodyH * 0.54f,
            shinePaint
        )

        // Clear centered percentage numeral inside the pot
        if (showCenterPercent) {
            val pctInt = (fillFrac * 100f).toInt().coerceIn(0, 100)
            val pctY = potTop + bodyH * 0.53f
            pctPaint.textSize = if (floatingHero) {
                (size * 0.21f).coerceIn(18f * density, 34f * density)
            } else {
                (size * 0.22f).coerceIn(11f * density, 18f * density)
            }
            pctPaint.color = if (fillFrac >= 0.52f) onTick else pal.onSurface
            val baseline = pctY - (pctPaint.descent() + pctPaint.ascent()) / 2f
            canvas.drawText("$pctInt%", cx, baseline, pctPaint)
        }

        canvas.restore()
    }
}
