package com.kalam100.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.kalam100.app.data.GoalBoard
import kotlin.math.min

/**
 * Tiny crisp dot-grid preview of a goal's board shown on each home card.
 * Ticked dots match that pot's theme; unticked dots stay uniform neutral.
 */
class MiniBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var accentOverride: String? = null
    private var goal: GoalBoard = GoalBoard()
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    fun setGoal(board: GoalBoard) {
        goal = board
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cols = goal.columns.coerceAtLeast(1)
        val rows = goal.rowCount().coerceAtLeast(1)
        val w = width.toFloat() - paddingLeft - paddingRight
        val h = height.toFloat() - paddingTop - paddingBottom
        if (w <= 0f || h <= 0f) return

        val stepX = w / cols
        val stepY = h / rows
        val radius = (min(stepX, stepY) * 0.34f).coerceAtLeast(1.1f)
        val startX = paddingLeft + stepX / 2f
        val startY = paddingTop + stepY / 2f

        val tickColor = KalamColors.colorsFor(context, accentOverride).accent
        val neutralColor = KalamColors.outlineVariant(context)

        for (i in 1..goal.boxCount) {
            val r = (i - 1) / cols
            val c = (i - 1) % cols
            val cx = startX + c * stepX
            val cy = startY + r * stepY
            dotPaint.color = if (goal.isTicked(i)) tickColor else neutralColor
            canvas.drawCircle(cx, cy, radius, dotPaint)
        }
    }
}
