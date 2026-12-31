package com.kalam100.app.ui

import android.animation.ValueAnimator
import android.app.Dialog
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.kalam100.app.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * First-launch full-screen animated Kudukka clay-pot intro (~1.85s, skippable by tap).
 * - Clay pot drops from top with spring bounce & wobbles on landing (+ soft thud sound).
 * - Fills with animated liquid (+ gentle fill sound) and golden sparkle/coin bursts.
 * - "Kudukka" fades in below.
 * - Respects system reduced-motion (shows static filled pot + name, tap/auto-dismiss).
 */
object PotIntroOverlay {

    fun show(
        activity: AppCompatActivity,
        sfx: SoundEffects,
        onComplete: () -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) {
            onComplete()
            return
        }

        val density = activity.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val pal = KalamColors.current(activity)
        val dialog = Dialog(activity, android.R.style.Theme_NoTitleBar_Fullscreen)
        val handler = Handler(Looper.getMainLooper())
        var finished = false
        val animators = mutableListOf<ValueAnimator>()

        val root = FrameLayout(activity).apply {
            setBackgroundColor(pal.surface)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            isClickable = true
            isFocusable = true
        }

        val aurora = AuroraBackdropView(activity).apply {
            setProgress(0.65f)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        root.addView(aurora)

        val sparkleView = SparkleBurstView(activity, pal.accentBright, pal.accentRim).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        root.addView(sparkleView)

        val centerCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }

        val potView = KudukkaPotView(activity).apply {
            floatingHero = true
            showCenterPercent = false
            layoutParams = LinearLayout.LayoutParams(dp(188), dp(188))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        val titleView = TextView(activity).apply {
            text = activity.getString(R.string.app_name)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 36f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(pal.onSurface)
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        }

        val skipHint = TextView(activity).apply {
            text = activity.getString(R.string.intro_tap_to_skip)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(pal.onSurfaceVariant)
            alpha = 0.65f
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = dp(38) }
        }

        centerCol.addView(potView)
        centerCol.addView(titleView)
        root.addView(centerCol)
        root.addView(skipHint)

        fun finishIntro() {
            if (finished) return
            finished = true
            handler.removeCallbacksAndMessages(null)
            animators.forEach { it.cancel() }
            animators.clear()
            if (dialog.isShowing && !activity.isFinishing && !activity.isDestroyed) {
                root.animate()
                    .alpha(0f)
                    .setDuration(if (ValueAnimator.areAnimatorsEnabled()) 220L else 0L)
                    .withEndAction {
                        runCatching { dialog.dismiss() }
                        if (!activity.isFinishing && !activity.isDestroyed) onComplete()
                    }
                    .start()
            } else {
                onComplete()
            }
        }

        root.setOnClickListener { finishIntro() }

        dialog.setContentView(root)
        dialog.setCancelable(true)
        dialog.setOnCancelListener { finishIntro() }
        dialog.window?.apply {
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            statusBarColor = pal.surface
            navigationBarColor = pal.surface
        }

        val motion = ValueAnimator.areAnimatorsEnabled()
        if (!motion) {
            potView.setProgress(1f, animate = false)
            titleView.alpha = 1f
            dialog.show()
            handler.postDelayed({ finishIntro() }, 950L)
            return
        }

        // Initial animated positions
        potView.translationY = -dp(280).toFloat()
        potView.scaleX = 0.90f
        potView.scaleY = 1.12f
        potView.setProgress(0f, animate = false)
        titleView.alpha = 0f
        titleView.translationY = dp(18).toFloat()

        dialog.show()

        fun hapticConfirm() {
            val flag = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                android.view.HapticFeedbackConstants.CONFIRM
            } else {
                android.view.HapticFeedbackConstants.VIRTUAL_KEY
            }
            potView.performHapticFeedback(flag)
        }

        fun hapticTick() {
            val flag = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                android.view.HapticFeedbackConstants.CLOCK_TICK
            } else {
                android.view.HapticFeedbackConstants.VIRTUAL_KEY
            }
            potView.performHapticFeedback(flag)
        }

        fun hapticThud() {
            val flag = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                android.view.HapticFeedbackConstants.CONTEXT_CLICK
            } else {
                android.view.HapticFeedbackConstants.VIRTUAL_KEY
            }
            potView.performHapticFeedback(flag)
        }

        // 1. Drop down from top with spring bounce (~420ms)
        potView.animate()
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(420L)
            .setInterpolator(OvershootInterpolator(1.35f))
            .start()

        // 2. Landing thud + squash-stretch & wobble jiggle (~420ms) with 2 tiny synced pulses
        handler.postDelayed({
            if (finished) return@postDelayed
            sfx.playPotThud()
            hapticThud()
            val wobble = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 420L
                addUpdateListener { anim ->
                    val t = anim.animatedFraction
                    val decay = (1f - t)
                    potView.rotation = sin((t * 3.5f * PI).toDouble()).toFloat() * 9.5f * decay
                    val sx = 1f + sin((t * 3.0f * PI).toDouble()).toFloat() * 0.08f * decay
                    val sy = 1f - sin((t * 3.0f * PI).toDouble()).toFloat() * 0.06f * decay
                    potView.scaleX = sx
                    potView.scaleY = sy
                }
            }
            animators.add(wobble)
            wobble.start()
            handler.postDelayed({ if (!finished) hapticTick() }, 135L)
            handler.postDelayed({ if (!finished) hapticTick() }, 270L)
        }, 300L)

        // 3. Liquid fill + fill sound + gentle rising ticks + golden coin/sparkle bursts (~700ms)
        handler.postDelayed({
            if (finished) return@postDelayed
            sfx.playPotFill()
            potView.setProgress(1f, animate = false)
            var fillTickStage = 0
            val fillAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 700L
                interpolator = DecelerateInterpolator(1.4f)
                addUpdateListener { anim ->
                    val f = anim.animatedFraction
                    potView.setProgress(f, animate = false)
                    if (fillTickStage == 0 && f >= 0.25f) {
                        fillTickStage = 1
                        hapticTick()
                    } else if (fillTickStage == 1 && f >= 0.55f) {
                        fillTickStage = 2
                        hapticTick()
                    } else if (fillTickStage == 2 && f >= 0.85f) {
                        fillTickStage = 3
                        hapticTick()
                    }
                }
            }
            animators.add(fillAnim)
            fillAnim.start()
            sparkleView.launch(root.width / 2f, root.height / 2f - dp(24).toFloat(), density)
        }, 560L)

        // 4. App name fades & glides in (~420ms) with subtle completion confirm haptic
        handler.postDelayed({
            if (finished) return@postDelayed
            hapticConfirm()
            titleView.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(420L)
                .setInterpolator(DecelerateInterpolator(1.6f))
                .start()
        }, 980L)

        // 5. Auto-complete at ~1.85s
        handler.postDelayed({ finishIntro() }, 1850L)
    }

    private class SparkleBurstView(
        context: android.content.Context,
        private val accentColor: Int,
        private val rimColor: Int
    ) : View(context) {
        private data class Spark(
            var x: Float,
            var y: Float,
            var vx: Float,
            var vy: Float,
            var r: Float,
            var color: Int,
            var alpha: Float = 1f,
            var isCoin: Boolean = false
        )

        private val sparks = mutableListOf<Spark>()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var animator: ValueAnimator? = null

        fun launch(cx: Float, cy: Float, density: Float) {
            val colors = intArrayOf(accentColor, rimColor, Color.parseColor("#F59E0B"), Color.parseColor("#FDE68A"))
            sparks.clear()
            repeat(26) { i ->
                val angle = (2.0 * PI * i / 26.0) + (Random.nextDouble() - 0.5) * 0.35
                val speed = (2.2f + Random.nextFloat() * 4.4f) * density
                val coin = i % 5 == 0
                sparks.add(
                    Spark(
                        x = cx,
                        y = cy,
                        vx = (cos(angle) * speed).toFloat(),
                        vy = (sin(angle) * speed - 2.4f * density).toFloat(),
                        r = (if (coin) 5.5f else 3.4f + Random.nextFloat() * 2.2f) * density,
                        color = if (coin) Color.parseColor("#FBBF24") else colors[i % colors.size],
                        isCoin = coin
                    )
                )
            }
            animator?.cancel()
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 950L
                addUpdateListener { anim ->
                    val frac = anim.animatedFraction
                    sparks.forEach { s ->
                        s.x += s.vx
                        s.y += s.vy
                        s.vy += 0.14f * density
                        s.vx *= 0.97f
                        s.alpha = (1f - frac).coerceIn(0f, 1f)
                    }
                    invalidate()
                }
                start()
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            sparks.forEach { s ->
                if (s.alpha <= 0.02f) return@forEach
                paint.color = Color.argb(
                    (s.alpha * 255).toInt(),
                    Color.red(s.color),
                    Color.green(s.color),
                    Color.blue(s.color)
                )
                canvas.drawCircle(s.x, s.y, s.r, paint)
            }
        }

        override fun onDetachedFromWindow() {
            animator?.cancel()
            super.onDetachedFromWindow()
        }
    }
}
