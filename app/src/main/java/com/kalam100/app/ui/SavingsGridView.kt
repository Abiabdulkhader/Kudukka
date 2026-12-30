package com.kalam100.app.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityEvent
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.customview.widget.ExploreByTouchHelper
import com.kalam100.app.R
import com.kalam100.app.data.AppSettings
import com.kalam100.app.data.GoalBoard
import com.kalam100.app.data.MoneyFormatter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pixel-inspired Material 3 Expressive grid with full tactile motion:
 * - Uniform calm neutral tonal color for ALL unticked boxes.
 * - Positive green pill/circle morph for ticked boxes (WCAG AA contrast in light & dark).
 * - Underdamped elastic spring overshoot + neighbor ripple wave pushing nearby boxes outward.
 * - Glowing halo ring + 8-spark burst on every tick, confetti at 25/50/75/100 milestones.
 * - Full TalkBack ExploreByTouchHelper & automatic reduced-motion respect.
 */
class SavingsGridView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onCellTapListener: ((index: Int) -> Unit)? = null
    var onCellLongPressListener: ((index: Int) -> Unit)? = null

    private var goal: GoalBoard = GoalBoard()
    private var settings: AppSettings = AppSettings()
    private var spotlightCompleted: Boolean = false

    private val density = resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
    private val handler = Handler(Looper.getMainLooper())

    private val tickProgress = mutableMapOf<Int, Float>()
    private val scaleAnim = mutableMapOf<Int, Float>()
    private val offsetX = mutableMapOf<Int, Float>()
    private val offsetY = mutableMapOf<Int, Float>()
    private val animators = mutableMapOf<Int, ValueAnimator>()

    // Sympathetic neighbor ripple wave state
    private var rippleOriginCol = -1
    private var rippleOriginRow = -1
    private var rippleProgress = 1f
    private var rippleAnimator: ValueAnimator? = null

    private var gridLeft = 0f
    private var gridTop = 0f
    private var cellWidth = 0f
    private var cellHeight = 0f
    private var gap = 4.0f * density
    private val tileRect = RectF()
    private val checkPath = Path()

    private var pressedIndex = -1
    private var pressScale = 1f
    private var pressAnimator: ValueAnimator? = null
    private var downX = 0f
    private var downY = 0f
    private var longPressTriggered = false
    private val longPressRunnable = Runnable {
        if (pressedIndex != -1) {
            longPressTriggered = true
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            val idx = pressedIndex
            animatePress(1f)
            pressedIndex = -1
            invalidate()
            onCellLongPressListener?.invoke(idx)
        }
    }

    private data class Particle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var size: Float,
        var color: Int,
        var alpha: Float,
        var gravity: Float,
        var life: Float,
        var maxLife: Float
    )

    private val particles = mutableListOf<Particle>()
    private var particleAnimator: ValueAnimator? = null

    private val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.2f * density
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.1f * density
    }
    private val pressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * density
    }
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val noteDotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val touchHelper = object : ExploreByTouchHelper(this) {
        override fun getVirtualViewAt(x: Float, y: Float): Int {
            val cell = findCellAt(x, y)
            return if (cell != -1) cell else INVALID_ID
        }

        override fun getVisibleVirtualViews(virtualViewIds: MutableList<Int>) {
            for (i in 1..goal.boxCount) virtualViewIds.add(i)
        }

        override fun onPopulateNodeForVirtualView(virtualViewId: Int, node: AccessibilityNodeInfoCompat) {
            if (virtualViewId !in 1..goal.boxCount) {
                node.contentDescription = ""
                node.setBoundsInParent(Rect(0, 0, 1, 1))
                return
            }
            val amountStr = MoneyFormatter.format(
                goal.amountFor(virtualViewId),
                settings.currencySymbol,
                settings.currencyCode
            )
            val ticked = goal.isTicked(virtualViewId)
            node.contentDescription = when {
                ticked -> context.getString(R.string.a11y_box_ticked, amountStr)
                virtualViewId in suggestedPairIndices -> context.getString(R.string.a11y_box_pair_suggested, amountStr)
                else -> context.getString(R.string.a11y_box_not_ticked, amountStr)
            }
            node.className = "android.widget.Button"
            node.isCheckable = true
            node.isChecked = ticked
            node.isClickable = true
            node.isLongClickable = true
            node.addAction(AccessibilityNodeInfoCompat.ACTION_CLICK)
            node.addAction(AccessibilityNodeInfoCompat.ACTION_LONG_CLICK)
            node.setBoundsInParent(boundsForCell(virtualViewId))
        }

        override fun onPerformActionForVirtualView(virtualViewId: Int, action: Int, arguments: Bundle?): Boolean {
            if (virtualViewId !in 1..goal.boxCount) return false
            return when (action) {
                AccessibilityNodeInfoCompat.ACTION_CLICK -> {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onCellTapListener?.invoke(virtualViewId)
                    sendEventForVirtualView(virtualViewId, AccessibilityEvent.TYPE_VIEW_CLICKED)
                    invalidateVirtualView(virtualViewId)
                    true
                }
                AccessibilityNodeInfoCompat.ACTION_LONG_CLICK -> {
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    onCellLongPressListener?.invoke(virtualViewId)
                    true
                }
                else -> false
            }
        }
    }

    private var suggestedPairIndices: Set<Int> = emptySet()
    private var pairPulsePhase = 0f
    private var pairPulseAnimator: ValueAnimator? = null
    private var tickGlowPhase = 0f
    private var tickGlowAnimator: ValueAnimator? = null
    private val glowBurst = mutableMapOf<Int, Float>()
    private val glowBurstAnimators = mutableMapOf<Int, ValueAnimator>()
    private val glowFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val glowRect = RectF()
    private val pairHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.0f * density
    }

    init {
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        ViewCompat.setAccessibilityDelegate(this, touchHelper)
    }

    fun setSpotlightCompleted(enabled: Boolean) {
        if (spotlightCompleted != enabled) {
            spotlightCompleted = enabled
            invalidate()
        }
    }

    fun setSuggestedPair(indices: List<Int>) {
        val next = indices.filter { it in 1..goal.boxCount }.toSet()
        if (suggestedPairIndices != next) {
            suggestedPairIndices = next
            touchHelper.invalidateRoot()
            if (next.isNotEmpty()) startPairPulseIfAllowed() else stopPairPulse()
            invalidate()
        }
    }

    fun triggerPairAnimation(indices: List<Int>) {
        if (!ValueAnimator.areAnimatorsEnabled()) return
        indices.forEach { idx ->
            if (idx in 1..goal.boxCount) {
                animateCellMorph(idx, if (goal.isTicked(idx)) 1f else 0f)
                triggerNeighborWave(idx)
                if (goal.isTicked(idx)) {
                    spawnTileSparks(idx)
                    animateGlowBurst(idx)
                }
            }
        }
        startTickGlowIfAllowed()
    }

    private fun startTickGlowIfAllowed() {
        if (!ValueAnimator.areAnimatorsEnabled() || goal.checkedCount() == 0 || tickGlowAnimator?.isRunning == true) return
        tickGlowAnimator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
            duration = 2600L
            repeatCount = ValueAnimator.INFINITE
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener {
                tickGlowPhase = it.animatedValue as Float
                if (goal.checkedCount() > 0) invalidate()
            }
            start()
        }
    }

    private fun stopTickGlow() {
        tickGlowAnimator?.cancel()
        tickGlowAnimator = null
    }

    private fun animateGlowBurst(index: Int) {
        glowBurstAnimators[index]?.cancel()
        if (!ValueAnimator.areAnimatorsEnabled()) return
        glowBurst[index] = 1f
        val va = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 900L
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { anim ->
                val v = anim.animatedValue as Float
                if (v <= 0.01f) glowBurst.remove(index) else glowBurst[index] = v
                invalidate()
            }
            start()
        }
        glowBurstAnimators[index] = va
    }

    private fun startPairPulseIfAllowed() {
        if (!ValueAnimator.areAnimatorsEnabled() || suggestedPairIndices.isEmpty() || pairPulseAnimator?.isRunning == true) return
        pairPulseAnimator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
            duration = 2000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener {
                pairPulsePhase = it.animatedValue as Float
                if (suggestedPairIndices.isNotEmpty() && !spotlightCompleted) invalidate()
            }
            start()
        }
    }

    private fun stopPairPulse() {
        pairPulseAnimator?.cancel()
        pairPulseAnimator = null
    }

    fun setData(newGoal: GoalBoard, newSettings: AppSettings, animateIndex: Int = -1) {
        val prevCount = goal.checkedCount()
        val prevComplete = goal.isComplete()
        val sameGoal = goal.id == newGoal.id && goal.boxCount == newGoal.boxCount && goal.columns == newGoal.columns
        goal = newGoal
        settings = newSettings

        val reduceMotion = !ValueAnimator.areAnimatorsEnabled()

        if (sameGoal && animateIndex in 1..goal.boxCount && !reduceMotion) {
            val nowTicked = goal.isTicked(animateIndex)
            animateCellMorph(animateIndex, if (nowTicked) 1f else 0f)
            triggerNeighborWave(animateIndex)
            if (nowTicked) {
                spawnTileSparks(animateIndex)
                animateGlowBurst(animateIndex)
            }
            val newCount = goal.checkedCount()
            val hitMilestone = nowTicked && newCount > prevCount && isMilestone(newCount, goal.boxCount)
            if ((!prevComplete && goal.isComplete()) || hitMilestone) {
                triggerCelebration(isFull = goal.isComplete())
            }
            touchHelper.invalidateVirtualView(animateIndex)
        } else {
            animators.values.forEach { it.cancel() }
            animators.clear()
            glowBurstAnimators.values.forEach { it.cancel() }
            glowBurstAnimators.clear()
            glowBurst.clear()
            rippleAnimator?.cancel()
            tickProgress.clear()
            scaleAnim.clear()
            offsetX.clear()
            offsetY.clear()
            for (i in 1..goal.boxCount) {
                tickProgress[i] = if (goal.isTicked(i)) 1f else 0f
                scaleAnim[i] = 1f
                offsetX[i] = 0f
                offsetY[i] = 0f
            }
            if (sameGoal && animateIndex in 1..goal.boxCount) {
                val nowTicked = goal.isTicked(animateIndex)
                val newCount = goal.checkedCount()
                if (nowTicked && newCount > prevCount && isMilestone(newCount, goal.boxCount)) {
                    performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                }
                touchHelper.invalidateVirtualView(animateIndex)
            } else {
                touchHelper.invalidateRoot()
            }
        }

        if (goal.checkedCount() > 0 && visibility == VISIBLE) {
            startTickGlowIfAllowed()
        } else {
            stopTickGlow()
        }

        requestLayout()
        invalidate()
    }

    private fun isMilestone(count: Int, total: Int): Boolean {
        if (total <= 0) return false
        return if (total == 100) {
            count == 25 || count == 50 || count == 75 || count == 100
        } else {
            val q = (total / 4).coerceAtLeast(1)
            count == q || count == q * 2 || count == q * 3 || count == total
        }
    }

    private fun animateCellMorph(index: Int, target: Float) {
        animators[index]?.cancel()
        val start = tickProgress[index] ?: (1f - target)
        val va = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 430L
            addUpdateListener { anim ->
                val t = anim.animatedFraction
                // Expressive underdamped spring morph: lively overshoot & settle
                val spring = 1f - exp((-5.8f * t).toDouble()).toFloat() * cos((11.4f * t).toDouble()).toFloat()
                tickProgress[index] = (start + (target - start) * spring).coerceIn(0f, 1f)
                val bounce = 1f + 0.16f * exp((-6.0f * t).toDouble()).toFloat() * sin((13.5f * t).toDouble()).toFloat()
                scaleAnim[index] = bounce
                invalidate()
            }
        }
        animators[index] = va
        va.start()
    }

    private fun triggerNeighborWave(centerIndex: Int) {
        val cols = goal.columns.coerceAtLeast(1)
        rippleOriginRow = (centerIndex - 1) / cols
        rippleOriginCol = (centerIndex - 1) % cols
        rippleAnimator?.cancel()
        rippleProgress = 0f
        rippleAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 400L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                rippleProgress = anim.animatedFraction
                updateNeighborOffsets()
                invalidate()
            }
            start()
        }
    }

    private fun updateNeighborOffsets() {
        val cols = goal.columns.coerceAtLeast(1)
        val waveRadius = rippleProgress * 3.1f
        val pushAmp = (1f - rippleProgress) * 3.2f * density

        for (i in 1..goal.boxCount) {
            val r = (i - 1) / cols
            val c = (i - 1) % cols
            val dx = (c - rippleOriginCol).toFloat()
            val dy = (r - rippleOriginRow).toFloat()
            val dist = hypot(dx, dy)
            if (dist > 0.1f && dist < 3.0f) {
                val band = 1f - (abs(dist - waveRadius) / 1.15f).coerceIn(0f, 1f)
                val mag = band * pushAmp / (dist * 0.85f)
                offsetX[i] = (dx / dist) * mag
                offsetY[i] = (dy / dist) * mag
            } else {
                offsetX[i] = 0f
                offsetY[i] = 0f
            }
        }
    }

    private fun spawnTileSparks(index: Int) {
        computeGridMetrics(width, height)
        val rect = boundsForCell(index)
        val cx = rect.exactCenterX()
        val cy = rect.exactCenterY()
        val colors = intArrayOf(
            KalamColors.tickFill(context),
            KalamColors.tickBright(context),
            KalamColors.tickRim(context),
            KalamColors.onTick(context)
        )
        repeat(9) { k ->
            val angle = (2.0 * PI * k / 9.0) + (Random.nextDouble() - 0.5) * 0.35
            val speed = (1.6f + Random.nextFloat() * 2.2f) * density
            particles.add(
                Particle(
                    x = cx,
                    y = cy,
                    vx = (cos(angle) * speed).toFloat(),
                    vy = (sin(angle) * speed).toFloat(),
                    size = (3.2f + Random.nextFloat() * 2.1f) * density,
                    color = colors[k % colors.size],
                    alpha = 1f,
                    gravity = 0.035f * density,
                    life = 0f,
                    maxLife = 24f + Random.nextFloat() * 10f
                )
            )
        }
        ensureParticleLoop()
    }

    fun triggerCelebration(isFull: Boolean) {
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        if (!ValueAnimator.areAnimatorsEnabled()) return
        val w = width.toFloat().coerceAtLeast(300f)
        val colors = intArrayOf(
            KalamColors.tickFill(context),
            KalamColors.tickBright(context),
            KalamColors.tickRim(context),
            Color.WHITE
        )
        val count = if (isFull) 72 else 36
        repeat(count) {
            particles.add(
                Particle(
                    x = Random.nextFloat() * w,
                    y = -Random.nextFloat() * 100f,
                    vx = (Random.nextFloat() - 0.5f) * 3.8f * density,
                    vy = (2.4f + Random.nextFloat() * 4.4f) * density,
                    size = (4.2f + Random.nextFloat() * 4.6f) * density,
                    color = colors[Random.nextInt(colors.size)],
                    alpha = 1f,
                    gravity = 0.075f * density,
                    life = 0f,
                    maxLife = 100f + Random.nextFloat() * 38f
                )
            )
        }
        ensureParticleLoop()
    }

    private fun ensureParticleLoop() {
        if (particleAnimator?.isRunning == true) return
        particleAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2500L
            addUpdateListener {
                val iter = particles.iterator()
                while (iter.hasNext()) {
                    val p = iter.next()
                    p.x += p.vx
                    p.y += p.vy
                    p.vy += p.gravity
                    p.vx *= 0.985f
                    p.life += 1f
                    p.alpha = (1f - (p.life / p.maxLife)).coerceIn(0f, 1f)
                    if (p.life >= p.maxLife) iter.remove()
                }
                invalidate()
                if (particles.isEmpty()) cancel()
            }
            start()
        }
    }

    private fun animatePress(target: Float) {
        pressAnimator?.cancel()
        if (!ValueAnimator.areAnimatorsEnabled()) {
            pressScale = target
            invalidate()
            return
        }
        val start = pressScale
        pressAnimator = ValueAnimator.ofFloat(start, target).apply {
            duration = if (target < 1f) 85L else 220L
            interpolator = if (target < 1f) DecelerateInterpolator() else OvershootInterpolator(2.6f)
            addUpdateListener {
                pressScale = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec).coerceAtLeast(1)
        val hMode = MeasureSpec.getMode(heightMeasureSpec)
        val hSize = MeasureSpec.getSize(heightMeasureSpec)

        val cols = goal.columns.coerceAtLeast(1)
        val rows = goal.rowCount().coerceAtLeast(1)
        val availW = (w - paddingLeft - paddingRight).toFloat().coerceAtLeast(1f)
        val localGap = if (cols >= 10) 3.4f * density else 4.4f * density
        val maxCellW = (availW - localGap * (cols - 1)) / cols
        val desiredCellH = (maxCellW * 1.12f).coerceAtLeast(32f * density)
        val desiredTotalH = (rows * desiredCellH + (rows - 1) * localGap + paddingTop + paddingBottom).toInt()

        val finalH = when (hMode) {
            MeasureSpec.EXACTLY -> hSize
            MeasureSpec.AT_MOST -> desiredTotalH.coerceAtMost(hSize)
            else -> desiredTotalH
        }
        setMeasuredDimension(w, finalH)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeGridMetrics(w, h)
        touchHelper.invalidateRoot()
    }

    private fun computeGridMetrics(w: Int, h: Int) {
        val cols = goal.columns.coerceAtLeast(1)
        val rows = goal.rowCount().coerceAtLeast(1)
        val availW = (w - paddingLeft - paddingRight).toFloat().coerceAtLeast(1f)
        val availH = (h - paddingTop - paddingBottom).toFloat().coerceAtLeast(1f)

        gap = if (cols >= 10) 3.4f * density else 4.4f * density
        val maxCellW = (availW - gap * (cols - 1)) / cols
        val maxCellH = (availH - gap * (rows - 1)) / rows

        val targetAspect = 1.10f
        if (maxCellW * targetAspect <= maxCellH) {
            cellWidth = maxCellW
            cellHeight = min(maxCellW * 1.24f, maxCellH)
        } else {
            cellHeight = maxCellH
            cellWidth = min(maxCellH, maxCellW)
        }

        val totalW = cols * cellWidth + (cols - 1) * gap
        val totalH = rows * cellHeight + (rows - 1) * gap
        gridLeft = paddingLeft + (availW - totalW) / 2f
        gridTop = paddingTop + (availH - totalH) / 2f
    }

    private fun boundsForCell(index: Int): Rect {
        val cols = goal.columns.coerceAtLeast(1)
        val r = (index - 1) / cols
        val c = (index - 1) % cols
        val left = (gridLeft + c * (cellWidth + gap)).toInt()
        val top = (gridTop + r * (cellHeight + gap)).toInt()
        return Rect(left, top, (left + cellWidth).toInt(), (top + cellHeight).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        computeGridMetrics(width, height)

        val untickedFill = KalamColors.tileUnticked(context)
        val untickedStroke = KalamColors.tileUntickedStroke(context)
        val untickedText = KalamColors.tileUntickedText(context)
        // Ticked boxes match the active pot/app theme palette
        val positiveFill = KalamColors.tickFill(context)
        val positiveRim = KalamColors.tickRim(context)
        val onPositive = KalamColors.onTick(context)
        val noteDotColor = KalamColors.tickFill(context)
        val pairAccent = KalamColors.positive(context)
        val animEnabled = ValueAnimator.areAnimatorsEnabled()
        val pulseAlpha = if (animEnabled) {
            (115 + (sin(pairPulsePhase.toDouble()) * 90).toInt()).coerceIn(60, 225)
        } else 190
        // Slow subtle breathing wave for ticked boxes (0.0 .. 1.0); static 0.45 with reduced-motion
        val breathWave = if (animEnabled) {
            (0.5 + 0.5 * sin(tickGlowPhase.toDouble())).toFloat()
        } else 0.45f

        pressPaint.color = positiveFill
        ripplePaint.color = Color.argb(
            42,
            Color.red(positiveFill),
            Color.green(positiveFill),
            Color.blue(positiveFill)
        )

        val cols = goal.columns.coerceAtLeast(1)
        val untickedRadius = (cellWidth * 0.24f).coerceIn(5f * density, 12f * density)
        val tickedRadius = min(cellWidth, cellHeight) * 0.48f

        val maxLabel = goal.maxAmount().toString()
        val fontScale = resources.configuration.fontScale.coerceIn(0.9f, 1.35f)
        val untickedTextSize = fitTextSize(maxLabel, cellWidth * 0.78f, cellHeight * 0.42f * fontScale)

        for (i in 1..goal.boxCount) {
            val zeroIdx = i - 1
            val r = zeroIdx / cols
            val c = zeroIdx % cols

            val ox = offsetX[i] ?: 0f
            val oy = offsetY[i] ?: 0f
            val left = gridLeft + c * (cellWidth + gap) + ox
            val top = gridTop + r * (cellHeight + gap) + oy
            val isPressed = pressedIndex == i
            val baseScale = scaleAnim[i] ?: 1f
            val scale = if (isPressed) baseScale * pressScale else baseScale
            val progress = (tickProgress[i] ?: if (goal.isTicked(i)) 1f else 0f).coerceIn(0f, 1f)
            val dimAlpha = if (spotlightCompleted && progress < 0.5f) 0.25f else 1f

            val cx = left + cellWidth / 2f
            val cy = top + cellHeight / 2f
            val pressMorph = if (isPressed) 0.38f * min(cellWidth, cellHeight) else 0f
            val cornerRadius = (untickedRadius + (tickedRadius - untickedRadius) * progress).coerceAtLeast(pressMorph)

            canvas.save()
            if (scale != 1f) canvas.scale(scale, scale, cx, cy)

            tileRect.set(left, top, left + cellWidth, top + cellHeight)

            // Subtle breathing outer glow on ticked boxes + stronger burst on newly ticked box
            if (progress > 0.2f) {
                val burst = glowBurst[i] ?: 0f
                val expand = (1.6f + 1.8f * breathWave + 3.2f * burst) * density
                val glowAlpha = ((28 + 38 * breathWave + 64 * burst) * progress * dimAlpha).toInt().coerceIn(0, 140)
                glowRect.set(left - expand, top - expand, left + cellWidth + expand, top + cellHeight + expand)
                glowFillPaint.color = Color.argb(
                    glowAlpha,
                    Color.red(positiveRim),
                    Color.green(positiveRim),
                    Color.blue(positiveRim)
                )
                canvas.drawRoundRect(glowRect, cornerRadius + expand * 0.6f, cornerRadius + expand * 0.6f, glowFillPaint)

                haloPaint.color = Color.argb(
                    ((55 + 45 * breathWave + 85 * burst) * progress * dimAlpha).toInt().coerceIn(0, 195),
                    Color.red(positiveRim),
                    Color.green(positiveRim),
                    Color.blue(positiveRim)
                )
                canvas.drawRoundRect(tileRect, cornerRadius, cornerRadius, haloPaint)
            }

            tilePaint.color = withAlpha(lerpColor(untickedFill, positiveFill, progress), dimAlpha)
            canvas.drawRoundRect(tileRect, cornerRadius, cornerRadius, tilePaint)

            borderPaint.color = withAlpha(lerpColor(untickedStroke, positiveRim, progress), dimAlpha)
            canvas.drawRoundRect(tileRect, cornerRadius, cornerRadius, borderPaint)

            // Gentle pulsing ring highlighting this week's suggested pair
            if (progress < 0.2f && i in suggestedPairIndices && !spotlightCompleted) {
                pairHighlightPaint.color = Color.argb(
                    pulseAlpha,
                    Color.red(pairAccent),
                    Color.green(pairAccent),
                    Color.blue(pairAccent)
                )
                canvas.drawRoundRect(tileRect, cornerRadius, cornerRadius, pairHighlightPaint)
            }

            if (isPressed) {
                canvas.drawRoundRect(tileRect, cornerRadius, cornerRadius, ripplePaint)
                canvas.drawRoundRect(tileRect, cornerRadius, cornerRadius, pressPaint)
            }

            // Centered bold amount on BOTH unticked and ticked boxes (no checkmark)
            val label = goal.amountFor(i).toString()
            numberPaint.textSize = untickedTextSize
            numberPaint.color = withAlpha(lerpColor(untickedText, onPositive, progress), dimAlpha)
            val baseline = cy - (numberPaint.descent() + numberPaint.ascent()) / 2f
            canvas.drawText(label, cx, baseline, numberPaint)

            if (!goal.notes[i].isNullOrBlank()) {
                noteDotPaint.color = withAlpha(if (progress > 0.5f) onPositive else noteDotColor, dimAlpha)
                canvas.drawCircle(left + cellWidth * 0.78f, top + cellHeight * 0.20f, 2.0f * density, noteDotPaint)
            }

            canvas.restore()
        }

        if (particles.isNotEmpty()) {
            particles.forEach { p ->
                if (p.alpha > 0.02f) {
                    particlePaint.color = withAlpha(p.color, p.alpha)
                    canvas.drawCircle(p.x, p.y, p.size / 2f, particlePaint)
                }
            }
        }
    }

    private fun fitTextSize(sample: String, maxWidth: Float, maxHeight: Float): Float {
        var size = maxHeight
        numberPaint.textSize = size
        val measured = numberPaint.measureText(sample)
        if (measured > maxWidth && measured > 0f) {
            size *= (maxWidth / measured)
        }
        return size.coerceIn(7f * density, 18f * density)
    }

    private fun findCellAt(x: Float, y: Float): Int {
        val cols = goal.columns.coerceAtLeast(1)
        val dx = x - gridLeft
        val dy = y - gridTop
        if (dx < 0f || dy < 0f) return -1
        val strideX = cellWidth + gap
        val strideY = cellHeight + gap
        val col = (dx / strideX).toInt()
        val row = (dy / strideY).toInt()
        if (col >= cols) return -1
        val inCellX = dx - col * strideX
        val inCellY = dy - row * strideY
        if (inCellX > cellWidth || inCellY > cellHeight) return -1
        val index = row * cols + col + 1
        return if (index in 1..goal.boxCount) index else -1
    }

    override fun dispatchHoverEvent(event: MotionEvent): Boolean =
        touchHelper.dispatchHoverEvent(event) || super.dispatchHoverEvent(event)

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean =
        touchHelper.dispatchKeyEvent(event) || super.dispatchKeyEvent(event)

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        touchHelper.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                longPressTriggered = false
                pressedIndex = findCellAt(event.x, event.y)
                if (pressedIndex != -1) {
                    animatePress(0.86f)
                    handler.postDelayed(longPressRunnable, longPressTimeout)
                    invalidate()
                    return true
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (pressedIndex != -1 && (abs(event.x - downX) > touchSlop || abs(event.y - downY) > touchSlop)) {
                    handler.removeCallbacks(longPressRunnable)
                    animatePress(1f)
                    pressedIndex = -1
                    invalidate()
                }
            }

            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                val target = pressedIndex
                animatePress(1f)
                pressedIndex = -1
                invalidate()
                if (!longPressTriggered && target != -1 && findCellAt(event.x, event.y) == target) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onCellTapListener?.invoke(target)
                    return true
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                animatePress(1f)
                pressedIndex = -1
                invalidate()
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) {
            startPairPulseIfAllowed()
            startTickGlowIfAllowed()
        } else {
            stopPairPulse()
            stopTickGlow()
        }
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(longPressRunnable)
        animators.values.forEach { it.cancel() }
        glowBurstAnimators.values.forEach { it.cancel() }
        glowBurstAnimators.clear()
        glowBurst.clear()
        rippleAnimator?.cancel()
        particleAnimator?.cancel()
        pressAnimator?.cancel()
        stopPairPulse()
        stopTickGlow()
        super.onDetachedFromWindow()
    }

    private fun lerpColor(start: Int, end: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        return Color.argb(
            (Color.alpha(start) + (Color.alpha(end) - Color.alpha(start)) * f).toInt(),
            (Color.red(start) + (Color.red(end) - Color.red(start)) * f).toInt(),
            (Color.green(start) + (Color.green(end) - Color.green(start)) * f).toInt(),
            (Color.blue(start) + (Color.blue(end) - Color.blue(start)) * f).toInt()
        )
    }

    private fun withAlpha(color: Int, factor: Float): Int =
        Color.argb(
            (Color.alpha(color) * factor.coerceIn(0f, 1f)).toInt(),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
}
