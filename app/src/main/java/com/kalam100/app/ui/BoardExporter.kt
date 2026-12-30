package com.kalam100.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.kalam100.app.R
import com.kalam100.app.data.AppSettings
import com.kalam100.app.data.BoardStats
import com.kalam100.app.data.GoalBoard
import com.kalam100.app.data.MoneyFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

object BoardExporter {

    fun renderPosterBitmap(
        context: Context,
        goal: GoalBoard,
        settings: AppSettings,
        stats: BoardStats
    ): Bitmap {
        val width = 1080
        val height = 1680
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val surface = KalamColors.surface(context)
        val container = KalamColors.surfaceContainer(context)
        val containerLow = KalamColors.surfaceContainerLow(context)
        val outline = KalamColors.outlineVariant(context)
        val onSurface = KalamColors.onSurface(context)
        val onSurfaceVar = KalamColors.onSurfaceVariant(context)
        val tileUnticked = KalamColors.tileUnticked(context)
        val tileStroke = KalamColors.tileUntickedStroke(context)
        val tileText = KalamColors.tileUntickedText(context)
        val positive = KalamColors.tickFill(context)
        val positiveRim = KalamColors.tickRim(context)
        val onPositive = KalamColors.onTick(context)
        val positiveContainer = KalamColors.tickContainer(context)
        val onPositiveContainer = KalamColors.onTickContainer(context)

        canvas.drawColor(surface)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 72f
            color = onSurface
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(goal.title, width / 2f, 134f, titlePaint)

        val minStr = MoneyFormatter.format(goal.minAmount(), settings.currencySymbol, settings.currencyCode)
        val maxStr = MoneyFormatter.format(goal.maxAmount(), settings.currencySymbol, settings.currencyCode)
        val subtitle = context.getString(R.string.subtitle_format, minStr, maxStr, goal.displayTargetYear())
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 29f
            color = onSurfaceVar
        }
        canvas.drawText("$subtitle  •  ${settings.currencyCode}", width / 2f, 186f, subtitlePaint)

        val cols = goal.columns.coerceAtLeast(1)
        val rows = goal.rowCount().coerceAtLeast(1)
        val boardMarginX = 64f
        val boardTop = 246f
        val gap = 10f
        val innerPad = 20f
        val boardWidth = width - (boardMarginX + innerPad) * 2f
        val cellW = (boardWidth - gap * (cols - 1)) / cols
        val cellH = min(cellW * 1.12f, (980f - gap * (rows - 1)) / rows)
        val totalGridH = rows * cellH + (rows - 1) * gap
        val startX = (width - (cols * cellW + (cols - 1) * gap)) / 2f

        val frameRect = RectF(
            startX - innerPad,
            boardTop - innerPad,
            startX + (cols * cellW + (cols - 1) * gap) + innerPad,
            boardTop + totalGridH + innerPad
        )
        canvas.drawRoundRect(frameRect, 44f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = containerLow })
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = outline
        }
        canvas.drawRoundRect(frameRect, 44f, 44f, strokePaint)

        val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val tileBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = onPositive
        }
        val rect = RectF()
        val path = Path()

        val maxLabel = goal.maxAmount().toString()
        val untickedSize = fitSize(numPaint, maxLabel, cellW * 0.76f, cellH * 0.36f)
        val tickedSize = fitSize(numPaint, maxLabel, cellW * 0.66f, cellH * 0.27f)

        for (i in 1..goal.boxCount) {
            val r = (i - 1) / cols
            val c = (i - 1) % cols
            val left = startX + c * (cellW + gap)
            val top = boardTop + r * (cellH + gap)
            val cx = left + cellW / 2f
            val cy = top + cellH / 2f
            val checked = goal.isTicked(i)

            rect.set(left, top, left + cellW, top + cellH)
            val radius = if (checked) min(cellW, cellH) * 0.46f else cellW * 0.24f

            tilePaint.color = if (checked) positive else tileUnticked
            tileBorder.color = if (checked) positiveRim else tileStroke
            canvas.drawRoundRect(rect, radius, radius, tilePaint)
            canvas.drawRoundRect(rect, radius, radius, tileBorder)

            val label = goal.amountFor(i).toString()
            if (checked) {
                val sz = min(cellW, cellH) * 0.26f
                val checkCy = top + cellHeightOr(cellH) * 0.35f
                checkPaint.strokeWidth = sz * 0.30f
                path.reset()
                path.moveTo(cx - sz * 0.85f, checkCy + sz * 0.06f)
                path.lineTo(cx - sz * 0.22f, checkCy + sz * 0.62f)
                path.lineTo(cx + sz * 0.90f, checkCy - sz * 0.60f)
                canvas.drawPath(path, checkPaint)

                numPaint.textSize = tickedSize
                numPaint.color = onPositive
                val base = (top + cellH * 0.72f) - (numPaint.descent() + numPaint.ascent()) / 2f
                canvas.drawText(label, cx, base, numPaint)
            } else {
                numPaint.textSize = untickedSize
                numPaint.color = tileText
                val base = cy - (numPaint.descent() + numPaint.ascent()) / 2f
                canvas.drawText(label, cx, base, numPaint)
            }
        }

        // Bento summary card
        val cardTop = frameRect.bottom + 36f
        val cardRect = RectF(64f, cardTop, width - 64f, cardTop + 260f)
        canvas.drawRoundRect(cardRect, 48f, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = container })
        canvas.drawRoundRect(cardRect, 48f, 48f, strokePaint)

        val statLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 22f
            color = onSurfaceVar
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val statValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 50f
            color = onSurface
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(context.getString(R.string.label_saved), 104f, cardTop + 58f, statLabel)
        canvas.drawText(
            MoneyFormatter.format(goal.totalSaved(), settings.currencySymbol, settings.currencyCode),
            104f,
            cardTop + 116f,
            statValue
        )

        val doneChip = RectF(540f, cardTop + 34f, 742f, cardTop + 124f)
        canvas.drawRoundRect(doneChip, 30f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = positiveContainer })
        val leftChip = RectF(758f, cardTop + 34f, 976f, cardTop + 124f)
        canvas.drawRoundRect(leftChip, 30f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tileUnticked })

        statLabel.textAlign = Paint.Align.CENTER
        statValue.textAlign = Paint.Align.CENTER
        statValue.textSize = 34f
        statLabel.color = onPositiveContainer
        statValue.color = onPositiveContainer
        canvas.drawText(context.getString(R.string.label_boxes), doneChip.centerX(), cardTop + 65f, statLabel)
        canvas.drawText("${goal.checkedCount()}/${goal.boxCount}", doneChip.centerX(), cardTop + 106f, statValue)

        statLabel.color = onSurfaceVar
        statValue.color = onSurface
        canvas.drawText(context.getString(R.string.label_left), leftChip.centerX(), cardTop + 65f, statLabel)
        canvas.drawText(
            MoneyFormatter.format(goal.remaining(), settings.currencySymbol, settings.currencyCode),
            leftChip.centerX(),
            cardTop + 106f,
            statValue
        )

        // Wavy progress bar
        val barLeft = 104f
        val barRight = width - 104f
        val barCy = cardTop + 178f
        val frac = goal.progressFraction().toFloat()
        val activeEnd = barLeft + (barRight - barLeft) * frac

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 12f
            color = outline
        }
        val trackStart = if (frac > 0.005f) activeEnd + 18f else barLeft
        if (trackStart < barRight - 6f) {
            canvas.drawLine(trackStart, barCy, barRight - 6f, barCy, trackPaint)
            canvas.drawCircle(barRight - 6f, barCy, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = positive })
        }
        if (frac > 0.005f) {
            val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeWidth = 12f
                color = positive
            }
            val wavePath = Path()
            val amp = if (frac > 0.02f && frac < 0.98f) 6.5f else 0f
            var x = barLeft
            var first = true
            while (x < activeEnd) {
                val y = barCy + amp * sin(((x - barLeft) / 68f) * (2.0 * PI)).toFloat()
                if (first) {
                    wavePath.moveTo(x, y)
                    first = false
                } else {
                    wavePath.lineTo(x, y)
                }
                x += 5f
            }
            wavePath.lineTo(activeEnd, barCy + amp * sin(((activeEnd - barLeft) / 68f) * (2.0 * PI)).toFloat())
            canvas.drawPath(wavePath, wavePaint)
        }

        val statsMeta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 23f
            color = onSurfaceVar
        }
        val streakText = if (stats.currentStreakDays == 1) {
            context.getString(R.string.stats_day_singular)
        } else {
            context.getString(R.string.stats_days_format, stats.currentStreakDays)
        }
        canvas.drawText(
            "${context.getString(R.string.stats_current_streak)}: $streakText  •  " +
                "${context.getString(R.string.stats_avg_week)}: ${MoneyFormatter.format(stats.averagePerWeek, settings.currencySymbol, settings.currencyCode)}",
            width / 2f,
            cardTop + 230f,
            statsMeta
        )

        val dateStr = SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.getDefault()).format(Date())
        val footerText = context.getString(
            R.string.export_footer_format,
            String.format(Locale.US, "%.1f%%", goal.progressPercent()),
            dateStr
        )
        canvas.drawText(footerText, width / 2f, cardTop + 312f, statsMeta)

        return bitmap
    }

    private fun cellHeightOr(h: Float): Float = h

    private fun fitSize(paint: Paint, sample: String, maxW: Float, maxH: Float): Float {
        var s = maxH
        paint.textSize = s
        val w = paint.measureText(sample)
        if (w > maxW && w > 0f) s *= (maxW / w)
        return s
    }
}
