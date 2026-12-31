package com.kalam100.app.ui

import android.animation.ValueAnimator
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.net.Uri
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.kalam100.app.R
import com.kalam100.app.data.AmountAllocator
import com.kalam100.app.data.AppSettings
import com.kalam100.app.data.AppState
import com.kalam100.app.data.BoardStats
import com.kalam100.app.data.CurrencyCatalog
import com.kalam100.app.data.GoalBoard
import com.kalam100.app.data.LogFilter
import com.kalam100.app.data.LogSort
import com.kalam100.app.data.MoneyFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Sheets {

    private fun dp(activity: AppCompatActivity, value: Int): Int =
        (value * activity.resources.displayMetrics.density).toInt()

    fun showCurrencyPicker(
        activity: AppCompatActivity,
        state: AppState,
        onSelected: (code: String, symbol: String) -> Unit
    ) {
        val dialog = BottomSheetDialog(activity, R.style.KalamBottomSheetTheme)
        val view = LayoutInflater.from(activity).inflate(R.layout.sheet_currency_picker, null)
        val container = view.findViewById<LinearLayout>(R.id.currencyListContainer)
        val etCustom = view.findViewById<EditText>(R.id.etCustomCurrency)
        val btnApply = view.findViewById<MaterialButton>(R.id.btnApplyCustomCurrency)
        val goal = state.activeGoal

        CurrencyCatalog.all.forEach { option ->
            val selected = option.code.equals(state.settings.currencyCode, ignoreCase = true)
            val card = makeTonalCard(activity, selected).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(activity, 8) }
            }
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 12))
            }
            val col = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val title = TextView(activity).apply {
                text = "${option.symbol}  ${option.displayName} (${option.code})"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(if (selected) KalamColors.onPositiveContainer(activity) else KalamColors.onSurface(activity))
            }
            val preview = TextView(activity).apply {
                text = activity.getString(
                    R.string.currency_example,
                    MoneyFormatter.format(goal.totalGoal(), option.symbol, option.code)
                )
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(if (selected) KalamColors.onPositiveContainer(activity) else KalamColors.onSurfaceVariant(activity))
            }
            col.addView(title)
            col.addView(preview)

            val check = TextView(activity).apply {
                text = if (selected) "✓" else ""
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(KalamColors.onPositiveContainer(activity))
            }
            row.addView(col)
            row.addView(check)
            card.addView(row)
            card.setOnClickListener {
                onSelected(option.code, option.symbol)
                dialog.dismiss()
            }
            container.addView(card)
        }

        btnApply.setOnClickListener {
            val custom = etCustom.text.toString().trim()
            if (custom.isEmpty()) {
                etCustom.error = activity.getString(R.string.currency_custom_error)
                return@setOnClickListener
            }
            onSelected(custom.uppercase(Locale.US), custom)
            dialog.dismiss()
        }

        dialog.setContentView(view)
        dialog.show()
    }

    fun showTickedLog(
        activity: AppCompatActivity,
        goal: GoalBoard,
        settings: AppSettings,
        onItemTap: (index: Int) -> Unit
    ) {
        val dialog = BottomSheetDialog(activity, R.style.KalamBottomSheetTheme)
        val view = LayoutInflater.from(activity).inflate(R.layout.sheet_ticked_log, null)
        val tvTitle = view.findViewById<TextView>(R.id.tvLogTitle)
        val etSearch = view.findViewById<EditText>(R.id.etLogSearch)
        val chipAll = view.findViewById<Chip>(R.id.chipAll)
        val chipNotes = view.findViewById<Chip>(R.id.chipNotes)
        val chipWeek = view.findViewById<Chip>(R.id.chipWeek)
        val chipSort = view.findViewById<Chip>(R.id.chipSortToggle)
        val container = view.findViewById<LinearLayout>(R.id.logItemsContainer)

        tvTitle.text = activity.getString(R.string.log_title, goal.checkedCount(), goal.boxCount)
        val dateFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        var filter = LogFilter.ALL
        var sort = LogSort.NEWEST

        fun renderList() {
            container.removeAllViews()
            if (goal.ticked.isEmpty()) {
                container.addView(emptyMessage(activity, activity.getString(R.string.log_empty)))
                return
            }
            val query = etSearch.text.toString().trim().lowercase(Locale.getDefault())
            val weekAgo = System.currentTimeMillis() - 7L * 86_400_000L

            val filtered = goal.ticked.entries.filter { (idx, ts) ->
                val note = goal.notes[idx].orEmpty()
                val passesFilter = when (filter) {
                    LogFilter.ALL -> true
                    LogFilter.WITH_NOTES -> note.isNotBlank()
                    LogFilter.LAST_7_DAYS -> ts >= weekAgo
                }
                if (!passesFilter) return@filter false
                if (query.isEmpty()) return@filter true
                val amtStr = goal.amountFor(idx).toString()
                val formatted = MoneyFormatter.format(goal.amountFor(idx), settings.currencySymbol, settings.currencyCode)
                amtStr.contains(query) ||
                    formatted.lowercase(Locale.getDefault()).contains(query) ||
                    idx.toString().contains(query) ||
                    note.lowercase(Locale.getDefault()).contains(query)
            }

            val sorted = when (sort) {
                LogSort.NEWEST -> filtered.sortedByDescending { it.value }
                LogSort.HIGHEST -> filtered.sortedByDescending { goal.amountFor(it.key) }
                LogSort.BOX_NUMBER -> filtered.sortedBy { it.key }
            }

            if (sorted.isEmpty()) {
                container.addView(emptyMessage(activity, activity.getString(R.string.log_no_matches)))
                return
            }

            sorted.forEach { (idx, ts) ->
                val amount = MoneyFormatter.format(goal.amountFor(idx), settings.currencySymbol, settings.currencyCode)
                val note = goal.notes[idx].orEmpty()
                val card = makeTonalCard(activity, false).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(activity, 8) }
                }
                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(activity, 14), dp(activity, 11), dp(activity, 14), dp(activity, 11))
                }
                val col = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                col.addView(TextView(activity).apply {
                    text = amount
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    setTextColor(KalamColors.onSurface(activity))
                })
                col.addView(TextView(activity).apply {
                    text = activity.getString(R.string.log_box_meta, idx, dateFmt.format(Date(ts)))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(KalamColors.onSurfaceVariant(activity))
                })
                if (note.isNotBlank()) {
                    col.addView(TextView(activity).apply {
                        text = note
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setTextColor(KalamColors.positive(activity))
                        setPadding(0, dp(activity, 2), 0, 0)
                    })
                }
                val badge = TextView(activity).apply {
                    text = "✓"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    setTextColor(KalamColors.onPositiveContainer(activity))
                    background = android.graphics.drawable.GradientDrawable().apply {
                        cornerRadius = dp(activity, 15).toFloat()
                        setColor(KalamColors.positiveContainer(activity))
                        setStroke(dp(activity, 1), KalamColors.positiveContainerStroke(activity))
                    }
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(dp(activity, 30), dp(activity, 30))
                }
                row.addView(col)
                row.addView(badge)
                card.addView(row)
                card.setOnClickListener {
                    dialog.dismiss()
                    onItemTap(idx)
                }
                container.addView(card)
            }
        }

        chipAll.setOnClickListener { filter = LogFilter.ALL; renderList() }
        chipNotes.setOnClickListener { filter = LogFilter.WITH_NOTES; renderList() }
        chipWeek.setOnClickListener { filter = LogFilter.LAST_7_DAYS; renderList() }
        chipSort.setOnClickListener {
            sort = when (sort) {
                LogSort.NEWEST -> LogSort.HIGHEST
                LogSort.HIGHEST -> LogSort.BOX_NUMBER
                LogSort.BOX_NUMBER -> LogSort.NEWEST
            }
            chipSort.text = activity.getString(
                when (sort) {
                    LogSort.NEWEST -> R.string.log_sort_newest
                    LogSort.HIGHEST -> R.string.log_sort_highest
                    LogSort.BOX_NUMBER -> R.string.log_sort_box
                }
            )
            renderList()
        }
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = renderList()
            override fun afterTextChanged(s: Editable?) = Unit
        })

        renderList()
        dialog.setContentView(view)
        dialog.show()
    }

    fun showStatsSheet(
        activity: AppCompatActivity,
        goal: GoalBoard,
        settings: AppSettings,
        stats: BoardStats
    ) {
        val dialog = BottomSheetDialog(activity, R.style.KalamBottomSheetTheme)
        val root = sheetContainer(activity)
        root.addView(sheetHandle(activity))
        root.addView(sheetTitle(activity, activity.getString(R.string.stats_title)))
        root.addView(TextView(activity).apply {
            text = activity.getString(
                R.string.stats_completed_boxes,
                goal.checkedCount(),
                goal.boxCount,
                String.format(Locale.US, "%.1f%%", goal.progressPercent())
            )
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(0, dp(activity, 2), 0, dp(activity, 14))
        })

        fun streakStr(days: Int): String = if (days == 1) {
            activity.getString(R.string.stats_day_singular)
        } else {
            activity.getString(R.string.stats_days_format, days)
        }

        val projStr = when {
            stats.isComplete -> activity.getString(R.string.stats_complete)
            stats.projectedFinishMs == null -> activity.getString(R.string.stats_not_started)
            else -> SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(stats.projectedFinishMs))
        }

        val avgStr = MoneyFormatter.format(stats.averagePerWeek, settings.currencySymbol, settings.currencyCode)
        val weekStreak = com.kalam100.app.data.HabitCalculator.weeklyStreak(goal)
        val forecast = com.kalam100.app.data.HabitCalculator.forecast(goal)
        val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

        val row1 = statRow(
            activity,
            activity.getString(R.string.stats_current_streak), streakStr(stats.currentStreakDays), true,
            activity.getString(R.string.stats_best_streak), streakStr(stats.bestStreakDays), false
        )
        val row2 = statRow(
            activity,
            activity.getString(R.string.stats_avg_week), avgStr, false,
            activity.getString(R.string.stats_projected_finish), projStr, false
        )
        val row3 = statRow(
            activity,
            activity.getString(R.string.stats_week_streak, weekStreak.currentWeeks),
            activity.getString(R.string.stats_best_week_streak, weekStreak.bestWeeks),
            weekStreak.tickedThisWeek,
            activity.getString(R.string.settings_saving_day),
            dayName(activity, com.kalam100.app.data.HabitCalculator.effectiveSavingDay(goal, settings)),
            false
        )
        root.addView(row1)
        root.addView(row2)
        root.addView(row3)

        if (!forecast.isComplete) {
            val fCard = MaterialCardView(activity).apply {
                radius = dp(activity, 20).toFloat()
                cardElevation = 0f
                strokeWidth = dp(activity, 1)
                setCardBackgroundColor(KalamColors.surfaceContainerHigh(activity))
                strokeColor = KalamColors.outlineVariant(activity)
            }
            val fBody = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 12))
                addView(TextView(activity).apply {
                    text = activity.getString(R.string.forecast_title)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    setTextColor(KalamColors.onSurface(activity))
                })
                val mainLine = if (forecast.currentPacePairsPerWeek > 0.0 && forecast.projectedFinishMs != null) {
                    activity.getString(R.string.forecast_projected, dateFmt.format(Date(forecast.projectedFinishMs)))
                } else {
                    activity.getString(R.string.forecast_plan_date, dateFmt.format(Date(forecast.planFinishMs)))
                }
                addView(TextView(activity).apply {
                    text = mainLine
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setTextColor(KalamColors.onSurface(activity))
                    setPadding(0, dp(activity, 4), 0, 0)
                })
                if (forecast.plusOneFinishMs != null) {
                    addView(TextView(activity).apply {
                        text = activity.getString(R.string.forecast_plus_one, dateFmt.format(Date(forecast.plusOneFinishMs)))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setTextColor(KalamColors.tickFill(activity))
                        setPadding(0, dp(activity, 2), 0, 0)
                    })
                }
                if (forecast.minusOneFinishMs != null) {
                    addView(TextView(activity).apply {
                        text = activity.getString(R.string.forecast_minus_one, dateFmt.format(Date(forecast.minusOneFinishMs)))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        setTextColor(KalamColors.onSurfaceVariant(activity))
                        setPadding(0, dp(activity, 2), 0, 0)
                    })
                }
            }
            fCard.addView(fBody)
            root.addView(fCard, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(activity, 8)
            })
        }

        dialog.setContentView(root)
        dialog.show()
    }

    fun showGoalsSheet(
        activity: AppCompatActivity,
        state: AppState,
        onSwitch: (goalId: String) -> Unit,
        onCreateNew: () -> Unit,
        onEdit: (goal: GoalBoard) -> Unit,
        onArchiveToggle: (goal: GoalBoard, archive: Boolean) -> Unit,
        onDelete: (goal: GoalBoard) -> Unit
    ) {
        val dialog = BottomSheetDialog(activity, R.style.KalamBottomSheetTheme)
        val root = sheetContainer(activity)
        root.addView(sheetHandle(activity))

        val headerRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(activity, 12))
        }
        headerRow.addView(sheetTitle(activity, activity.getString(R.string.goals_title)).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        headerRow.addView(MaterialButton(activity).apply {
            text = activity.getString(R.string.goals_new)
            isAllCaps = false
            setOnClickListener {
                dialog.dismiss()
                onCreateNew()
            }
        })
        root.addView(headerRow)

        val scroll = ScrollView(activity)
        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

        fun addSection(label: String, items: List<GoalBoard>, archivedSection: Boolean) {
            if (items.isEmpty()) return
            list.addView(TextView(activity).apply {
                text = label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(KalamColors.onSurfaceVariant(activity))
                setPadding(dp(activity, 4), dp(activity, 8), 0, dp(activity, 6))
            })
            items.forEach { g ->
                val isCurrent = g.id == state.activeGoalId
                val card = makeTonalCard(activity, isCurrent).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(activity, 8) }
                }
                val inner = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 10))
                }
                inner.addView(TextView(activity).apply {
                    text = if (isCurrent) "${g.title}  ✓" else g.title
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    setTextColor(if (isCurrent) KalamColors.onPositiveContainer(activity) else KalamColors.onSurface(activity))
                })
                inner.addView(TextView(activity).apply {
                    val s = MoneyFormatter.format(g.totalSaved(), state.settings.currencySymbol, state.settings.currencyCode)
                    val tot = MoneyFormatter.format(g.totalGoal(), state.settings.currencySymbol, state.settings.currencyCode)
                    text = activity.getString(R.string.goals_meta_format, s, tot, g.checkedCount(), g.boxCount)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(if (isCurrent) KalamColors.onPositiveContainer(activity) else KalamColors.onSurfaceVariant(activity))
                })
                val actions = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, dp(activity, 6), 0, 0)
                }
                actions.addView(miniTextAction(activity, activity.getString(R.string.goals_edit)) {
                    dialog.dismiss()
                    onEdit(g)
                })
                actions.addView(
                    miniTextAction(
                        activity,
                        activity.getString(if (archivedSection) R.string.goals_unarchive else R.string.goals_archive)
                    ) {
                        dialog.dismiss()
                        onArchiveToggle(g, !archivedSection)
                    }
                )
                if (state.goals.size > 1) {
                    actions.addView(miniTextAction(activity, activity.getString(R.string.action_delete)) {
                        dialog.dismiss()
                        MaterialAlertDialogBuilder(activity, R.style.KalamDialogTheme)
                            .setTitle(activity.getString(R.string.goals_delete_title, g.title))
                            .setMessage(activity.getString(R.string.goals_delete_message))
                            .setPositiveButton(R.string.action_delete) { _, _ -> onDelete(g) }
                            .setNegativeButton(R.string.action_cancel, null)
                            .show()
                    })
                }
                inner.addView(actions)
                card.addView(inner)
                card.setOnClickListener {
                    dialog.dismiss()
                    onSwitch(g.id)
                }
                list.addView(card)
            }
        }

        addSection(activity.getString(R.string.goals_active_section), state.activeGoals, false)
        addSection(activity.getString(R.string.goals_archived_section), state.archivedGoals, true)
        scroll.addView(list)
        root.addView(scroll)

        dialog.setContentView(root)
        dialog.show()
    }

    fun showGoalFormDialog(
        activity: AppCompatActivity,
        existing: GoalBoard?,
        settings: AppSettings,
        onSave: (title: String, targetAmount: Long, count: Int, year: Int, customAmounts: List<Long>) -> Unit
    ) {
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_edit_goal, null)
        val etTarget = view.findViewById<EditText>(R.id.etTargetAmount)
        val etTitle = view.findViewById<EditText>(R.id.etTitle)
        val etYear = view.findViewById<EditText>(R.id.etYear)
        val chipGroup = view.findViewById<ChipGroup>(R.id.chipGroupColumns)
        val chip30 = view.findViewById<Chip>(R.id.chipCol30)
        val chip50 = view.findViewById<Chip>(R.id.chipCol50)
        val chip70 = view.findViewById<Chip>(R.id.chipCol70)
        val chip100 = view.findViewById<Chip>(R.id.chipCol100)
        val tvPreview = view.findViewById<TextView>(R.id.tvGoalPreview)
        val tvWarning = view.findViewById<TextView>(R.id.tvGoalWarning)
        val btn25k = view.findViewById<MaterialButton>(R.id.btnQuick25k)
        val btn50k = view.findViewById<MaterialButton>(R.id.btnQuick50k)
        val btn100k = view.findViewById<MaterialButton>(R.id.btnQuick100k)
        val btn150k = view.findViewById<MaterialButton>(R.id.btnQuick150k)
        val nameChips = listOf(
            view.findViewById<Chip>(R.id.chipSuggestBike),
            view.findViewById<Chip>(R.id.chipSuggestCar),
            view.findViewById<Chip>(R.id.chipSuggestTravel),
            view.findViewById<Chip>(R.id.chipSuggestHome),
            view.findViewById<Chip>(R.id.chipSuggestPhone),
            view.findViewById<Chip>(R.id.chipSuggestEmergency)
        )

        val initialTarget = existing?.totalGoal() ?: 100000L
        val initialCount = existing?.boxCount ?: 100
        etTarget.setText(initialTarget.toString())
        etTitle.setText(existing?.title ?: "")
        etYear.setText((existing?.displayTargetYear() ?: 2027).toString())

        nameChips.forEach { chip ->
            chip.setOnClickListener {
                it.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                val label = chip.text.toString()
                etTitle.setText(label)
                etTitle.setSelection(label.length)
                if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
                    it.animate().cancel()
                    it.scaleX = 0.90f
                    it.scaleY = 0.90f
                    it.animate().scaleX(1f).scaleY(1f)
                        .setDuration(240L)
                        .setInterpolator(android.view.animation.OvershootInterpolator(2.4f))
                        .start()
                }
            }
        }

        when (initialCount) {
            30 -> chip30.isChecked = true
            50 -> chip50.isChecked = true
            70 -> chip70.isChecked = true
            else -> chip100.isChecked = true
        }

        fun selectedCount(): Int = when (chipGroup.checkedChipId) {
            R.id.chipCol30 -> 30
            R.id.chipCol50 -> 50
            R.id.chipCol70 -> 70
            else -> 100
        }

        fun updatePreview() {
            val count = selectedCount()
            val rawTarget = etTarget.text.toString().replace(",", "").trim().toLongOrNull()
            if (rawTarget == null || rawTarget < count) {
                tvPreview.text = activity.getString(R.string.goal_target_error)
                tvWarning.visibility = View.GONE
                return
            }
            val alloc = AmountAllocator.generate(rawTarget, count)
            val minVal = alloc.firstOrNull() ?: 0L
            val maxVal = alloc.lastOrNull() ?: 0L
            val exactSum = alloc.sum()
            tvPreview.text = activity.getString(
                R.string.goal_preview_format,
                count,
                MoneyFormatter.format(minVal, settings.currencySymbol, settings.currencyCode),
                MoneyFormatter.format(maxVal, settings.currencySymbol, settings.currencyCode),
                MoneyFormatter.format(exactSum, settings.currencySymbol, settings.currencyCode)
            )
            if (existing != null && existing.ticked.keys.any { it > count }) {
                tvWarning.text = activity.getString(R.string.goal_warning_trim_ticks, existing.boxCount, count)
                tvWarning.visibility = View.VISIBLE
            } else {
                tvWarning.visibility = View.GONE
            }
        }

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = updatePreview()
            override fun afterTextChanged(s: Editable?) = Unit
        }
        etTarget.addTextChangedListener(watcher)
        chipGroup.setOnCheckedStateChangeListener { _, _ -> updatePreview() }

        btn25k.setOnClickListener { etTarget.setText("25000") }
        btn50k.setOnClickListener { etTarget.setText("50000") }
        btn100k.setOnClickListener { etTarget.setText("100000") }
        btn150k.setOnClickListener { etTarget.setText("150000") }

        val pal = KalamColors.current(activity)
        val tilTitle = view.findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.tilGoalTitle)
        val tilTarget = view.findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.tilTargetAmount)
        val tilYear = view.findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.tilYear)
        val tvColumnsLabel = view.findViewById<TextView>(R.id.tvColumnsLabel)

        val strokeStates = android.content.res.ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_focused), intArrayOf()),
            intArrayOf(pal.accent, pal.outlineVariant)
        )
        val hintStates = android.content.res.ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_focused), intArrayOf()),
            intArrayOf(pal.accent, pal.onSurfaceVariant)
        )
        val cslOnSurface = android.content.res.ColorStateList.valueOf(pal.onSurface)
        val cslOnSurfaceVar = android.content.res.ColorStateList.valueOf(pal.onSurfaceVariant)
        val cslHigh = android.content.res.ColorStateList.valueOf(pal.containerHigh)
        val cslOutline = android.content.res.ColorStateList.valueOf(pal.outlineVariant)
        val cslOnAccentContainer = android.content.res.ColorStateList.valueOf(pal.onAccentContainer)

        listOf(tilTitle, tilTarget, tilYear).forEach { til ->
            til.setBoxStrokeColorStateList(strokeStates)
            til.hintTextColor = hintStates
            til.defaultHintTextColor = cslOnSurfaceVar
            til.placeholderTextColor = cslOnSurfaceVar
            til.editText?.setTextColor(pal.onSurface)
            til.editText?.setHintTextColor(pal.onSurfaceVariant)
        }
        tvColumnsLabel.setTextColor(pal.onSurfaceVariant)

        nameChips.forEach { chip ->
            chip.chipBackgroundColor = cslHigh
            chip.chipStrokeColor = cslOutline
            chip.chipStrokeWidth = dp(activity, 1).toFloat()
            chip.setTextColor(cslOnSurface)
        }

        listOf(btn25k, btn50k, btn100k, btn150k).forEach { btn ->
            btn.backgroundTintList = cslHigh
            btn.setTextColor(cslOnSurface)
            btn.strokeColor = cslOutline
            btn.strokeWidth = dp(activity, 1)
            btn.cornerRadius = dp(activity, 17)
        }

        val colBgStates = android.content.res.ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(pal.accentContainer, pal.containerHigh)
        )
        val colStrokeStates = android.content.res.ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(pal.accent, pal.outlineVariant)
        )
        val colTextStates = android.content.res.ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(pal.onAccentContainer, pal.onSurface)
        )
        listOf(chip30, chip50, chip70, chip100).forEach { chip ->
            chip.chipBackgroundColor = colBgStates
            chip.chipStrokeColor = colStrokeStates
            chip.chipStrokeWidth = dp(activity, 1).toFloat()
            chip.setTextColor(colTextStates)
            chip.checkedIconTint = cslOnAccentContainer
        }

        tvPreview.setTextColor(pal.accent)
        updatePreview()

        val dlg = MaterialAlertDialogBuilder(activity, R.style.KalamDialogTheme)
            .setTitle(if (existing == null) R.string.goal_dialog_create else R.string.goal_adjust_title)
            .setMessage(R.string.goal_adjust_subtitle)
            .setView(view)
            .setPositiveButton(R.string.action_commit) { _, _ ->
                val count = selectedCount()
                val target = etTarget.text.toString().replace(",", "").trim().toLongOrNull()
                    ?.coerceAtLeast(count.toLong()) ?: initialTarget.coerceAtLeast(count.toLong())
                val title = etTitle.text.toString().trim().ifEmpty { activity.getString(R.string.default_title) }
                val year = etYear.text.toString().toIntOrNull()?.coerceIn(2024, 2100) ?: 2027
                val alloc = AmountAllocator.generate(target, count)
                onSave(title, target, count, year, alloc)
            }
            .setNegativeButton(R.string.action_cancel, null)
            .create()
        dlg.show()
        dlg.window?.setBackgroundDrawable(android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(activity, 28).toFloat()
            setColor(pal.container)
            setStroke(dp(activity, 1), pal.outlineVariant)
        })
        dlg.findViewById<TextView>(androidx.appcompat.R.id.alertTitle)?.setTextColor(pal.onSurface)
        dlg.findViewById<TextView>(android.R.id.message)?.setTextColor(pal.onSurfaceVariant)
        dlg.getButton(android.content.DialogInterface.BUTTON_POSITIVE)?.setTextColor(pal.accent)
        dlg.getButton(android.content.DialogInterface.BUTTON_NEGATIVE)?.setTextColor(pal.onSurfaceVariant)
    }

    fun showSettingsSheet(
        activity: AppCompatActivity,
        state: AppState,
        onCurrency: () -> Unit,
        onTheme: (String) -> Unit,
        onLanguage: (String) -> Unit,
        onConfirmUntick: (Boolean) -> Unit,
        onReminderChanged: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
        onEditGoal: () -> Unit,
        onExportJson: () -> Unit,
        onShareJson: () -> Unit,
        onImportJson: () -> Unit,
        onSaveGallery: () -> Unit,
        onReset: () -> Unit,
        onSupportDeveloper: () -> Unit = {},
        onSavingDay: (Int) -> Unit = {},
        onPotLocation: () -> Unit = {},
        onGoalNotifs: (Boolean) -> Unit = {},
        onSnoozeTime: (Int, Int) -> Unit = { _, _ -> },
        onQuietHours: (Int, Int) -> Unit = { _, _ -> },
        onStreakNudge: (Boolean) -> Unit = {},
        onMilestoneNotifs: (Boolean) -> Unit = {},
        onAboutKudukka: () -> Unit = {},
        onAppIcon: () -> Unit = {},
        onSoundEnabled: (Boolean) -> Unit = {},
        onEditName: () -> Unit = {}
    ) {
        val dialog = BottomSheetDialog(activity, R.style.KalamBottomSheetTheme)
        val root = sheetContainer(activity)
        root.addView(sheetHandle(activity))
        root.addView(sheetTitle(activity, activity.getString(R.string.settings_title)))

        val scroll = ScrollView(activity)
        val list = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(activity, 10), 0, 0)
        }

        val s = state.settings
        val themeLabel = when (s.themeMode) {
            AppSettings.THEME_LIGHT -> activity.getString(R.string.theme_light)
            AppSettings.THEME_DARK -> activity.getString(R.string.theme_dark)
            else -> activity.getString(R.string.theme_system)
        }
        val langLabel = when (s.language) {
            AppSettings.LANG_EN -> activity.getString(R.string.language_en)
            AppSettings.LANG_ML -> activity.getString(R.string.language_ml)
            else -> activity.getString(R.string.language_system)
        }

        list.addView(settingRow(activity, activity.getString(R.string.settings_currency), s.currencyPillText()) {
            dialog.dismiss(); onCurrency()
        })
        list.addView(settingRow(activity, activity.getString(R.string.settings_theme), themeLabel) {
            dialog.dismiss()
            val items = arrayOf(
                activity.getString(R.string.theme_system),
                activity.getString(R.string.theme_light),
                activity.getString(R.string.theme_dark)
            )
            val modes = arrayOf(AppSettings.THEME_SYSTEM, AppSettings.THEME_LIGHT, AppSettings.THEME_DARK)
            MaterialAlertDialogBuilder(activity, R.style.KalamDialogTheme)
                .setTitle(R.string.theme_title)
                .setSingleChoiceItems(items, modes.indexOf(s.themeMode).coerceAtLeast(0)) { d, w ->
                    d.dismiss(); onTheme(modes[w])
                }
                .setNegativeButton(R.string.action_cancel, null)
                .show()
        })
        list.addView(settingRow(activity, activity.getString(R.string.settings_language), langLabel) {
            dialog.dismiss()
            val items = arrayOf(
                activity.getString(R.string.language_system),
                activity.getString(R.string.language_en),
                activity.getString(R.string.language_ml)
            )
            val langs = arrayOf(AppSettings.LANG_SYSTEM, AppSettings.LANG_EN, AppSettings.LANG_ML)
            MaterialAlertDialogBuilder(activity, R.style.KalamDialogTheme)
                .setTitle(R.string.language_title)
                .setSingleChoiceItems(items, langs.indexOf(s.language).coerceAtLeast(0)) { d, w ->
                    d.dismiss(); onLanguage(langs[w])
                }
                .setNegativeButton(R.string.action_cancel, null)
                .show()
        })

        // Your name (used in Home time-of-day greeting)
        val nameSub = s.userName.ifBlank { activity.getString(R.string.settings_your_name_unset) }
        list.addView(settingRow(activity, activity.getString(R.string.settings_your_name), nameSub) {
            dialog.dismiss(); onEditName()
        })

        // Confirm before unticking switch
        list.addView(switchRow(
            activity,
            activity.getString(R.string.settings_confirm_untick),
            activity.getString(R.string.settings_confirm_untick_sub),
            s.confirmUntick
        ) { checked -> onConfirmUntick(checked) })

        // Sound effects switch (default ON)
        list.addView(switchRow(
            activity,
            activity.getString(R.string.settings_sound_effects),
            activity.getString(R.string.settings_sound_effects_sub),
            s.soundEnabled
        ) { checked -> onSoundEnabled(checked) })

        // Daily reminder switch + time picker
        val reminderSub = if (s.reminderEnabled) {
            activity.getString(
                R.string.settings_reminder_at,
                String.format(Locale.getDefault(), "%02d:%02d", s.reminderHour, s.reminderMinute)
            )
        } else {
            activity.getString(R.string.settings_reminder_off)
        }
        list.addView(switchRow(
            activity,
            activity.getString(R.string.settings_reminder),
            reminderSub,
            s.reminderEnabled
        ) { checked ->
            dialog.dismiss()
            if (checked) {
                TimePickerDialog(
                    activity,
                    { _, hourOfDay, minute -> onReminderChanged(true, hourOfDay, minute) },
                    s.reminderHour,
                    s.reminderMinute,
                    false
                ).show()
            } else {
                onReminderChanged(false, s.reminderHour, s.reminderMinute)
            }
        })

        list.addView(settingRow(activity, activity.getString(R.string.settings_edit_goal), state.activeGoal.title) {
            dialog.dismiss(); onEditGoal()
        })
        list.addView(settingRow(activity, activity.getString(R.string.settings_save_gallery), null) {
            dialog.dismiss(); onSaveGallery()
        })
        list.addView(settingRow(activity, activity.getString(R.string.settings_export_json), null) {
            dialog.dismiss(); onExportJson()
        })
        list.addView(settingRow(activity, activity.getString(R.string.settings_share_json), null) {
            dialog.dismiss(); onShareJson()
        })
        list.addView(settingRow(activity, activity.getString(R.string.settings_import_json), null) {
            dialog.dismiss(); onImportJson()
        })
        list.addView(settingRow(activity, activity.getString(R.string.settings_reset_goal), null) {
            dialog.dismiss(); onReset()
        })
        list.addView(settingRow(
            activity,
            activity.getString(R.string.settings_saving_day),
            dayName(activity, com.kalam100.app.data.HabitCalculator.effectiveSavingDay(state.activeGoal, s))
        ) {
            dialog.dismiss()
            showSavingDayPicker(activity, s.savingDayOfWeek) { day -> onSavingDay(day) }
        })
        list.addView(switchRow(
            activity,
            activity.getString(R.string.settings_goal_notifs),
            activity.getString(R.string.settings_goal_notifs_sub),
            state.activeGoal.notificationsEnabled
        ) { checked -> onGoalNotifs(checked) })
        list.addView(settingRow(
            activity,
            activity.getString(R.string.settings_snooze_time),
            String.format(Locale.getDefault(), "%02d:%02d", s.snoozeHour, s.snoozeMinute)
        ) {
            dialog.dismiss()
            TimePickerDialog(
                activity,
                { _, h, m -> onSnoozeTime(h, m) },
                s.snoozeHour,
                s.snoozeMinute,
                false
            ).show()
        })
        list.addView(settingRow(
            activity,
            activity.getString(R.string.settings_quiet_hours),
            activity.getString(R.string.settings_quiet_hours_range, s.quietStartHour, s.quietEndHour)
        ) {
            dialog.dismiss()
            val hours = (0..23).map { String.format(Locale.getDefault(), "%02d:00", it) }.toTypedArray()
            MaterialAlertDialogBuilder(activity, R.style.KalamDialogTheme)
                .setTitle(R.string.settings_quiet_start_title)
                .setSingleChoiceItems(hours, s.quietStartHour.coerceIn(0, 23)) { d1, startH ->
                    d1.dismiss()
                    MaterialAlertDialogBuilder(activity, R.style.KalamDialogTheme)
                        .setTitle(R.string.settings_quiet_end_title)
                        .setSingleChoiceItems(hours, s.quietEndHour.coerceIn(0, 23)) { d2, endH ->
                            d2.dismiss()
                            onQuietHours(startH, endH)
                        }
                        .setNegativeButton(R.string.action_cancel, null)
                        .show()
                }
                .setNegativeButton(R.string.action_cancel, null)
                .show()
        })
        list.addView(switchRow(
            activity,
            activity.getString(R.string.settings_streak_nudge),
            activity.getString(R.string.settings_streak_nudge_sub),
            s.streakNudgeEnabled
        ) { checked -> onStreakNudge(checked) })
        list.addView(switchRow(
            activity,
            activity.getString(R.string.settings_milestone_notifs),
            activity.getString(R.string.settings_milestone_notifs_sub),
            s.milestoneNotifEnabled
        ) { checked -> onMilestoneNotifs(checked) })
        list.addView(settingRow(
            activity,
            activity.getString(R.string.support_row_title),
            activity.getString(R.string.support_row_sub)
        ) {
            dialog.dismiss(); onSupportDeveloper()
        })
        list.addView(settingRow(
            activity,
            activity.getString(R.string.settings_about_title),
            activity.getString(R.string.settings_about_sub)
        ) {
            dialog.dismiss(); onAboutKudukka()
        })

        list.addView(TextView(activity).apply {
            text = activity.getString(R.string.settings_backup_note)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(dp(activity, 6), dp(activity, 10), dp(activity, 6), dp(activity, 6))
        })

        scroll.addView(list)
        root.addView(scroll)
        dialog.setContentView(root)
        dialog.show()
    }

    fun showAppearanceSheet(
        activity: AppCompatActivity,
        state: AppState,
        onAccentSelected: (accentId: String, label: String) -> Unit,
        onThemeSelected: (themeMode: String) -> Unit,
        onIconSelected: (iconId: String, label: String) -> Unit = { _, _ -> }
    ) {
        val dialog = BottomSheetDialog(activity, R.style.KalamBottomSheetTheme)
        val root = sheetContainer(activity)
        root.addView(sheetHandle(activity))
        root.addView(sheetTitle(activity, activity.getString(R.string.action_appearance)))

        val scroll = ScrollView(activity)
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }

        body.addView(TextView(activity).apply {
            text = activity.getString(R.string.appearance_subtitle)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(0, dp(activity, 2), 0, dp(activity, 14))
        })

        body.addView(TextView(activity).apply {
            text = activity.getString(R.string.appearance_color_label).uppercase(Locale.getDefault())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(dp(activity, 4), 0, 0, dp(activity, 8))
        })

        val options = listOf(
            Triple(AppSettings.ACCENT_GREEN, activity.getString(R.string.appearance_green), activity.getString(R.string.appearance_green_sub)),
            Triple(AppSettings.ACCENT_RED, activity.getString(R.string.appearance_red), activity.getString(R.string.appearance_red_sub)),
            Triple(AppSettings.ACCENT_PURPLE, activity.getString(R.string.appearance_purple), activity.getString(R.string.appearance_purple_sub)),
            Triple(AppSettings.ACCENT_BURGUNDY, activity.getString(R.string.appearance_burgundy), activity.getString(R.string.appearance_burgundy_sub))
        )

        options.forEach { (id, label, sub) ->
            val selected = state.settings.accentTheme.equals(id, ignoreCase = true)
            val swatchFill = KalamColors.swatchColor(activity, id)
            val swatchBg = KalamColors.swatchContainerColor(activity, id)

            val card = makeTonalCard(activity, selected).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(activity, 9) }
            }
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 12))
            }

            // Concentric color swatch dot
            val outerSwatch = android.widget.FrameLayout(activity).apply {
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(swatchBg)
                    setStroke(dp(activity, 2), swatchFill)
                }
                layoutParams = LinearLayout.LayoutParams(dp(activity, 38), dp(activity, 38)).apply {
                    marginEnd = dp(activity, 12)
                }
            }
            outerSwatch.addView(View(activity).apply {
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(swatchFill)
                }
                layoutParams = android.widget.FrameLayout.LayoutParams(dp(activity, 20), dp(activity, 20), Gravity.CENTER)
            })

            val col = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(activity).apply {
                text = label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(if (selected) KalamColors.onPositiveContainer(activity) else KalamColors.onSurface(activity))
            })
            col.addView(TextView(activity).apply {
                text = sub
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(if (selected) KalamColors.onPositiveContainer(activity) else KalamColors.onSurfaceVariant(activity))
            })

            val check = TextView(activity).apply {
                text = if (selected) "✓" else ""
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(swatchFill)
            }

            row.addView(outerSwatch)
            row.addView(col)
            row.addView(check)
            card.addView(row)
            card.setOnClickListener {
                it.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                onAccentSelected(id, label)
                dialog.dismiss()
            }
            body.addView(card)
        }

        // Quick Brightness pills: System / Light / Dark
        body.addView(TextView(activity).apply {
            text = activity.getString(R.string.appearance_mode_label).uppercase(Locale.getDefault())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(dp(activity, 4), dp(activity, 10), 0, dp(activity, 8))
        })

        val modesRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val modeItems = listOf(
            AppSettings.THEME_SYSTEM to activity.getString(R.string.theme_system).substringBefore(" "),
            AppSettings.THEME_LIGHT to activity.getString(R.string.theme_light),
            AppSettings.THEME_DARK to activity.getString(R.string.theme_dark)
        )
        modeItems.forEachIndexed { idx, (mode, label) ->
            val active = state.settings.themeMode == mode
            modesRow.addView(MaterialButton(activity).apply {
                text = label
                isAllCaps = false
                elevation = 0f
                cornerRadius = dp(activity, 18)
                setTextColor(if (active) KalamColors.onPositive(activity) else KalamColors.onSurface(activity))
                backgroundTintList = android.content.res.ColorStateList.valueOf(
                    if (active) KalamColors.positive(activity) else KalamColors.surfaceContainerHigh(activity)
                )
                layoutParams = LinearLayout.LayoutParams(0, dp(activity, 42), 1f).apply {
                    if (idx < modeItems.lastIndex) marginEnd = dp(activity, 8)
                }
                setOnClickListener {
                    it.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                    dialog.dismiss()
                    onThemeSelected(mode)
                }
            })
        }
        body.addView(modesRow)

        // App icon section grouped right inside Appearance
        body.addView(TextView(activity).apply {
            text = activity.getString(R.string.settings_app_icon).uppercase(Locale.getDefault())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(dp(activity, 4), dp(activity, 16), 0, dp(activity, 4))
        })
        body.addView(TextView(activity).apply {
            text = activity.getString(R.string.app_icon_note)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(dp(activity, 4), 0, dp(activity, 4), dp(activity, 10))
        })
        body.addView(buildAppIconGrid(activity, state.settings.appIcon) { iconId, label ->
            dialog.dismiss()
            onIconSelected(iconId, label)
        })

        scroll.addView(body)
        root.addView(scroll)
        dialog.setContentView(root)
        dialog.show()
    }

    private fun sheetContainer(activity: AppCompatActivity): LinearLayout =
        LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val r = dp(activity, 28).toFloat()
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setColor(KalamColors.surfaceContainer(activity))
                setStroke(dp(activity, 1), KalamColors.outlineVariant(activity))
            }
            setPadding(dp(activity, 20), dp(activity, 12), dp(activity, 20), dp(activity, 20))
        }

    private fun sheetHandle(activity: AppCompatActivity): View =
        View(activity).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(activity, 4).toFloat()
                setColor(KalamColors.outlineVariant(activity))
            }
            layoutParams = LinearLayout.LayoutParams(dp(activity, 40), dp(activity, 4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(activity, 14)
            }
        }

    private fun sheetTitle(activity: AppCompatActivity, text: String): TextView =
        TextView(activity).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(KalamColors.onSurface(activity))
        }

    private fun makeTonalCard(activity: AppCompatActivity, highlighted: Boolean): MaterialCardView =
        MaterialCardView(activity).apply {
            radius = dp(activity, 20).toFloat()
            cardElevation = 0f
            strokeWidth = dp(activity, 1)
            setCardBackgroundColor(if (highlighted) KalamColors.positiveContainer(activity) else KalamColors.surfaceContainerHigh(activity))
            strokeColor = if (highlighted) KalamColors.positiveRim(activity) else KalamColors.outlineVariant(activity)
            isClickable = true
            isFocusable = true
        }

    private fun settingRow(
        activity: AppCompatActivity,
        title: String,
        value: String?,
        onClick: () -> Unit
    ): View {
        val card = makeTonalCard(activity, false).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(activity, 8) }
        }
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(activity, 16), dp(activity, 14), dp(activity, 16), dp(activity, 14))
        }
        row.addView(TextView(activity).apply {
            text = title
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(KalamColors.onSurface(activity))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (!value.isNullOrBlank()) {
            row.addView(TextView(activity).apply {
                text = value
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setTextColor(KalamColors.onSurfaceVariant(activity))
            })
        }
        card.addView(row)
        card.setOnClickListener { onClick() }
        return card
    }

    private fun switchRow(
        activity: AppCompatActivity,
        title: String,
        subtitle: String,
        initial: Boolean,
        onToggle: (Boolean) -> Unit
    ): View {
        val card = makeTonalCard(activity, false).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(activity, 8) }
        }
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(activity, 16), dp(activity, 10), dp(activity, 12), dp(activity, 10))
        }
        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        col.addView(TextView(activity).apply {
            text = title
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(KalamColors.onSurface(activity))
        })
        col.addView(TextView(activity).apply {
            text = subtitle
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(KalamColors.onSurfaceVariant(activity))
        })
        val sw = MaterialSwitch(activity).apply {
            isChecked = initial
            setOnCheckedChangeListener { _, isChecked -> onToggle(isChecked) }
        }
        row.addView(col)
        row.addView(sw)
        card.addView(row)
        card.setOnClickListener { sw.toggle() }
        return card
    }

    private fun statRow(
        activity: AppCompatActivity,
        label1: String, value1: String, highlight1: Boolean,
        label2: String, value2: String, highlight2: Boolean
    ): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(activity, 10) }

        fun cell(label: String, value: String, hi: Boolean, marginEnd: Int): MaterialCardView =
            makeTonalCard(activity, hi).apply {
                isClickable = false
                isFocusable = false
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    this.marginEnd = marginEnd
                }
                addView(LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 12))
                    addView(TextView(activity).apply {
                        text = label
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        setTextColor(if (hi) KalamColors.onPositiveContainer(activity) else KalamColors.onSurfaceVariant(activity))
                    })
                    addView(TextView(activity).apply {
                        text = value
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        setTextColor(if (hi) KalamColors.onPositiveContainer(activity) else KalamColors.onSurface(activity))
                        setPadding(0, dp(activity, 3), 0, 0)
                    })
                })
            }

        addView(cell(label1, value1, highlight1, dp(activity, 8)))
        addView(cell(label2, value2, highlight2, 0))
    }

    private fun miniTextAction(activity: AppCompatActivity, label: String, onClick: () -> Unit): TextView =
        TextView(activity).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(KalamColors.positive(activity))
            setPadding(0, dp(activity, 4), dp(activity, 18), dp(activity, 4))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

    private fun emptyMessage(activity: AppCompatActivity, text: String): TextView =
        TextView(activity).apply {
            this.text = text
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(dp(activity, 12), dp(activity, 28), dp(activity, 12), dp(activity, 28))
        }

    const val DEVELOPER_UPI_ID = "abiabdulkhader-7@oksbi"
    private const val DEVELOPER_UPI_URI =
        "upi://pay?pa=abiabdulkhader-7@oksbi&pn=Kudukka%20Developer&am=100&cu=INR"

    fun showGoalCompleteSheet(
        activity: AppCompatActivity,
        goal: GoalBoard,
        settings: AppSettings,
        stats: BoardStats,
        onShareAchievement: () -> Unit,
        onStartNewGoal: () -> Unit,
        onMessage: (String) -> Unit
    ) {
        val dialog = BottomSheetDialog(activity, R.style.KalamBottomSheetTheme)
        val root = sheetContainer(activity)
        root.addView(sheetHandle(activity))

        val scroll = ScrollView(activity).apply { isFillViewport = false }
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(activity, 4), 0, dp(activity, 8))
        }

        val motion = ValueAnimator.areAnimatorsEnabled()
        val pot = KudukkaPotView(activity).apply {
            contentDescription = activity.getString(R.string.a11y_complete_pot)
            setProgress(1f, animate = false)
            if (motion) post { celebrateMilestone() }
        }
        content.addView(pot, LinearLayout.LayoutParams(dp(activity, 92), dp(activity, 92)).apply {
            bottomMargin = dp(activity, 6)
        })

        content.addView(TextView(activity).apply {
            text = activity.getString(R.string.complete_title)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(KalamColors.tickFill(activity))
        })

        content.addView(TextView(activity).apply {
            text = activity.getString(R.string.complete_subtitle, goal.title)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(dp(activity, 12), dp(activity, 4), dp(activity, 12), dp(activity, 14))
        })

        val savedStr = MoneyFormatter.format(goal.totalSaved(), settings.currencySymbol, settings.currencyCode)
        val boxesStr = "${goal.checkedCount()}/${goal.boxCount}"
        val daysValue = if (stats.daysTaken <= 1) {
            activity.getString(R.string.complete_day_one)
        } else {
            activity.getString(R.string.complete_days_value, stats.daysTaken)
        }
        val bestStreakValue = if (stats.bestStreakDays <= 1) {
            activity.getString(R.string.complete_day_one)
        } else {
            activity.getString(R.string.complete_days_value, stats.bestStreakDays)
        }

        content.addView(statRow(
            activity,
            activity.getString(R.string.complete_stat_saved), savedStr, true,
            activity.getString(R.string.complete_stat_boxes), boxesStr, false
        ))
        content.addView(statRow(
            activity,
            activity.getString(R.string.complete_stat_days), daysValue, false,
            activity.getString(R.string.complete_stat_streak), bestStreakValue, false
        ))

        val shareBtn = MaterialButton(activity).apply {
            text = activity.getString(R.string.complete_share_achievement)
            contentDescription = activity.getString(R.string.complete_share_achievement)
            isAllCaps = false
            cornerRadius = dp(activity, 24)
            minimumHeight = dp(activity, 48)
            backgroundTintList = ColorStateList.valueOf(KalamColors.tickFill(activity))
            setTextColor(KalamColors.onTick(activity))
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                dialog.dismiss()
                onShareAchievement()
            }
        }
        content.addView(shareBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(activity, 14)
        })

        val newGoalBtn = MaterialButton(
            activity,
            null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle
        ).apply {
            text = activity.getString(R.string.complete_start_new_goal)
            contentDescription = activity.getString(R.string.complete_start_new_goal)
            isAllCaps = false
            cornerRadius = dp(activity, 24)
            minimumHeight = dp(activity, 46)
            strokeColor = ColorStateList.valueOf(KalamColors.outlineVariant(activity))
            setTextColor(KalamColors.onSurface(activity))
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                dialog.dismiss()
                onStartNewGoal()
            }
        }
        content.addView(newGoalBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(activity, 8)
        })

        val closeBtn = MaterialButton(
            activity,
            null,
            com.google.android.material.R.attr.borderlessButtonStyle
        ).apply {
            text = activity.getString(R.string.complete_close)
            contentDescription = activity.getString(R.string.complete_close)
            isAllCaps = false
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setOnClickListener { dialog.dismiss() }
        }
        content.addView(closeBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(activity, 2)
        })

        // Gentle divider before optional developer support card
        content.addView(View(activity).apply {
            setBackgroundColor(KalamColors.outlineVariant(activity))
            alpha = 0.6f
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(activity, 1)).apply {
            topMargin = dp(activity, 10)
            bottomMargin = dp(activity, 14)
        })

        content.addView(buildSupportDeveloperCard(activity, onMessage))

        scroll.addView(content)
        root.addView(scroll)
        dialog.setContentView(root)
        dialog.setOnShowListener {
            root.announceForAccessibility(
                activity.getString(R.string.a11y_complete_announce, goal.title, savedStr, goal.boxCount)
            )
            if (motion) {
                content.alpha = 0.85f
                content.scaleX = 0.96f
                content.scaleY = 0.96f
                content.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260L).start()
            }
        }
        dialog.show()
    }

    fun showSupportDeveloperSheet(
        activity: AppCompatActivity,
        onMessage: (String) -> Unit
    ) {
        val dialog = BottomSheetDialog(activity, R.style.KalamBottomSheetTheme)
        val root = sheetContainer(activity)
        root.addView(sheetHandle(activity))
        root.addView(sheetTitle(activity, activity.getString(R.string.support_row_title)))

        val scroll = ScrollView(activity)
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(activity, 12), 0, dp(activity, 6))
        }
        body.addView(buildSupportDeveloperCard(activity, onMessage))

        val closeBtn = MaterialButton(
            activity,
            null,
            com.google.android.material.R.attr.borderlessButtonStyle
        ).apply {
            text = activity.getString(R.string.complete_close)
            contentDescription = activity.getString(R.string.complete_close)
            isAllCaps = false
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setOnClickListener { dialog.dismiss() }
        }
        body.addView(closeBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(activity, 8)
        })

        scroll.addView(body)
        root.addView(scroll)
        dialog.setContentView(root)
        dialog.show()
    }

    private fun buildSupportDeveloperCard(
        activity: AppCompatActivity,
        onMessage: (String) -> Unit
    ): MaterialCardView {
        val pal = KalamColors.current(activity)
        val card = MaterialCardView(activity).apply {
            radius = dp(activity, 24).toFloat()
            cardElevation = 0f
            strokeWidth = dp(activity, 1)
            setCardBackgroundColor(KalamColors.surfaceContainerHigh(activity))
            strokeColor = KalamColors.outlineVariant(activity)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val inner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 16), dp(activity, 14), dp(activity, 16), dp(activity, 14))
        }

        inner.addView(TextView(activity).apply {
            text = activity.getString(R.string.support_card_title)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(KalamColors.onSurface(activity))
        })

        inner.addView(TextView(activity).apply {
            text = activity.getString(R.string.support_card_body)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(0, dp(activity, 4), 0, dp(activity, 10))
        })

        val upiRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(KalamColors.surface(activity))
            setPadding(dp(activity, 12), dp(activity, 8), dp(activity, 8), dp(activity, 8))
        }
        val upiTextCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(activity).apply {
                text = activity.getString(R.string.support_upi_label)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                setTextColor(KalamColors.onSurfaceVariant(activity))
            })
            addView(TextView(activity).apply {
                text = DEVELOPER_UPI_ID
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                typeface = Typeface.MONOSPACE
                setTextColor(KalamColors.onSurface(activity))
                setTextIsSelectable(true)
            })
        }
        upiRow.addView(upiTextCol)

        val copyBtn = MaterialButton(
            activity,
            null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle
        ).apply {
            text = activity.getString(R.string.support_copy)
            contentDescription = activity.getString(R.string.a11y_support_copy, DEVELOPER_UPI_ID)
            isAllCaps = false
            cornerRadius = dp(activity, 18)
            minimumHeight = dp(activity, 36)
            setPadding(dp(activity, 12), 0, dp(activity, 12), 0)
            strokeColor = ColorStateList.valueOf(pal.accent)
            setTextColor(pal.accent)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                copyUpiId(activity, DEVELOPER_UPI_ID)
                onMessage(activity.getString(R.string.support_copied, DEVELOPER_UPI_ID))
            }
        }
        upiRow.addView(copyBtn)
        inner.addView(upiRow)

        val payBtn = MaterialButton(activity).apply {
            text = activity.getString(R.string.support_pay_upi)
            contentDescription = activity.getString(R.string.a11y_support_pay, DEVELOPER_UPI_ID)
            isAllCaps = false
            cornerRadius = dp(activity, 22)
            minimumHeight = dp(activity, 44)
            backgroundTintList = ColorStateList.valueOf(pal.accent)
            setTextColor(pal.onAccent)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                openUpiPayment(activity, onMessage)
            }
        }
        inner.addView(payBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(activity, 10)
        })

        inner.addView(TextView(activity).apply {
            text = activity.getString(R.string.support_optional_note)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(0, dp(activity, 8), 0, 0)
        })

        card.addView(inner)
        return card
    }

    private fun copyUpiId(activity: AppCompatActivity, upiId: String) {
        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("Kudukka Developer UPI", upiId))
    }

    private fun openUpiPayment(activity: AppCompatActivity, onMessage: (String) -> Unit) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(DEVELOPER_UPI_URI))
        try {
            activity.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            copyUpiId(activity, DEVELOPER_UPI_ID)
            onMessage(activity.getString(R.string.support_no_upi_app, DEVELOPER_UPI_ID))
        } catch (_: SecurityException) {
            copyUpiId(activity, DEVELOPER_UPI_ID)
            onMessage(activity.getString(R.string.support_no_upi_app, DEVELOPER_UPI_ID))
        }
    }

    fun dayName(activity: AppCompatActivity, dayOfWeek: Int): String = when (dayOfWeek) {
        java.util.Calendar.MONDAY -> activity.getString(R.string.day_mon)
        java.util.Calendar.TUESDAY -> activity.getString(R.string.day_tue)
        java.util.Calendar.WEDNESDAY -> activity.getString(R.string.day_wed)
        java.util.Calendar.THURSDAY -> activity.getString(R.string.day_thu)
        java.util.Calendar.FRIDAY -> activity.getString(R.string.day_fri)
        java.util.Calendar.SATURDAY -> activity.getString(R.string.day_sat)
        else -> activity.getString(R.string.day_sun)
    }

    fun potLocationLabel(activity: AppCompatActivity, tag: String): String = when (tag) {
        com.kalam100.app.data.HabitCalculator.TAG_BANK -> activity.getString(R.string.pot_tag_bank)
        com.kalam100.app.data.HabitCalculator.TAG_CASH -> activity.getString(R.string.pot_tag_cash)
        com.kalam100.app.data.HabitCalculator.TAG_RD -> activity.getString(R.string.pot_tag_rd)
        com.kalam100.app.data.HabitCalculator.TAG_OTHER -> activity.getString(R.string.pot_tag_other)
        else -> activity.getString(R.string.pot_tag_none)
    }

    fun showSavingDayPicker(
        activity: AppCompatActivity,
        currentDay: Int,
        onSelected: (Int) -> Unit
    ) {
        val days = com.kalam100.app.data.HabitCalculator.ORDERED_SAVING_DAYS
        val labels = days.map { dayName(activity, it) }.toTypedArray()
        val checked = days.indexOf(currentDay).coerceAtLeast(days.indexOf(java.util.Calendar.FRIDAY))
        MaterialAlertDialogBuilder(activity, R.style.KalamDialogTheme)
            .setTitle(R.string.settings_saving_day_title)
            .setSingleChoiceItems(labels, checked) { d, which ->
                d.dismiss()
                onSelected(days[which])
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    fun showPotLocationDialog(
        activity: AppCompatActivity,
        goal: GoalBoard,
        onSave: (tag: String, note: String) -> Unit
    ) {
        val tags = listOf(
            "" to activity.getString(R.string.pot_tag_none),
            com.kalam100.app.data.HabitCalculator.TAG_BANK to activity.getString(R.string.pot_tag_bank),
            com.kalam100.app.data.HabitCalculator.TAG_CASH to activity.getString(R.string.pot_tag_cash),
            com.kalam100.app.data.HabitCalculator.TAG_RD to activity.getString(R.string.pot_tag_rd),
            com.kalam100.app.data.HabitCalculator.TAG_OTHER to activity.getString(R.string.pot_tag_other)
        )
        var selectedTag = goal.potLocationTag
        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 10), dp(activity, 20), dp(activity, 4))
        }
        val chipGroup = ChipGroup(activity).apply {
            isSingleSelection = true
            isSelectionRequired = true
        }
        val pal = KalamColors.current(activity)
        tags.forEach { (id, label) ->
            val chip = Chip(activity).apply {
                text = label
                isCheckable = true
                isChecked = id == selectedTag
                setOnClickListener { selectedTag = id }
                chipStrokeColor = ColorStateList.valueOf(KalamColors.outlineVariant(activity))
                setTextColor(KalamColors.onSurface(activity))
                chipBackgroundColor = ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(pal.accentContainer, KalamColors.surfaceContainerHigh(activity))
                )
            }
            chipGroup.addView(chip)
        }
        container.addView(chipGroup)

        val noteInput = EditText(activity).apply {
            hint = activity.getString(R.string.pot_note_hint)
            setText(goal.potLocationNote)
            setTextColor(KalamColors.onSurface(activity))
            setHintTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(dp(activity, 8), dp(activity, 12), dp(activity, 8), dp(activity, 12))
        }
        container.addView(noteInput, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(activity, 10)
        })

        MaterialAlertDialogBuilder(activity, R.style.KalamDialogTheme)
            .setTitle(R.string.pot_where_title)
            .setView(container)
            .setPositiveButton(R.string.action_save) { _, _ ->
                onSave(selectedTag, noteInput.text?.toString().orEmpty().trim())
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    fun showPotCheckDialog(
        activity: AppCompatActivity,
        goal: GoalBoard,
        settings: AppSettings,
        onMatches: () -> Unit,
        onAdjustNote: (String) -> Unit
    ) {
        val savedStr = MoneyFormatter.format(goal.totalSaved(), settings.currencySymbol, settings.currencyCode)
        val input = EditText(activity).apply {
            hint = activity.getString(R.string.pot_note_hint)
            setText(goal.lastPotCheckNote)
            setTextColor(KalamColors.onSurface(activity))
            setHintTextColor(KalamColors.onSurfaceVariant(activity))
        }
        val wrap = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 6), dp(activity, 20), dp(activity, 4))
            addView(TextView(activity).apply {
                text = activity.getString(R.string.pot_check_message, savedStr)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTextColor(KalamColors.onSurface(activity))
                setPadding(0, 0, 0, dp(activity, 8))
            })
            addView(input)
        }
        MaterialAlertDialogBuilder(activity, R.style.KalamDialogTheme)
            .setTitle(R.string.pot_check_title)
            .setView(wrap)
            .setPositiveButton(R.string.pot_check_matches) { _, _ -> onMatches() }
            .setNeutralButton(R.string.pot_check_adjust) { _, _ ->
                onAdjustNote(input.text?.toString().orEmpty().trim())
            }
            .setNegativeButton(R.string.pot_check_later, null)
            .show()
    }

    fun showWelcomeDialog(
        activity: AppCompatActivity,
        state: AppState,
        isAboutMode: Boolean,
        versionName: String,
        versionCode: Int,
        onLanguageSwitch: (String) -> Unit,
        onStartSaving: () -> Unit
    ) {
        val dialog = android.app.Dialog(activity, android.R.style.Theme_Material_NoActionBar)
        dialog.setCancelable(isAboutMode)
        dialog.setCanceledOnTouchOutside(false)

        val frame = android.widget.FrameLayout(activity).apply {
            setBackgroundColor(KalamColors.surface(activity))
        }
        val aurora = AuroraBackdropView(activity).apply {
            setProgress(0.62f)
        }
        frame.addView(
            aurora,
            android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val scroll = ScrollView(activity).apply { isFillViewport = true }
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(activity, 24), dp(activity, 40), dp(activity, 24), dp(activity, 28))
        }

        // Top row: version chip (About mode) + EN / മലയാളം toggle
        val topRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        topRow.addView(TextView(activity).apply {
            text = if (isAboutMode) activity.getString(R.string.welcome_version, versionName, versionCode) else ""
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val currentLang = state.settings.language
        val isMl = currentLang == AppSettings.LANG_ML
        val pal = KalamColors.current(activity)
        val langToggle = MaterialButton(
            activity,
            null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle
        ).apply {
            text = if (isMl) "EN" else "മലയാളം"
            contentDescription = activity.getString(
                if (isMl) R.string.a11y_welcome_lang_en else R.string.a11y_welcome_lang_ml
            )
            isAllCaps = false
            cornerRadius = dp(activity, 20)
            minimumHeight = dp(activity, 36)
            setPadding(dp(activity, 14), 0, dp(activity, 14), 0)
            strokeColor = ColorStateList.valueOf(KalamColors.outlineVariant(activity))
            setTextColor(KalamColors.onSurface(activity))
            setOnClickListener {
                dialog.dismiss()
                onLanguageSwitch(if (isMl) AppSettings.LANG_EN else AppSettings.LANG_ML)
            }
        }
        topRow.addView(langToggle)
        body.addView(topRow)

        val motion = ValueAnimator.areAnimatorsEnabled()
        val pot = KudukkaPotView(activity).apply {
            contentDescription = activity.getString(R.string.a11y_welcome_pot)
            setProgress(0.62f, animate = motion)
            if (motion) postDelayed({ celebrateMilestone() }, 240L)
        }
        body.addView(pot, LinearLayout.LayoutParams(dp(activity, 132), dp(activity, 132)).apply {
            topMargin = dp(activity, 24)
            bottomMargin = dp(activity, 16)
        })

        body.addView(TextView(activity).apply {
            text = activity.getString(R.string.welcome_title)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 34f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(KalamColors.onSurface(activity))
        })
        body.addView(TextView(activity).apply {
            text = activity.getString(R.string.welcome_title_ml)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(KalamColors.tickFill(activity))
            setPadding(0, dp(activity, 2), 0, dp(activity, 10))
        })
        body.addView(TextView(activity).apply {
            text = activity.getString(R.string.welcome_promise)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(dp(activity, 8), 0, dp(activity, 8), dp(activity, 24))
        })

        // 100% Offline Guarantee Card
        val card = MaterialCardView(activity).apply {
            radius = dp(activity, 28).toFloat()
            cardElevation = 0f
            strokeWidth = dp(activity, 1)
            setCardBackgroundColor(KalamColors.surfaceContainer(activity))
            strokeColor = KalamColors.tickContainerStroke(activity)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val cardInner = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 20), dp(activity, 18), dp(activity, 20), dp(activity, 18))
        }
        cardInner.addView(TextView(activity).apply {
            text = activity.getString(R.string.welcome_offline_title)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(KalamColors.tickFill(activity))
        })
        cardInner.addView(TextView(activity).apply {
            text = activity.getString(R.string.welcome_offline_sub)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(0, dp(activity, 4), 0, dp(activity, 12))
        })
        listOf(
            R.string.welcome_point_1,
            R.string.welcome_point_2,
            R.string.welcome_point_3
        ).forEach { resId ->
            cardInner.addView(TextView(activity).apply {
                text = "✓  ${activity.getString(resId)}"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(KalamColors.onSurface(activity))
                setPadding(0, dp(activity, 4), 0, dp(activity, 4))
            })
        }
        cardInner.addView(TextView(activity).apply {
            text = activity.getString(R.string.welcome_exception_note)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(0, dp(activity, 12), 0, 0)
        })
        card.addView(cardInner)
        body.addView(card)

        // Spacer
        body.addView(View(activity).apply {
            minimumHeight = dp(activity, 20)
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        ))

        val cta = MaterialButton(activity).apply {
            text = activity.getString(if (isAboutMode) R.string.complete_close else R.string.welcome_start_btn)
            contentDescription = text
            isAllCaps = false
            cornerRadius = dp(activity, 26)
            minimumHeight = dp(activity, 52)
            backgroundTintList = ColorStateList.valueOf(pal.accent)
            setTextColor(pal.onAccent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                dialog.dismiss()
                if (!isAboutMode) onStartSaving()
            }
        }
        body.addView(cta, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        scroll.addView(body)
        frame.addView(scroll)
        dialog.setContentView(frame)
        dialog.window?.setLayout(
            android.view.WindowManager.LayoutParams.MATCH_PARENT,
            android.view.WindowManager.LayoutParams.MATCH_PARENT
        )
        dialog.show()
    }

    fun showAppIconSheet(
        activity: AppCompatActivity,
        currentIconId: String,
        onSelected: (iconId: String, label: String) -> Unit
    ) {
        val dialog = BottomSheetDialog(activity, R.style.KalamBottomSheetTheme)
        val root = sheetContainer(activity)
        root.addView(sheetHandle(activity))
        root.addView(sheetTitle(activity, activity.getString(R.string.app_icon_title)))

        root.addView(TextView(activity).apply {
            text = activity.getString(R.string.app_icon_note)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(0, dp(activity, 2), 0, dp(activity, 12))
        })

        val scroll = ScrollView(activity)
        scroll.addView(buildAppIconGrid(activity, currentIconId) { iconId, label ->
            dialog.dismiss()
            onSelected(iconId, label)
        })
        root.addView(scroll)
        dialog.setContentView(root)
        dialog.show()
    }

    private fun buildAppIconGrid(
        activity: AppCompatActivity,
        currentIconId: String,
        onSelected: (iconId: String, label: String) -> Unit
    ): LinearLayout {
        val gridWrap = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(activity, 8))
        }

        val options = com.kalam100.app.data.AppIconCatalog.pickerOptions
        val selectedId = com.kalam100.app.data.AppIconCatalog.validOrDefault(currentIconId)
        val columns = 4
        var row: LinearLayout? = null

        options.forEachIndexed { idx, opt ->
            if (idx % columns == 0) {
                row = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(activity, 10)
                    }
                }
                gridWrap.addView(row)
            }

            val isSelected = if (opt.id == com.kalam100.app.data.AppIconCatalog.DEFAULT_ID) {
                com.kalam100.app.data.AppIconCatalog.isSameAsDefault(selectedId)
            } else {
                opt.id == selectedId
            }
            val label = if (opt.number == 0) {
                activity.getString(R.string.app_icon_default)
            } else {
                activity.getString(R.string.app_icon_label, opt.number)
            }

            val cell = MaterialCardView(activity).apply {
                radius = dp(activity, 20).toFloat()
                cardElevation = 0f
                strokeWidth = dp(activity, if (isSelected) 2 else 1)
                strokeColor = if (isSelected) KalamColors.tickFill(activity) else KalamColors.outlineVariant(activity)
                setCardBackgroundColor(
                    if (isSelected) KalamColors.tickContainer(activity)
                    else KalamColors.surfaceContainerHigh(activity)
                )
                isClickable = true
                isFocusable = true
                contentDescription = if (isSelected) {
                    activity.getString(R.string.app_icon_selected_a11y, label)
                } else {
                    label
                }
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    val gap = dp(activity, 4)
                    setMargins(gap, 0, gap, 0)
                }
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    if (!isSelected) onSelected(opt.id, label)
                }
            }

            val inner = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(activity, 6), dp(activity, 8), dp(activity, 6), dp(activity, 8))
            }

            val imgFrame = android.widget.FrameLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(activity, 52), dp(activity, 52))
            }
            imgFrame.addView(
                android.widget.ImageView(activity).apply {
                    setImageResource(AppIconSwitcher.previewDrawableRes(opt))
                    scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                },
                android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            if (isSelected) {
                imgFrame.addView(
                    TextView(activity).apply {
                        text = "✓"
                        gravity = Gravity.CENTER
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        setTextColor(KalamColors.onTick(activity))
                        background = android.graphics.drawable.GradientDrawable().apply {
                            shape = android.graphics.drawable.GradientDrawable.OVAL
                            setColor(KalamColors.tickFill(activity))
                        }
                    },
                    android.widget.FrameLayout.LayoutParams(dp(activity, 18), dp(activity, 18)).apply {
                        gravity = Gravity.END or Gravity.BOTTOM
                    }
                )
            }
            inner.addView(imgFrame)

            inner.addView(TextView(activity).apply {
                text = label
                gravity = Gravity.CENTER
                maxLines = 1
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                typeface = Typeface.create(Typeface.DEFAULT, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(
                    if (isSelected) KalamColors.onTickContainer(activity)
                    else KalamColors.onSurface(activity)
                )
                setPadding(0, dp(activity, 4), 0, 0)
            })

            cell.addView(inner)
            row?.addView(cell)
        }

        // Pad last incomplete row so columns stay even
        val rem = options.size % columns
        if (rem != 0) {
            repeat(columns - rem) {
                row?.addView(View(activity), LinearLayout.LayoutParams(0, 1, 1f).apply {
                    val gap = dp(activity, 4)
                    setMargins(gap, 0, gap, 0)
                })
            }
        }

        return gridWrap
    }

    fun showPotThemeSheet(
        activity: AppCompatActivity,
        goal: GoalBoard,
        globalAccent: String,
        onSelected: (accentId: String, label: String) -> Unit
    ) {
        val dialog = BottomSheetDialog(activity, R.style.KalamBottomSheetTheme)
        val root = sheetContainer(activity)
        root.addView(sheetHandle(activity))
        root.addView(sheetTitle(activity, "${goal.title} — ${activity.getString(R.string.pot_theme_title)}"))
        root.addView(TextView(activity).apply {
            text = activity.getString(R.string.pot_theme_subtitle)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(KalamColors.onSurfaceVariant(activity))
            setPadding(0, dp(activity, 2), 0, dp(activity, 12))
        })

        val currentChoice = goal.accentTheme.lowercase()
        val choices = listOf(
            Triple("", activity.getString(R.string.pot_theme_follow_app), activity.getString(R.string.pot_theme_follow_app_sub)),
            Triple(AppSettings.ACCENT_GREEN, activity.getString(R.string.appearance_green), activity.getString(R.string.appearance_green_sub)),
            Triple(AppSettings.ACCENT_RED, activity.getString(R.string.appearance_red), activity.getString(R.string.appearance_red_sub)),
            Triple(AppSettings.ACCENT_PURPLE, activity.getString(R.string.appearance_purple), activity.getString(R.string.appearance_purple_sub)),
            Triple(AppSettings.ACCENT_BURGUNDY, activity.getString(R.string.appearance_burgundy), activity.getString(R.string.appearance_burgundy_sub))
        )

        choices.forEach { (id, label, sub) ->
            val selected = if (id.isEmpty()) currentChoice.isEmpty() else currentChoice == id
            val colorKey = id.ifEmpty { globalAccent }
            val swatchFill = KalamColors.swatchColor(activity, colorKey)
            val swatchBg = KalamColors.swatchContainerColor(activity, colorKey)

            val card = makeTonalCard(activity, selected).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(activity, 8) }
            }
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(activity, 14), dp(activity, 11), dp(activity, 14), dp(activity, 11))
            }
            val outerSwatch = android.widget.FrameLayout(activity).apply {
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(swatchBg)
                    setStroke(dp(activity, 2), swatchFill)
                }
                layoutParams = LinearLayout.LayoutParams(dp(activity, 34), dp(activity, 34)).apply {
                    marginEnd = dp(activity, 12)
                }
            }
            outerSwatch.addView(View(activity).apply {
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(swatchFill)
                }
                layoutParams = android.widget.FrameLayout.LayoutParams(dp(activity, 18), dp(activity, 18), Gravity.CENTER)
            })
            val col = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(activity).apply {
                    text = label
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    setTextColor(if (selected) KalamColors.onPositiveContainer(activity) else KalamColors.onSurface(activity))
                })
                addView(TextView(activity).apply {
                    text = sub
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    setTextColor(if (selected) KalamColors.onPositiveContainer(activity) else KalamColors.onSurfaceVariant(activity))
                })
            }
            val check = TextView(activity).apply {
                text = if (selected) "✓" else ""
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(swatchFill)
            }
            row.addView(outerSwatch)
            row.addView(col)
            row.addView(check)
            card.addView(row)
            card.setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onSelected(id, label)
                dialog.dismiss()
            }
            root.addView(card)
        }

        dialog.setContentView(root)
        dialog.show()
    }

    /**
     * Compact popup menu anchored to the money-place icon on the left side of the pot header jar.
     * Offers Kudukka (clay pot icon), Bank (bank icon), and Custom (edit icon + custom name).
     */
    fun showMoneyPlacePopup(
        activity: AppCompatActivity,
        anchor: View,
        goal: GoalBoard,
        onSelected: (tag: String, note: String, displayLabel: String) -> Unit
    ) {
        val currentKind = com.kalam100.app.data.HabitCalculator.moneyPlaceKind(goal.potLocationTag)
        val currentCustom = com.kalam100.app.data.HabitCalculator.customMoneyPlaceName(goal.potLocationTag, goal.potLocationNote)
        val pal = KalamColors.current(activity)

        val card = MaterialCardView(activity).apply {
            radius = dp(activity, 20).toFloat()
            cardElevation = dp(activity, 8).toFloat()
            strokeWidth = dp(activity, 1)
            setCardBackgroundColor(pal.container)
            strokeColor = pal.outlineVariant
        }

        val list = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 6), dp(activity, 6), dp(activity, 6), dp(activity, 6))
            minimumWidth = dp(activity, 204)
        }

        lateinit var popup: android.widget.PopupWindow

        fun addOption(iconRes: Int, title: String, subtitle: String?, selected: Boolean, onClick: () -> Unit) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10))
                isClickable = true
                isFocusable = true
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = dp(activity, 14).toFloat()
                    setColor(if (selected) pal.accentContainer else android.graphics.Color.TRANSPARENT)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(activity, 2) }
            }
            row.addView(ImageView(activity).apply {
                setImageResource(iconRes)
                imageTintList = android.content.res.ColorStateList.valueOf(
                    if (selected) pal.accent else pal.onSurfaceVariant
                )
                layoutParams = LinearLayout.LayoutParams(dp(activity, 20), dp(activity, 20)).apply {
                    marginEnd = dp(activity, 12)
                }
            })
            val textCol = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            textCol.addView(TextView(activity).apply {
                text = title
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                typeface = Typeface.create(Typeface.DEFAULT, if (selected) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (selected) pal.onAccentContainer else pal.onSurface)
            })
            if (!subtitle.isNullOrBlank()) {
                textCol.addView(TextView(activity).apply {
                    text = subtitle
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTextColor(if (selected) pal.onAccentContainer else pal.onSurfaceVariant)
                    maxLines = 1
                })
            }
            row.addView(textCol)
            if (selected) {
                row.addView(ImageView(activity).apply {
                    setImageResource(R.drawable.ic_check)
                    imageTintList = android.content.res.ColorStateList.valueOf(pal.accent)
                    layoutParams = LinearLayout.LayoutParams(dp(activity, 18), dp(activity, 18)).apply {
                        marginStart = dp(activity, 8)
                    }
                })
            }
            row.setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                popup.dismiss()
                onClick()
            }
            list.addView(row)
        }

        val kudukkaLabel = activity.getString(R.string.money_place_kudukka)
        val bankLabel = activity.getString(R.string.money_place_bank)
        val customLabel = activity.getString(R.string.money_place_custom)

        addOption(
            iconRes = R.drawable.ic_place_pot,
            title = kudukkaLabel,
            subtitle = null,
            selected = currentKind == com.kalam100.app.data.HabitCalculator.MoneyPlaceKind.KUDUKKA
        ) {
            onSelected(com.kalam100.app.data.HabitCalculator.TAG_CASH, "", kudukkaLabel)
        }

        addOption(
            iconRes = R.drawable.ic_place_bank,
            title = bankLabel,
            subtitle = null,
            selected = currentKind == com.kalam100.app.data.HabitCalculator.MoneyPlaceKind.BANK
        ) {
            onSelected(com.kalam100.app.data.HabitCalculator.TAG_BANK, "", bankLabel)
        }

        addOption(
            iconRes = R.drawable.ic_place_edit,
            title = customLabel,
            subtitle = currentCustom.takeIf { it.isNotBlank() },
            selected = currentKind == com.kalam100.app.data.HabitCalculator.MoneyPlaceKind.CUSTOM
        ) {
            showCustomMoneyPlaceDialog(activity, currentCustom) { name ->
                val clean = name.trim()
                val label = clean.ifBlank { customLabel }
                onSelected(com.kalam100.app.data.HabitCalculator.TAG_OTHER, clean, label)
            }
        }

        card.addView(list)
        card.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )

        popup = android.widget.PopupWindow(
            card,
            card.measuredWidth.coerceAtLeast(dp(activity, 204)),
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            isOutsideTouchable = true
            elevation = dp(activity, 8).toFloat()
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        }
        val xOff = anchor.width - popup.width
        popup.showAsDropDown(anchor, xOff, dp(activity, 6))
    }

    fun showCustomMoneyPlaceDialog(
        activity: AppCompatActivity,
        currentName: String,
        onSaved: (String) -> Unit
    ) {
        val wrap = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 22), dp(activity, 12), dp(activity, 22), dp(activity, 4))
        }
        val input = EditText(activity).apply {
            hint = activity.getString(R.string.money_place_custom_hint)
            setText(currentName)
            setSelection(text.length)
            setSingleLine(true)
            setTextColor(KalamColors.onSurface(activity))
            setHintTextColor(KalamColors.onSurfaceVariant(activity))
        }
        wrap.addView(input)

        MaterialAlertDialogBuilder(activity, R.style.KalamDialogTheme)
            .setTitle(R.string.money_place_custom_title)
            .setView(wrap)
            .setPositiveButton(R.string.action_save) { _, _ ->
                onSaved(input.text.toString().trim())
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    /**
     * Friendly name prompt shown once right after the first-launch pot intro,
     * and reusable anytime from Settings -> Your name.
     */
    fun showNamePromptDialog(
        activity: AppCompatActivity,
        currentName: String,
        isFirstTime: Boolean,
        onDone: (String) -> Unit
    ) {
        val pal = KalamColors.current(activity)
        val wrap = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 22), dp(activity, 12), dp(activity, 22), dp(activity, 4))
        }
        wrap.addView(TextView(activity).apply {
            text = activity.getString(R.string.name_prompt_sub)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(pal.onSurfaceVariant)
            setPadding(0, 0, 0, dp(activity, 12))
        })
        val input = EditText(activity).apply {
            hint = activity.getString(R.string.name_prompt_hint)
            setText(currentName)
            setSelection(text.length)
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS
            setTextColor(pal.onSurface)
            setHintTextColor(pal.onSurfaceVariant)
        }
        wrap.addView(input)

        val posLabel = if (isFirstTime) R.string.name_prompt_continue else R.string.action_save
        val negLabel = if (isFirstTime) R.string.name_prompt_skip else R.string.action_cancel

        val dialog = MaterialAlertDialogBuilder(activity, R.style.KalamDialogTheme)
            .setTitle(R.string.name_prompt_title)
            .setView(wrap)
            .setPositiveButton(posLabel) { _, _ ->
                val flag = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.VIRTUAL_KEY
                }
                input.performHapticFeedback(flag)
                onDone(input.text.toString().trim())
            }
            .setNegativeButton(negLabel) { _, _ ->
                if (isFirstTime) onDone(currentName.trim())
            }
            .setCancelable(!isFirstTime)
            .create()
        dialog.show()
    }
}
