package com.kalam100.app.ui

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.DynamicColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.snackbar.Snackbar
import com.kalam100.app.R
import com.kalam100.app.data.AppState
import com.kalam100.app.data.GoalBoard
import com.kalam100.app.data.MoneyFormatter
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val viewModel: KalamViewModel by viewModels()

    private lateinit var rootContainer: View
    private lateinit var auroraBackdrop: AuroraBackdropView
    private lateinit var goalsHomeContainer: View
    private lateinit var boardContainer: View
    private lateinit var goalsHomeScroll: NestedScrollView
    private lateinit var goalsHomeList: LinearLayout
    private lateinit var tvHomeTitle: TextView
    private lateinit var tvHomeSubtitle: TextView
    private lateinit var btnHomeAppearance: View
    private lateinit var homeAppearanceDot: ImageView
    private lateinit var homeSettingsCard: MaterialCardView
    private lateinit var btnHomeSettings: ImageButton
    private lateinit var homeSummaryCard: MaterialCardView
    private lateinit var tvHomeTotalLabel: TextView
    private lateinit var tvHomeTotalSaved: TextView
    private lateinit var tvHomeActiveCount: TextView
    private lateinit var tvHomeOverallMeta: TextView
    private lateinit var homeProgressRing: ProgressRingView
    private lateinit var homeWavyProgress: WavyProgressView
    private lateinit var fabNewGoal: ExtendedFloatingActionButton

    private lateinit var mainScroll: NestedScrollView
    private lateinit var bottomDock: View
    private lateinit var btnBackToGoals: ImageButton
    private lateinit var btnGoalsHeader: View
    private lateinit var tvTitle: TextView
    private lateinit var tvSubtitle: TextView
    private lateinit var btnBoardAppearance: View
    private lateinit var homeHeroPot: KudukkaPotView
    private lateinit var boardAppearanceDot: ImageView
    private lateinit var boardIconsCard: MaterialCardView
    private lateinit var divStatsLog: View
    private lateinit var divLogSettings: View
    private lateinit var summaryCard: MaterialCardView
    private lateinit var tvBoardSavedLabel: TextView
    private lateinit var tvSavedAmount: TextView
    private lateinit var btnAdjustGoal: TextView
    private lateinit var chipBoxes: MaterialCardView
    private lateinit var tvBoardBoxesLabel: TextView
    private lateinit var tvCheckedCount: TextView
    private lateinit var chipLeft: MaterialCardView
    private lateinit var tvBoardLeftLabel: TextView
    private lateinit var tvRemainingAmount: TextView
    private lateinit var statusDot: View
    private lateinit var tvSaveStatus: TextView
    private lateinit var tvHint: TextView
    private lateinit var pairCard: MaterialCardView
    private lateinit var tvPairTitle: TextView
    private lateinit var tvPairWeek: TextView
    private lateinit var tvPairFormula: TextView
    private lateinit var tvPairSteady: TextView
    private lateinit var btnTickPair: com.google.android.material.button.MaterialButton
    private lateinit var boardGridCard: MaterialCardView
    private lateinit var statsStrip: MaterialCardView
    private lateinit var streakFlame: StreakFlameView
    private lateinit var tvStripStreak: TextView
    private lateinit var tvStripMeta: TextView
    private lateinit var btnMoneyPlace: android.widget.FrameLayout
    private lateinit var ivMoneyPlaceIcon: ImageView
    private lateinit var tvMoneyPlaceInitial: TextView
    private lateinit var kudukkaPot: KudukkaPotView
    private lateinit var sfx: SoundEffects
    private lateinit var wavyProgress: WavyProgressView
    private lateinit var savingsGrid: SavingsGridView
    private lateinit var btnUndo: com.google.android.material.button.MaterialButton
    private lateinit var btnSave: com.google.android.material.button.MaterialButton
    private lateinit var btnShare: com.google.android.material.button.MaterialButton
    private lateinit var btnStats: ImageButton
    private lateinit var btnHistory: ImageButton
    private lateinit var btnSettings: ImageButton

    private var showingBoard = false
    private var pendingReminderHour = 20
    private var pendingReminderMinute = 0
    private var lastStatusMessage: String? = null
    private val potCheckPromptedGoalIds = mutableSetOf<String>()
    private var lastDisplayedSaved = -1L
    private var lastDisplayedHomeTotal = -1L
    private var savedCountAnimator: android.animation.ValueAnimator? = null
    private var homeCountAnimator: android.animation.ValueAnimator? = null

    private val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
    private val dateTimeFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.updateReminder(true, pendingReminderHour, pendingReminderMinute)
            val t = String.format(Locale.getDefault(), "%02d:%02d", pendingReminderHour, pendingReminderMinute)
            showSnack(getString(R.string.msg_reminder_enabled, t))
        } else {
            viewModel.updateReminder(false, pendingReminderHour, pendingReminderMinute)
            showSnack(getString(R.string.msg_reminder_permission_needed))
        }
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            val json = viewModel.exportJson()
            contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                ?: error("Cannot write file")
        }.onSuccess {
            showSnack(getString(R.string.msg_backup_exported))
        }.onFailure { err ->
            showSnack(getString(R.string.msg_backup_failed, err.localizedMessage ?: "error"))
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            val content = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Cannot read file")
            val restored = viewModel.importJson(content)
            showSnack(getString(R.string.msg_backup_restored, restored.goals.size))
        }.onFailure { err ->
            showSnack(getString(R.string.msg_backup_failed, err.localizedMessage ?: "invalid JSON"))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        KalamColors.activeAccent = viewModel.current().settings.accentTheme
        sfx = SoundEffects(this).apply { enabled = viewModel.current().settings.soundEnabled }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)

        showingBoard = savedInstanceState?.getBoolean(KEY_SHOWING_BOARD)
            ?: intent?.getBooleanExtra(EXTRA_OPEN_ACTIVE_GOAL, false)
            ?: false

        bindViews()
        applySystemBarInsets()
        syncSystemBarAppearance()
        applyAppearancePalette()
        setupListeners()
        setupBackNavigation()
        observeState()
        applyScreenVisibility(animate = false)

        val savedScrollY = savedInstanceState?.getInt(KEY_SCROLL_Y, 0) ?: 0
        if (savedScrollY > 0) {
            mainScroll.post { mainScroll.scrollTo(0, savedScrollY) }
        }
        val curSettings = viewModel.current().settings
        if (!curSettings.introSeen) {
            rootContainer.post {
                PotIntroOverlay.show(this, sfx) {
                    viewModel.markIntroSeen()
                    val afterIntro = viewModel.current().settings
                    if (!afterIntro.namePromptSeen) {
                        Sheets.showNamePromptDialog(
                            activity = this,
                            currentName = afterIntro.userName,
                            isFirstTime = true
                        ) { name ->
                            viewModel.saveUserName(name, markPromptSeen = true)
                            if (!viewModel.current().settings.welcomeSeen) {
                                showWelcomeScreen(isAboutMode = false)
                            }
                        }
                    } else if (!afterIntro.welcomeSeen) {
                        showWelcomeScreen(isAboutMode = false)
                    }
                }
            }
        } else if (!curSettings.namePromptSeen) {
            rootContainer.post {
                Sheets.showNamePromptDialog(this, curSettings.userName, isFirstTime = true) { name ->
                    viewModel.saveUserName(name, markPromptSeen = true)
                    if (!viewModel.current().settings.welcomeSeen) {
                        showWelcomeScreen(isAboutMode = false)
                    }
                }
            }
        } else if (!curSettings.welcomeSeen) {
            rootContainer.post { showWelcomeScreen(isAboutMode = false) }
        }
    }

    override fun onDestroy() {
        if (::sfx.isInitialized) sfx.release()
        super.onDestroy()
    }

    private fun showWelcomeScreen(isAboutMode: Boolean) {
        val app = viewModel.current()
        Sheets.showWelcomeDialog(
            activity = this,
            state = app,
            isAboutMode = isAboutMode,
            versionName = "2.6.4",
            versionCode = 20,
            onLanguageSwitch = { lang ->
                viewModel.updateLanguage(lang)
            },
            onStartSaving = {
                viewModel.markWelcomeSeen()
                showGoalsHome()
            }
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val targetGoalId = intent.getStringExtra(com.kalam100.app.reminders.ReminderReceiver.EXTRA_GOAL_ID)
        if (!targetGoalId.isNullOrBlank()) {
            viewModel.switchGoal(targetGoalId)
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_ACTIVE_GOAL, false) && !showingBoard) {
            showingBoard = true
            applyScreenVisibility(animate = true)
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_CELEBRATION, false) && viewModel.currentGoal().isComplete()) {
            showGoalCompleteCelebration(viewModel.currentGoal())
        } else if (intent.getBooleanExtra(EXTRA_SHARE_ACHIEVEMENT, false)) {
            sharePosterImage()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_SHOWING_BOARD, showingBoard)
        if (::mainScroll.isInitialized) {
            outState.putInt(KEY_SCROLL_Y, mainScroll.scrollY)
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.flush()
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (showingBoard) {
                    showGoalsHome()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun bindViews() {
        rootContainer = findViewById(R.id.rootContainer)
        auroraBackdrop = findViewById(R.id.auroraBackdrop)
        goalsHomeContainer = findViewById(R.id.goalsHomeContainer)
        boardContainer = findViewById(R.id.boardContainer)
        goalsHomeScroll = findViewById(R.id.goalsHomeScroll)
        goalsHomeList = findViewById(R.id.goalsHomeList)
        tvHomeTitle = findViewById(R.id.tvHomeTitle)
        tvHomeSubtitle = findViewById(R.id.tvHomeSubtitle)
        btnHomeAppearance = findViewById(R.id.btnHomeAppearance)
        homeAppearanceDot = findViewById(R.id.homeAppearanceDot)
        homeSettingsCard = findViewById(R.id.homeSettingsCard)
        btnHomeSettings = findViewById(R.id.btnHomeSettings)
        homeSummaryCard = findViewById(R.id.homeSummaryCard)
        tvHomeTotalLabel = findViewById(R.id.tvHomeTotalLabel)
        tvHomeTotalSaved = findViewById(R.id.tvHomeTotalSaved)
        tvHomeActiveCount = findViewById(R.id.tvHomeActiveCount)
        tvHomeOverallMeta = findViewById(R.id.tvHomeOverallMeta)
        homeProgressRing = findViewById(R.id.homeProgressRing)
        homeWavyProgress = findViewById(R.id.homeWavyProgress)
        fabNewGoal = findViewById(R.id.fabNewGoal)

        mainScroll = findViewById(R.id.mainScroll)
        bottomDock = findViewById(R.id.bottomDock)
        btnBackToGoals = findViewById(R.id.btnBackToGoals)
        btnGoalsHeader = findViewById(R.id.btnGoalsHeader)
        tvTitle = findViewById(R.id.tvTitle)
        tvSubtitle = findViewById(R.id.tvSubtitle)
        btnBoardAppearance = findViewById(R.id.btnBoardAppearance)
        homeHeroPot = findViewById(R.id.homeHeroPot)
        homeHeroPot.floatingHero = true
        homeHeroPot.showCenterPercent = true
        boardAppearanceDot = findViewById(R.id.boardAppearanceDot)
        boardIconsCard = findViewById(R.id.boardIconsCard)
        divStatsLog = findViewById(R.id.divStatsLog)
        divLogSettings = findViewById(R.id.divLogSettings)
        summaryCard = findViewById(R.id.summaryCard)
        tvBoardSavedLabel = findViewById(R.id.tvBoardSavedLabel)
        tvSavedAmount = findViewById(R.id.tvSavedAmount)
        btnAdjustGoal = findViewById(R.id.btnAdjustGoal)
        chipBoxes = findViewById(R.id.chipBoxes)
        tvBoardBoxesLabel = findViewById(R.id.tvBoardBoxesLabel)
        tvCheckedCount = findViewById(R.id.tvCheckedCount)
        chipLeft = findViewById(R.id.chipLeft)
        tvBoardLeftLabel = findViewById(R.id.tvBoardLeftLabel)
        tvRemainingAmount = findViewById(R.id.tvRemainingAmount)
        statusDot = findViewById(R.id.statusDot)
        tvSaveStatus = findViewById(R.id.tvSaveStatus)
        tvHint = findViewById(R.id.tvHint)
        pairCard = findViewById(R.id.pairCard)
        tvPairTitle = findViewById(R.id.tvPairTitle)
        tvPairWeek = findViewById(R.id.tvPairWeek)
        tvPairFormula = findViewById(R.id.tvPairFormula)
        tvPairSteady = findViewById(R.id.tvPairSteady)
        btnTickPair = findViewById(R.id.btnTickPair)
        boardGridCard = findViewById(R.id.boardGridCard)
        statsStrip = findViewById(R.id.statsStrip)
        streakFlame = findViewById(R.id.streakFlame)
        tvStripStreak = findViewById(R.id.tvStripStreak)
        tvStripMeta = findViewById(R.id.tvStripMeta)
        kudukkaPot = findViewById(R.id.kudukkaPot)
        wavyProgress = findViewById(R.id.wavyProgress)
        savingsGrid = findViewById(R.id.savingsGrid)
        btnUndo = findViewById(R.id.btnUndo)
        btnSave = findViewById(R.id.btnSave)
        btnShare = findViewById(R.id.btnShare)
        btnStats = findViewById(R.id.btnStats)
        btnHistory = findViewById(R.id.btnHistory)
        btnMoneyPlace = findViewById(R.id.btnMoneyPlace)
        ivMoneyPlaceIcon = findViewById(R.id.ivMoneyPlaceIcon)
        tvMoneyPlaceInitial = findViewById(R.id.tvMoneyPlaceInitial)
        btnSettings = findViewById(R.id.btnSettings)
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(rootContainer) { v, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(
                left = insets.left,
                top = insets.top,
                right = insets.right,
                bottom = insets.bottom
            )
            WindowInsetsCompat.CONSUMED
        }
    }

    private fun syncSystemBarAppearance() {
        val isLight = !KalamColors.isDark(this)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLight
        controller.isAppearanceLightNavigationBars = isLight
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun attachExpressiveSpring(view: View) {
        view.setOnTouchListener { v, event ->
            if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN) {
                sfx.playTap()
            }
            if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return@setOnTouchListener false
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    v.animate()
                        .scaleX(0.90f)
                        .scaleY(0.89f)
                        .setDuration(85L)
                        .setInterpolator(null)
                        .start()
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(290L)
                        .setInterpolator(android.view.animation.OvershootInterpolator(2.5f))
                        .start()
                }
            }
            false
        }
    }

    private fun popView(view: View, scale: Float = 1.09f) {
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return
        view.animate().cancel()
        view.scaleX = scale
        view.scaleY = scale
        view.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(300L)
            .setInterpolator(android.view.animation.OvershootInterpolator(2.2f))
            .start()
    }

    private fun spinIcon(view: View, degrees: Float) {
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return
        view.animate().cancel()
        view.rotation = 0f
        view.animate()
            .rotation(degrees)
            .scaleX(1.16f)
            .scaleY(1.16f)
            .setDuration(190L)
            .withEndAction {
                view.animate()
                    .rotation(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(260L)
                    .setInterpolator(android.view.animation.OvershootInterpolator(2.2f))
                    .start()
            }
            .start()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun setupListeners() {
        listOf(
            btnHomeAppearance, btnHomeSettings, fabNewGoal,
            btnBackToGoals, btnBoardAppearance,
            btnGoalsHeader, btnAdjustGoal, btnStats, btnHistory, btnSettings,
            chipBoxes, kudukkaPot, btnTickPair, statsStrip, btnUndo, btnSave, btnShare
        ).forEach { attachExpressiveSpring(it) }

        btnHomeAppearance.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            popView(it, 1.08f)
            popView(homeAppearanceDot, 1.25f)
            openAppearanceSheet()
        }

        btnBoardAppearance.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            popView(it, 1.08f)
            popView(boardAppearanceDot, 1.25f)
            openPotThemeSheet()
        }

        btnHomeSettings.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            spinIcon(it, 52f)
            openSettingsSheet()
        }

        fabNewGoal.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            popView(it, 1.09f)
            val app = viewModel.current()
            Sheets.showGoalFormDialog(this, null, app.settings) { title, target, count, year, alloc ->
                lastStatusMessage = null
                val created = viewModel.createGoal(title, target, count, year, alloc)
                openGoalBoard(created.id, scrollToTop = true)
                showSnack(getString(R.string.msg_goal_created, created.title))
            }
        }

        btnBackToGoals.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            spinIcon(it, -14f)
            showGoalsHome()
        }

        btnAdjustGoal.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            popView(it, 1.12f)
            val app = viewModel.current()
            Sheets.showGoalFormDialog(this, app.activeGoal, app.settings) { title, target, count, year, alloc ->
                viewModel.editGoal(app.activeGoal.id, title, target, count, year, alloc)
                val exact = MoneyFormatter.format(alloc.sum(), app.settings.currencySymbol, app.settings.currencyCode)
                showSnack(getString(R.string.goal_updated_exact, count, exact))
            }
        }

        savingsGrid.onCellTapListener = { index -> handleBoxTap(index) }
        savingsGrid.onCellLongPressListener = { index -> showCellDetailDialog(index) }

        btnTickPair.setOnClickListener {
            val prevGoal = viewModel.currentGoal()
            val prevCount = prevGoal.checkedCount()
            val wasComplete = prevGoal.isComplete()
            val catchUp = com.kalam100.app.data.HabitCalculator.catchUpStatus(prevGoal)
            val remainingPairs = catchUp.totalPairs - catchUp.completedPairs
            val doCatchUpTwo = catchUp.isBehind && remainingPairs >= 2

            val animatedIndices: List<Int>
            val statusStr: String
            val appBefore = viewModel.current()
            val sBefore = appBefore.settings
            val timeStr = timeFormat.format(Date())

            if (doCatchUpTwo) {
                animatedIndices = viewModel.tickNextPairs(2)
                if (animatedIndices.isEmpty()) return@setOnClickListener
                val savedNow = MoneyFormatter.format(viewModel.currentGoal().totalSaved(), sBefore.currencySymbol, sBefore.currencyCode)
                statusStr = getString(R.string.status_ticked_catchup, savedNow)
            } else {
                val pair = viewModel.tickSuggestedPair() ?: return@setOnClickListener
                animatedIndices = pair.indices
                val lowStr = MoneyFormatter.format(pair.lowAmount, sBefore.currencySymbol, sBefore.currencyCode)
                val highStr = MoneyFormatter.format(pair.highAmount, sBefore.currencySymbol, sBefore.currencyCode)
                statusStr = if (pair.isSingleRemaining) {
                    getString(R.string.status_ticked, lowStr, timeStr)
                } else {
                    getString(R.string.status_ticked_pair, lowStr, highStr, timeStr)
                }
            }

            it.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            popView(pairCard, 1.03f)
            popView(kudukkaPot, 1.14f)
            popView(tvSavedAmount, 1.07f)
            popView(tvCheckedCount, 1.09f)
            savingsGrid.triggerPairAnimation(animatedIndices)

            val g = viewModel.currentGoal()
            lastStatusMessage = statusStr
            tvSaveStatus.text = lastStatusMessage

            val newCount = g.checkedCount()
            val hitMilestone = (prevCount until newCount).any { c -> isMilestone(c + 1, g.boxCount) }
            if (!wasComplete && g.isComplete()) {
                sfx.playGoalComplete()
                kudukkaPot.celebrateMilestone()
                savingsGrid.triggerCelebration(isFull = true)
                showGoalCompleteCelebration(g)
            } else if (hitMilestone) {
                sfx.playMilestone()
                kudukkaPot.celebrateMilestone()
                savingsGrid.triggerCelebration(isFull = false)
                showSnack(getString(R.string.msg_milestone, newCount, g.boxCount))
            } else {
                sfx.playPairComplete()
            }
        }

        statsStrip.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            popView(it, 1.04f)
            Sheets.showStatsSheet(this, viewModel.currentGoal(), viewModel.current().settings, viewModel.currentStats())
        }

        btnGoalsHeader.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            popView(tvTitle, 1.05f)
            showGoalsHome()
        }
        btnStats.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            popView(it, 1.20f)
            Sheets.showStatsSheet(this, viewModel.currentGoal(), viewModel.current().settings, viewModel.currentStats())
        }
        btnMoneyPlace.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            popView(it, 1.12f)
            val g = viewModel.currentGoal()
            Sheets.showMoneyPlacePopup(this, it, g) { tag, note, displayLabel ->
                viewModel.updateGoalHabit(g.id, g.savingDayOfWeek, tag, note)
                updateMoneyPlaceButton(viewModel.currentGoal())
                showSnack(getString(R.string.msg_money_place_updated, displayLabel))
            }
        }
        kudukkaPot.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            kudukkaPot.celebrateMilestone()
            Sheets.showStatsSheet(this, viewModel.currentGoal(), viewModel.current().settings, viewModel.currentStats())
        }
        btnHistory.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            spinIcon(it, -24f)
            val app = viewModel.current()
            Sheets.showTickedLog(this, app.activeGoal, app.settings) { idx -> showCellDetailDialog(idx) }
        }
        btnSettings.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            spinIcon(it, 52f)
            openSettingsSheet()
        }

        chipBoxes.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            popView(chipBoxes, 1.08f)
            viewModel.toggleSpotlight()
            if (viewModel.spotlightCompleted.value == true && viewModel.currentGoal().checkedCount() == 0) {
                showSnack(getString(R.string.msg_no_ticks_spotlight))
            }
        }

        btnUndo.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            spinIcon(it, -10f)
            val undone = viewModel.undo()
            if (undone == null) {
                showSnack(getString(R.string.msg_nothing_undo))
            } else {
                sfx.playUndo()
                popView(tvSavedAmount, 1.07f)
                popView(tvCheckedCount, 1.08f)
                val s = viewModel.current().settings
                val g = viewModel.currentGoal()
                val timeStr = timeFormat.format(Date())
                lastStatusMessage = if (undone.isPair && undone.entries.size >= 2) {
                    val sumAmt = undone.entries.sumOf { e -> g.amountFor(e.index) }
                    val amtStr = MoneyFormatter.format(sumAmt, s.currencySymbol, s.currencyCode)
                    getString(R.string.status_undid_pair, amtStr, timeStr)
                } else {
                    val amt = MoneyFormatter.format(g.amountFor(undone.index), s.currencySymbol, s.currencyCode)
                    getString(R.string.status_undid, amt, timeStr)
                }
                tvSaveStatus.text = lastStatusMessage
            }
        }

        btnSave.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            popView(it, 1.09f)
            popView(kudukkaPot, 1.14f)
            val (ok, savedAt) = viewModel.saveExplicitly()
            if (ok) {
                val app = viewModel.current()
                val g = app.activeGoal
                val savedStr = MoneyFormatter.format(g.totalSaved(), app.settings.currencySymbol, app.settings.currencyCode)
                lastStatusMessage = getString(R.string.status_saved_at, timeFormat.format(Date(savedAt)))
                tvSaveStatus.text = lastStatusMessage
                val delayMs = if (android.animation.ValueAnimator.areAnimatorsEnabled()) 160L else 0L
                it.postDelayed({
                    if (!isFinishing && !isDestroyed) {
                        showGoalsHome()
                        showSnack(getString(R.string.msg_saved_summary, savedStr, g.checkedCount(), g.boxCount))
                    }
                }, delayMs)
            } else {
                showSnack(getString(R.string.msg_save_failed))
            }
        }

        btnShare.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            spinIcon(it, 8f)
            showShareDialog()
        }
    }

    private fun openGoalBoard(goalId: String, scrollToTop: Boolean = true) {
        if (viewModel.current().activeGoalId != goalId) {
            lastStatusMessage = null
            viewModel.switchGoal(goalId)
        }
        if (scrollToTop) {
            mainScroll.post { mainScroll.scrollTo(0, 0) }
        }
        if (!showingBoard) {
            showingBoard = true
            applyScreenVisibility(animate = true)
        }
        val appNow = viewModel.current()
        KalamColors.activeAccent = KalamColors.effectiveAccent(appNow.activeGoal, appNow.settings)
        applyAppearancePalette()
        val app = viewModel.current()
        val g = app.activeGoal
        if (com.kalam100.app.data.HabitCalculator.isPotCheckDue(g) && potCheckPromptedGoalIds.add(g.id)) {
            Sheets.showPotCheckDialog(
                activity = this,
                goal = g,
                settings = app.settings,
                onMatches = {
                    viewModel.recordPotCheck(g.id, g.lastPotCheckNote)
                    showSnack(getString(R.string.pot_check_saved))
                },
                onAdjustNote = { note ->
                    viewModel.recordPotCheck(g.id, note)
                    showSnack(getString(R.string.pot_check_saved))
                }
            )
        }
    }

    private fun showGoalsHome() {
        val app = viewModel.current()
        KalamColors.activeAccent = app.settings.accentTheme
        applyAppearancePalette()
        if (showingBoard) {
            showingBoard = false
            applyScreenVisibility(animate = true)
        }
        renderGoalsHome(app, animateMeters = true)
    }

    private fun applyScreenVisibility(animate: Boolean) {
        goalsHomeContainer.animate().cancel()
        boardContainer.animate().cancel()
        val animEnabled = animate && android.animation.ValueAnimator.areAnimatorsEnabled()
        val offset = dp(28).toFloat()

        if (!animEnabled) {
            goalsHomeContainer.alpha = 1f
            goalsHomeContainer.translationX = 0f
            boardContainer.alpha = 1f
            boardContainer.translationX = 0f
            goalsHomeContainer.visibility = if (showingBoard) View.GONE else View.VISIBLE
            boardContainer.visibility = if (showingBoard) View.VISIBLE else View.GONE
            return
        }

        if (showingBoard) {
            boardContainer.alpha = 0f
            boardContainer.translationX = offset
            boardContainer.visibility = View.VISIBLE
            goalsHomeContainer.animate()
                .alpha(0f)
                .translationX(-offset * 0.55f)
                .setDuration(190L)
                .withEndAction {
                    if (showingBoard) goalsHomeContainer.visibility = View.GONE
                    goalsHomeContainer.alpha = 1f
                    goalsHomeContainer.translationX = 0f
                }
                .start()
            boardContainer.animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration(260L)
                .setInterpolator(android.view.animation.DecelerateInterpolator(1.8f))
                .start()
        } else {
            goalsHomeContainer.alpha = 0f
            goalsHomeContainer.translationX = -offset * 0.55f
            goalsHomeContainer.visibility = View.VISIBLE
            boardContainer.animate()
                .alpha(0f)
                .translationX(offset)
                .setDuration(190L)
                .withEndAction {
                    if (!showingBoard) boardContainer.visibility = View.GONE
                    boardContainer.alpha = 1f
                    boardContainer.translationX = 0f
                }
                .start()
            goalsHomeContainer.animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration(260L)
                .setInterpolator(android.view.animation.DecelerateInterpolator(1.8f))
                .start()
        }
    }

    private fun observeState() {
        viewModel.state.observe(this) { appState ->
            render(appState, viewModel.lastAnimatedIndex.value ?: -1)
        }
        viewModel.spotlightCompleted.observe(this) { enabled ->
            savingsGrid.setSpotlightCompleted(enabled)
            tvHint.text = getString(if (enabled) R.string.hint_spotlight_on else R.string.hint_hold_details)
        }
    }

    private fun animateMoney(
        view: TextView,
        from: Long,
        to: Long,
        symbol: String,
        code: String,
        isHome: Boolean
    ) {
        val currentAnim = if (isHome) homeCountAnimator else savedCountAnimator
        currentAnim?.cancel()
        val motion = android.animation.ValueAnimator.areAnimatorsEnabled()
        if (!motion || from < 0L || from == to) {
            view.text = MoneyFormatter.format(to, symbol, code)
            if (isHome) lastDisplayedHomeTotal = to else lastDisplayedSaved = to
            return
        }
        val anim = android.animation.ValueAnimator.ofFloat(from.toFloat(), to.toFloat()).apply {
            duration = 320L
            interpolator = android.view.animation.DecelerateInterpolator(1.6f)
            addUpdateListener {
                val cur = (it.animatedValue as Float).toLong()
                view.text = MoneyFormatter.format(cur, symbol, code)
            }
            start()
        }
        if (isHome) {
            homeCountAnimator = anim
            lastDisplayedHomeTotal = to
        } else {
            savedCountAnimator = anim
            lastDisplayedSaved = to
        }
    }

    private fun render(appState: AppState, animateIndex: Int) {
        val goal = appState.activeGoal
        val s = appState.settings
        sfx.enabled = s.soundEnabled
        KalamColors.activeAccent = if (showingBoard) {
            KalamColors.effectiveAccent(goal, s)
        } else {
            s.accentTheme
        }
        applyAppearancePalette()
        renderGoalsHome(appState, animateMeters = animateIndex != -1)

        val minStr = MoneyFormatter.format(goal.minAmount(), s.currencySymbol, s.currencyCode)
        val maxStr = MoneyFormatter.format(goal.maxAmount(), s.currencySymbol, s.currencyCode)
        tvTitle.text = goal.title
        tvSubtitle.text = getString(R.string.subtitle_format, minStr, maxStr, goal.displayTargetYear())

        val totalSaved = goal.totalSaved()
        animateMoney(tvSavedAmount, lastDisplayedSaved, totalSaved, s.currencySymbol, s.currencyCode, isHome = false)
        btnAdjustGoal.text = "${getString(R.string.goal_columns_format, goal.boxCount)} ▾"
        tvCheckedCount.text = "${goal.checkedCount()}/${goal.boxCount}"
        tvRemainingAmount.text = MoneyFormatter.format(goal.remaining(), s.currencySymbol, s.currencyCode)

        val frac = goal.progressFraction().toFloat()
        val pctInt = (frac * 100f).toInt().coerceIn(0, 100)
        auroraBackdrop.setProgress(frac)
        updateMoneyPlaceButton(goal)
        kudukkaPot.setProgress(frac, animate = animateIndex != -1)
        kudukkaPot.contentDescription = getString(R.string.a11y_pot_description, pctInt)
        wavyProgress.setProgress(frac, animate = animateIndex != -1)

        // Pair-ticking card with weekly rhythm, catch-up & ahead celebration
        val pair = goal.suggestedPair()
        val savingDayName = Sheets.dayName(
            this,
            com.kalam100.app.data.HabitCalculator.effectiveSavingDay(goal, s)
        )
        val weekStreak = com.kalam100.app.data.HabitCalculator.weeklyStreak(goal)
        val catchUp = com.kalam100.app.data.HabitCalculator.catchUpStatus(goal)
        val forecast = com.kalam100.app.data.HabitCalculator.forecast(goal)
        val shortDateFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

        if (pair == null) {
            tvPairTitle.text = getString(R.string.pair_complete_title)
            tvPairWeek.text = ""
            tvPairFormula.text = getString(
                R.string.pair_complete_sub,
                goal.boxCount,
                MoneyFormatter.format(goal.totalSaved(), s.currencySymbol, s.currencyCode)
            )
            tvPairSteady.visibility = View.GONE
            btnTickPair.visibility = View.GONE
            pairCard.contentDescription = "${tvPairTitle.text}. ${tvPairFormula.text}"
            savingsGrid.setSuggestedPair(emptyList())
        } else {
            val lowStr = MoneyFormatter.format(pair.lowAmount, s.currencySymbol, s.currencyCode)
            val highStr = MoneyFormatter.format(pair.highAmount, s.currencySymbol, s.currencyCode)
            val totStr = MoneyFormatter.format(pair.totalAmount, s.currencySymbol, s.currencyCode)
            val weekNum = (pair.pairsDone + 1).coerceAtMost(pair.totalPairs)
            val remainingPairs = catchUp.totalPairs - catchUp.completedPairs
            val doCatchUpTwo = catchUp.isBehind && remainingPairs >= 2

            tvPairTitle.text = when {
                pair.isSingleRemaining -> getString(R.string.pair_single_title)
                weekStreak.tickedThisWeek -> getString(R.string.pair_card_next_title)
                else -> getString(R.string.pair_card_day_title, savingDayName)
            }
            tvPairWeek.text = getString(R.string.pair_week_progress, weekNum, pair.totalPairs)
            tvPairFormula.text = if (pair.isSingleRemaining) lowStr else "$lowStr + $highStr = $totStr"

            val estDateMs = forecast.projectedFinishMs ?: forecast.planFinishMs
            val estShort = getString(R.string.forecast_pace_short, shortDateFmt.format(Date(estDateMs)))
            tvPairSteady.text = when {
                catchUp.isBehind -> if (catchUp.behindCount == 1) {
                    getString(R.string.catchup_behind_one)
                } else {
                    getString(R.string.catchup_behind_many, catchUp.behindCount)
                }
                catchUp.isAhead -> if (catchUp.aheadCount == 1) {
                    "${getString(R.string.catchup_ahead_one)} • $estShort"
                } else {
                    "${getString(R.string.catchup_ahead_many, catchUp.aheadCount)} • $estShort"
                }
                else -> "${getString(R.string.pair_steady_label)} • $estShort"
            }
            tvPairSteady.visibility = View.VISIBLE
            btnTickPair.visibility = View.VISIBLE
            btnTickPair.text = when {
                pair.isSingleRemaining -> getString(R.string.pair_tick_last)
                doCatchUpTwo -> getString(R.string.catchup_tick_two)
                else -> getString(R.string.pair_tick_both)
            }
            pairCard.contentDescription = if (pair.isSingleRemaining) {
                "${tvPairTitle.text}: $lowStr"
            } else {
                "${getString(R.string.a11y_pair_card, lowStr, highStr, totStr, weekNum, pair.totalPairs)} ${tvPairSteady.text}"
            }
            savingsGrid.setSuggestedPair(pair.indices)
        }

        // Compact Stats Strip with scaling streak flame + weekly streak + ETA
        val stats = viewModel.currentStats()
        streakFlame.setStreak(stats.currentStreakDays.coerceAtLeast(weekStreak.currentWeeks))
        tvStripStreak.text = when {
            weekStreak.currentWeeks > 0 -> getString(R.string.stats_week_streak, weekStreak.currentWeeks)
            stats.currentStreakDays > 0 -> getString(R.string.stats_streak_short, stats.currentStreakDays)
            else -> getString(R.string.stats_strip_start)
        }
        val bestPart = getString(R.string.stats_best_week_streak, weekStreak.bestWeeks)
        val avgPart = getString(R.string.stats_avg_short, MoneyFormatter.format(stats.averagePerWeek, s.currencySymbol, s.currencyCode))
        val etaPart = when {
            stats.isComplete -> getString(R.string.stats_complete)
            forecast.projectedFinishMs != null -> getString(
                R.string.stats_eta_short,
                SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date(forecast.projectedFinishMs))
            )
            else -> null
        }
        tvStripMeta.text = listOfNotNull(bestPart, avgPart, etaPart).joinToString(" • ")

        tvSaveStatus.text = lastStatusMessage ?: if (appState.lastSavedAt > 0L) {
            getString(R.string.status_saved_at, timeFormat.format(Date(appState.lastSavedAt)))
        } else {
            getString(R.string.status_auto_save_on)
        }

        savingsGrid.setData(goal, s, animateIndex)

        val hasUndo = viewModel.canUndo
        btnUndo.isEnabled = hasUndo
        btnUndo.alpha = if (hasUndo) 1f else 0.45f
    }

    private fun openAppearanceSheet() {
        val app = viewModel.current()
        Sheets.showAppearanceSheet(
            activity = this,
            state = app,
            onAccentSelected = { accentId, label ->
                viewModel.updateAccentTheme(accentId)
                popView(if (showingBoard) boardAppearanceDot else homeAppearanceDot, 1.35f)
                showSnack(getString(R.string.msg_appearance_changed, label))
            },
            onThemeSelected = { mode ->
                viewModel.updateTheme(mode)
            },
            onIconSelected = { iconId, label ->
                viewModel.updateAppIcon(iconId)
                showSnack(getString(R.string.msg_app_icon_changed, label))
            }
        )
    }

    private fun openPotThemeSheet() {
        val app = viewModel.current()
        val goal = app.activeGoal
        Sheets.showPotThemeSheet(
            activity = this,
            goal = goal,
            globalAccent = app.settings.accentTheme
        ) { accentId, label ->
            viewModel.updateGoalAccentTheme(goal.id, accentId)
            val eff = KalamColors.effectiveAccent(viewModel.currentGoal(), viewModel.current().settings)
            KalamColors.activeAccent = eff
            applyAppearancePalette()
            render(viewModel.current(), animateIndex = -1)
            showSnack(getString(R.string.msg_pot_theme_changed, goal.title, label))
        }
    }

    private fun updateMoneyPlaceButton(goal: GoalBoard) {
        val pal = KalamColors.current(this)
        val kind = com.kalam100.app.data.HabitCalculator.moneyPlaceKind(goal.potLocationTag)
        val label = com.kalam100.app.data.HabitCalculator.moneyPlaceDisplayLabel(
            goal.potLocationTag,
            goal.potLocationNote,
            getString(R.string.money_place_kudukka),
            getString(R.string.money_place_bank),
            getString(R.string.money_place_custom)
        )
        btnMoneyPlace.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(pal.accentContainer)
            setStroke(dp(1), pal.accentContainerStroke)
        }
        btnMoneyPlace.contentDescription = getString(R.string.a11y_money_place, label)
        when (kind) {
            com.kalam100.app.data.HabitCalculator.MoneyPlaceKind.KUDUKKA -> {
                ivMoneyPlaceIcon.visibility = View.VISIBLE
                tvMoneyPlaceInitial.visibility = View.GONE
                ivMoneyPlaceIcon.setImageResource(R.drawable.ic_place_pot)
                ivMoneyPlaceIcon.imageTintList = android.content.res.ColorStateList.valueOf(pal.accent)
            }
            com.kalam100.app.data.HabitCalculator.MoneyPlaceKind.BANK -> {
                ivMoneyPlaceIcon.visibility = View.VISIBLE
                tvMoneyPlaceInitial.visibility = View.GONE
                ivMoneyPlaceIcon.setImageResource(R.drawable.ic_place_bank)
                ivMoneyPlaceIcon.imageTintList = android.content.res.ColorStateList.valueOf(pal.accent)
            }
            com.kalam100.app.data.HabitCalculator.MoneyPlaceKind.CUSTOM -> {
                val customName = com.kalam100.app.data.HabitCalculator.customMoneyPlaceName(
                    goal.potLocationTag,
                    goal.potLocationNote
                )
                if (customName.isNotBlank()) {
                    ivMoneyPlaceIcon.visibility = View.GONE
                    tvMoneyPlaceInitial.visibility = View.VISIBLE
                    tvMoneyPlaceInitial.text = com.kalam100.app.data.HabitCalculator.moneyPlaceInitial(customName)
                    tvMoneyPlaceInitial.setTextColor(pal.accent)
                } else {
                    ivMoneyPlaceIcon.visibility = View.VISIBLE
                    tvMoneyPlaceInitial.visibility = View.GONE
                    ivMoneyPlaceIcon.setImageResource(R.drawable.ic_place_edit)
                    ivMoneyPlaceIcon.imageTintList = android.content.res.ColorStateList.valueOf(pal.accent)
                }
            }
        }
    }

    private fun applyAppearancePalette() {
        val pal = KalamColors.current(this)
        val cslAccent = android.content.res.ColorStateList.valueOf(pal.accent)
        val cslOnAccent = android.content.res.ColorStateList.valueOf(pal.onAccent)
        val cslHigh = android.content.res.ColorStateList.valueOf(pal.containerHigh)
        val cslOnSurface = android.content.res.ColorStateList.valueOf(pal.onSurface)

        // Always-green ticked badge colors across ALL Appearance themes
        val tickBg = KalamColors.tickContainer(this)
        val tickStroke = KalamColors.tickContainerStroke(this)
        val onTickBg = KalamColors.onTickContainer(this)
        val tickMain = KalamColors.tickFill(this)
        val onTickMain = KalamColors.onTick(this)

        rootContainer.setBackgroundColor(pal.surface)

        fun pillDrawable(bg: Int, stroke: Int, radiusDp: Int): GradientDrawable =
            GradientDrawable().apply {
                cornerRadius = dp(radiusDp).toFloat()
                setColor(bg)
                setStroke(dp(1), stroke)
            }

        fun ovalDrawable(bg: Int): GradientDrawable =
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(bg)
            }

        // Home screen chrome (uses global app theme)
        val homePal = KalamColors.colorsFor(this, viewModel.current().settings.accentTheme)
        val cslHomeAccent = android.content.res.ColorStateList.valueOf(homePal.accent)
        val cslHomeOnAccent = android.content.res.ColorStateList.valueOf(homePal.onAccent)
        tvHomeTitle.setTextColor(pal.onSurface)
        tvHomeSubtitle.setTextColor(pal.onSurfaceVariant)
        btnHomeAppearance.background = pillDrawable(homePal.container, homePal.outlineVariant, 20)
        homeAppearanceDot.imageTintList = cslHomeAccent
        homeSettingsCard.setCardBackgroundColor(homePal.container)
        homeSettingsCard.strokeColor = homePal.outlineVariant
        btnHomeSettings.imageTintList = cslOnSurface
        homeSummaryCard.setCardBackgroundColor(android.graphics.Color.TRANSPARENT)
        homeSummaryCard.strokeWidth = 0
        tvHomeTotalLabel.setTextColor(pal.onSurfaceVariant)
        tvHomeTotalSaved.setTextColor(pal.onSurface)
        tvHomeActiveCount.background = pillDrawable(homePal.accentContainer, homePal.accentContainerStroke, 14)
        tvHomeActiveCount.setTextColor(homePal.onAccentContainer)
        tvHomeOverallMeta.setTextColor(pal.onSurfaceVariant)
        fabNewGoal.backgroundTintList = cslHomeAccent
        fabNewGoal.setTextColor(homePal.onAccent)
        fabNewGoal.iconTint = cslHomeOnAccent

        // Board screen chrome (uses active pot's own theme!)
        btnBackToGoals.imageTintList = cslOnSurface
        tvTitle.setTextColor(pal.onSurface)
        tvSubtitle.setTextColor(pal.onSurfaceVariant)
        btnBoardAppearance.background = pillDrawable(pal.container, pal.outlineVariant, 20)
        boardAppearanceDot.imageTintList = cslAccent
        boardIconsCard.setCardBackgroundColor(pal.container)
        boardIconsCard.strokeColor = pal.outlineVariant
        divStatsLog.setBackgroundColor(pal.outlineVariant)
        divLogSettings.setBackgroundColor(pal.outlineVariant)
        btnStats.imageTintList = cslOnSurface
        btnHistory.imageTintList = cslOnSurface
        btnSettings.imageTintList = cslOnSurface

        summaryCard.setCardBackgroundColor(pal.container)
        summaryCard.strokeColor = pal.outlineVariant
        tvBoardSavedLabel.setTextColor(pal.onSurfaceVariant)
        tvSavedAmount.setTextColor(pal.onSurface)
        btnAdjustGoal.background = pillDrawable(pal.accentContainer, pal.accentContainerStroke, 14)
        btnAdjustGoal.setTextColor(pal.onAccentContainer)

        // BOXES chip stays ALWAYS GREEN to reinforce green = ticked
        chipBoxes.setCardBackgroundColor(tickBg)
        chipBoxes.strokeColor = tickStroke
        tvBoardBoxesLabel.setTextColor(onTickBg)
        tvCheckedCount.setTextColor(onTickBg)

        chipLeft.setCardBackgroundColor(pal.containerHigh)
        tvBoardLeftLabel.setTextColor(pal.onSurfaceVariant)
        tvRemainingAmount.setTextColor(pal.onSurface)
        statusDot.background = ovalDrawable(tickMain)
        tvSaveStatus.setTextColor(pal.onSurfaceVariant)
        tvHint.setTextColor(pal.onSurfaceVariant)

        // Pair card + always-green Tick both button
        pairCard.setCardBackgroundColor(pal.container)
        pairCard.strokeColor = pal.outlineVariant
        tvPairTitle.setTextColor(pal.accent)
        tvPairWeek.setTextColor(pal.onSurfaceVariant)
        tvPairFormula.setTextColor(pal.onSurface)
        tvPairSteady.setTextColor(pal.onSurfaceVariant)
        btnTickPair.backgroundTintList = android.content.res.ColorStateList.valueOf(tickMain)
        btnTickPair.setTextColor(onTickMain)

        // Stats strip
        statsStrip.setCardBackgroundColor(pal.container)
        statsStrip.strokeColor = pal.outlineVariant
        tvStripStreak.setTextColor(pal.onSurface)
        tvStripMeta.setTextColor(pal.onSurfaceVariant)

        boardGridCard.setCardBackgroundColor(pal.containerLow)
        boardGridCard.strokeColor = pal.outlineVariant

        if (bottomDock is MaterialCardView) {
            val dock = bottomDock as MaterialCardView
            dock.setCardBackgroundColor(pal.container)
            dock.strokeColor = pal.outlineVariant
        }
        btnUndo.backgroundTintList = cslHigh
        btnUndo.setTextColor(pal.onSurface)
        btnUndo.iconTint = cslOnSurface
        btnSave.backgroundTintList = cslAccent
        btnSave.setTextColor(pal.onAccent)
        btnSave.iconTint = cslOnAccent
        btnShare.backgroundTintList = cslHigh
        btnShare.setTextColor(pal.onSurface)
        btnShare.iconTint = cslOnSurface

        auroraBackdrop.invalidate()
        homeProgressRing.invalidate()
        homeWavyProgress.invalidate()
        kudukkaPot.invalidate()
        wavyProgress.invalidate()
        streakFlame.invalidate()
        savingsGrid.invalidate()
    }

    private fun renderGoalsHome(appState: AppState, animateMeters: Boolean) {
        val s = appState.settings
        val active = appState.activeGoals
        val archived = appState.archivedGoals

        // Home always uses the global app theme
        KalamColors.activeAccent = s.accentTheme
        val totalSavedAll = active.sumOf { it.totalSaved() }
        val totalGoalAll = active.sumOf { it.totalGoal() }
        val overallFrac = if (totalGoalAll > 0L) {
            (totalSavedAll.toDouble() / totalGoalAll.toDouble()).coerceIn(0.0, 1.0).toFloat()
        } else 0f
        val overallPct = (overallFrac * 100f).toInt().coerceIn(0, 100)

        animateMoney(tvHomeTotalSaved, lastDisplayedHomeTotal, totalSavedAll, s.currencySymbol, s.currencyCode, isHome = true)
        tvHomeActiveCount.text = if (active.isEmpty()) {
            getString(R.string.home_hero_filled, overallPct)
        } else if (active.size == 1) {
            "${getString(R.string.home_hero_filled, overallPct)} • ${getString(R.string.select_goal_active_singular)}"
        } else {
            "${getString(R.string.home_hero_filled, overallPct)} • ${getString(R.string.select_goal_active_count, active.size)}"
        }
        tvHomeOverallMeta.text = if (active.isEmpty()) {
            getString(R.string.home_hero_empty_cta)
        } else {
            "${MoneyFormatter.format(totalSavedAll, s.currencySymbol, s.currencyCode)} / ${MoneyFormatter.format(totalGoalAll, s.currencySymbol, s.currencyCode)}"
        }
        homeHeroPot.accentOverride = s.accentTheme
        homeHeroPot.setProgress(overallFrac, animate = animateMeters)
        homeHeroPot.contentDescription = getString(R.string.a11y_pot_description, overallPct)
        auroraBackdrop.setProgress(overallFrac)
        homeProgressRing.setProgress(overallFrac, animate = animateMeters)
        homeWavyProgress.setProgress(overallFrac, animate = animateMeters)

        goalsHomeList.removeAllViews()
        val motion = android.animation.ValueAnimator.areAnimatorsEnabled()
        var animIdx = 0

        fun addCardWithEntrance(card: View) {
            goalsHomeList.addView(card)
            if (motion && animateMeters) {
                card.alpha = 0f
                card.translationY = dp(18).toFloat()
                card.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay((animIdx * 45L).coerceAtMost(240L))
                    .setDuration(280L)
                    .setInterpolator(android.view.animation.OvershootInterpolator(0.8f))
                    .start()
                animIdx++
            }
        }

        val periodPhrase = when (com.kalam100.app.data.GreetingHelper.currentPeriod()) {
            com.kalam100.app.data.GreetingHelper.Period.MORNING -> getString(R.string.greeting_morning)
            com.kalam100.app.data.GreetingHelper.Period.AFTERNOON -> getString(R.string.greeting_afternoon)
            com.kalam100.app.data.GreetingHelper.Period.EVENING -> getString(R.string.greeting_evening)
            com.kalam100.app.data.GreetingHelper.Period.NIGHT -> getString(R.string.greeting_night)
        }
        val greetingText = com.kalam100.app.data.GreetingHelper.formatGreeting(periodPhrase, s.userName)
        val homePal = KalamColors.colorsFor(this, s.accentTheme)
        goalsHomeList.addView(TextView(this).apply {
            text = greetingText
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 23f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(homePal.onSurface)
            setPadding(dp(6), dp(2), dp(6), dp(6))
        })

        if (active.isNotEmpty()) {
            goalsHomeList.addView(sectionHeader(getString(R.string.home_pots_section)))
            active.forEach { goal ->
                addCardWithEntrance(buildGoalCard(goal, appState, archivedSection = false))
            }
        }
        if (archived.isNotEmpty()) {
            goalsHomeList.addView(sectionHeader(getString(R.string.goals_archived_section)))
            archived.forEach { goal ->
                addCardWithEntrance(buildGoalCard(goal, appState, archivedSection = true))
            }
        }
    }

    private fun sectionHeader(label: String): TextView = TextView(this).apply {
        text = label.uppercase(Locale.getDefault())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        letterSpacing = 0.08f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setTextColor(KalamColors.onSurfaceVariant(this@MainActivity))
        setPadding(dp(6), dp(8), dp(6), dp(8))
    }

    private fun buildGoalCard(goal: GoalBoard, appState: AppState, archivedSection: Boolean): View {
        val s = appState.settings
        val complete = goal.isComplete()
        val effAccent = KalamColors.effectiveAccent(goal, s)
        val potPal = KalamColors.colorsFor(this, effAccent)
        val weekStreak = com.kalam100.app.data.HabitCalculator.weeklyStreak(goal)
        val frac = goal.progressFraction().toFloat().coerceIn(0f, 1f)
        val pct = (goal.progressPercent()).toInt().coerceIn(0, 100)

        val cardBg = when {
            archivedSection -> KalamColors.surfaceContainerLow(this@MainActivity)
            complete -> KalamColors.tickContainer(this@MainActivity)
            else -> potPal.accentContainer
        }
        val cardStroke = when {
            archivedSection -> KalamColors.outlineVariant(this@MainActivity)
            complete -> KalamColors.positiveRim(this@MainActivity)
            else -> potPal.accentContainerStroke
        }
        val titleColor = when {
            archivedSection -> KalamColors.onSurface(this@MainActivity)
            complete -> KalamColors.onPositiveContainer(this@MainActivity)
            else -> potPal.onAccentContainer
        }
        val subColor = when {
            archivedSection -> KalamColors.onSurfaceVariant(this@MainActivity)
            complete -> KalamColors.onPositiveContainer(this@MainActivity)
            else -> KalamColors.onSurfaceVariant(this@MainActivity)
        }
        val pctColor = when {
            archivedSection -> KalamColors.onSurfaceVariant(this@MainActivity)
            complete -> KalamColors.positive(this@MainActivity)
            else -> potPal.accent
        }

        val card = MaterialCardView(this).apply {
            radius = dp(28).toFloat()
            cardElevation = if (archivedSection) 0f else dp(1).toFloat()
            strokeWidth = dp(1)
            setCardBackgroundColor(cardBg)
            strokeColor = cardStroke
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        attachExpressiveSpring(card)

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(10))
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        // Mini floating pot + mini 10x10 dot-grid cluster
        val visualCluster = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(12) }
        }
        val miniPot = KudukkaPotView(this).apply {
            showCenterPercent = false
            accentOverride = effAccent
            floatingHero = false
            setProgress(frac, animate = false)
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(6) }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val miniBoard = MiniBoardView(this).apply {
            accentOverride = effAccent
            setGoal(goal)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(
                    if (archivedSection) KalamColors.surfaceContainerHigh(this@MainActivity)
                    else KalamColors.surfaceContainer(this@MainActivity)
                )
                setStroke(dp(1), cardStroke)
            }
            setPadding(dp(3), dp(3), dp(3), dp(3))
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        visualCluster.addView(miniPot)
        visualCluster.addView(miniBoard)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(TextView(this).apply {
            text = goal.title
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(titleColor)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            maxLines = 1
        })
        if (weekStreak.currentWeeks > 0 && !archivedSection) {
            titleRow.addView(StreakFlameView(this).apply {
                setStreak(weekStreak.currentWeeks)
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(4) }
                contentDescription = getString(R.string.stats_week_streak)
            })
        }
        titleRow.addView(TextView(this).apply {
            text = "$pct%"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            fontFeatureSettings = "tnum"
            setTextColor(pctColor)
        })

        val savedStr = MoneyFormatter.format(goal.totalSaved(), s.currencySymbol, s.currencyCode)
        val totalStr = MoneyFormatter.format(goal.totalGoal(), s.currencySymbol, s.currencyCode)
        val baseMeta = getString(R.string.goals_meta_format, savedStr, totalStr, goal.checkedCount(), goal.boxCount)
        val locLabel = if (goal.potLocationTag.isNotBlank()) {
            com.kalam100.app.data.HabitCalculator.moneyPlaceDisplayLabel(
                goal.potLocationTag,
                goal.potLocationNote,
                getString(R.string.money_place_kudukka),
                getString(R.string.money_place_bank),
                getString(R.string.money_place_custom)
            )
        } else ""
        val metaText = if (locLabel.isNotEmpty()) "$baseMeta • $locLabel" else baseMeta

        col.addView(titleRow)
        col.addView(TextView(this).apply {
            text = metaText
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            fontFeatureSettings = "tnum"
            setTextColor(subColor)
            setPadding(0, dp(2), 0, dp(7))
            maxLines = 2
        })

        // Slim rounded progress bar tinted with pot's theme (green when complete)
        val track = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(
                    if (archivedSection) KalamColors.surfaceContainerHigh(this@MainActivity)
                    else KalamColors.surfaceContainer(this@MainActivity)
                )
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(7))
        }
        val fillWeight = if (frac <= 0f) 0f else frac.coerceAtLeast(0.03f)
        track.addView(View(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(pctColor)
            }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, fillWeight)
        })
        track.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, (1f - fillWeight).coerceAtLeast(0f))
        })
        col.addView(track)

        val chevron = ImageView(this).apply {
            setImageResource(R.drawable.ic_chevron_right)
            setColorFilter(if (archivedSection) KalamColors.onSurfaceVariant(this@MainActivity) else pctColor)
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginStart = dp(8) }
        }

        topRow.addView(visualCluster)
        topRow.addView(col)
        topRow.addView(chevron)
        outer.addView(topRow)

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(6), 0, 0)
        }
        actions.addView(goalActionChip(getString(R.string.goals_edit), KalamColors.onSurfaceVariant(this)) {
            Sheets.showGoalFormDialog(this, goal, s) { title, targetAmt, count, year, alloc ->
                viewModel.editGoal(goal.id, title, targetAmt, count, year, alloc)
                val exact = MoneyFormatter.format(alloc.sum(), s.currencySymbol, s.currencyCode)
                showSnack(getString(R.string.goal_updated_exact, count, exact))
            }
        })
        actions.addView(
            goalActionChip(
                getString(if (archivedSection) R.string.goals_unarchive else R.string.goals_archive),
                KalamColors.onSurfaceVariant(this)
            ) {
                viewModel.setArchived(goal.id, !archivedSection)
                showSnack(getString(if (!archivedSection) R.string.msg_goal_archived else R.string.msg_goal_unarchived, goal.title))
            }
        )
        if (appState.goals.size > 1) {
            actions.addView(
                goalActionChip(getString(R.string.action_delete), ContextCompat.getColor(this, R.color.m3_danger)) {
                    MaterialAlertDialogBuilder(this, R.style.KalamDialogTheme)
                        .setTitle(getString(R.string.goals_delete_title, goal.title))
                        .setMessage(getString(R.string.goals_delete_message))
                        .setPositiveButton(R.string.action_delete) { _, _ ->
                            viewModel.deleteGoal(goal.id)
                            showSnack(getString(R.string.msg_goal_deleted, goal.title))
                        }
                        .setNegativeButton(R.string.action_cancel, null)
                        .show()
                }
            )
        }
        outer.addView(actions)

        card.addView(outer)
        card.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            openGoalBoard(goal.id, scrollToTop = true)
        }
        return card
    }

    private fun goalActionChip(label: String, textColor: Int, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(textColor)
            val typed = TypedValue()
            theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, typed, true)
            setBackgroundResource(typed.resourceId)
            setPadding(dp(10), dp(6), dp(10), dp(4))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClick()
            }
        }

    private fun handleBoxTap(index: Int) {
        val app = viewModel.current()
        val goal = app.activeGoal
        if (goal.isTicked(index) && app.settings.confirmUntick) {
            val amt = MoneyFormatter.format(goal.amountFor(index), app.settings.currencySymbol, app.settings.currencyCode)
            MaterialAlertDialogBuilder(this, R.style.KalamDialogTheme)
                .setTitle(getString(R.string.confirm_untick_title, amt))
                .setMessage(getString(R.string.confirm_untick_message, index))
                .setPositiveButton(R.string.cell_btn_untick) { _, _ -> performToggle(index) }
                .setNegativeButton(R.string.action_cancel, null)
                .show()
            return
        }
        performToggle(index)
    }

    private fun performToggle(index: Int) {
        val wasComplete = viewModel.currentGoal().isComplete()
        val (nowTicked, newCount) = viewModel.toggleBox(index)
        val app = viewModel.current()
        val goal = app.activeGoal
        val s = app.settings
        val amt = MoneyFormatter.format(goal.amountFor(index), s.currencySymbol, s.currencyCode)
        val timeStr = timeFormat.format(Date())

        lastStatusMessage = getString(
            if (nowTicked) R.string.status_ticked else R.string.status_unticked,
            amt,
            timeStr
        )
        tvSaveStatus.text = lastStatusMessage
        popView(tvSavedAmount, 1.07f)
        popView(tvCheckedCount, 1.09f)
        popView(kudukkaPot, 1.12f)

        if (nowTicked && !wasComplete && goal.isComplete()) {
            sfx.playGoalComplete()
            kudukkaPot.celebrateMilestone()
            savingsGrid.triggerCelebration(isFull = true)
            showGoalCompleteCelebration(goal)
        } else if (nowTicked && isMilestone(newCount, goal.boxCount)) {
            sfx.playMilestone()
            kudukkaPot.celebrateMilestone()
            showSnack(getString(R.string.msg_milestone, newCount, goal.boxCount))
        } else if (nowTicked) {
            sfx.playCoin()
        } else {
            sfx.playUndo()
        }
    }

    private fun showGoalCompleteCelebration(goal: GoalBoard) {
        val app = viewModel.current()
        val stats = com.kalam100.app.data.StatsCalculator.calculate(goal)
        Sheets.showGoalCompleteSheet(
            activity = this,
            goal = goal,
            settings = app.settings,
            stats = stats,
            onShareAchievement = { sharePosterImage() },
            onStartNewGoal = {
                Sheets.showGoalFormDialog(this, null, app.settings) { title, target, count, year, alloc ->
                    lastStatusMessage = null
                    val created = viewModel.createGoal(title, target, count, year, alloc)
                    openGoalBoard(created.id, scrollToTop = true)
                    showSnack(getString(R.string.msg_goal_created, created.title))
                }
            },
            onMessage = { msg -> showSnack(msg) }
        )
    }

    private fun isMilestone(count: Int, total: Int): Boolean {
        if (total == 100) return count == 25 || count == 50 || count == 75
        val q = (total / 4).coerceAtLeast(1)
        return count == q || count == q * 2 || count == q * 3
    }

    private fun showCellDetailDialog(index: Int) {
        val app = viewModel.current()
        val goal = app.activeGoal
        val s = app.settings
        val amountStr = MoneyFormatter.format(goal.amountFor(index), s.currencySymbol, s.currencyCode)
        val isTicked = goal.isTicked(index)
        val ts = goal.ticked[index]
        val existingNote = goal.notes[index].orEmpty()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padH = (20 * resources.displayMetrics.density).toInt()
            val padV = (10 * resources.displayMetrics.density).toInt()
            setPadding(padH, padV, padH, padV)
        }
        container.addView(TextView(this).apply {
            text = if (isTicked && ts != null) {
                getString(R.string.cell_status_ticked, index, dateTimeFormat.format(Date(ts)))
            } else {
                getString(R.string.cell_status_pending, index)
            }
            setTextColor(KalamColors.onSurfaceVariant(this@MainActivity))
            textSize = 13.5f
        })
        val noteInput = EditText(this).apply {
            hint = getString(R.string.cell_note_hint)
            setText(existingNote)
            maxLines = 2
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (12 * resources.displayMetrics.density).toInt()
            }
        }
        container.addView(noteInput)

        val builder = MaterialAlertDialogBuilder(this, R.style.KalamDialogTheme)
            .setTitle(amountStr)
            .setView(container)
            .setPositiveButton(if (isTicked) R.string.cell_btn_save_note else R.string.cell_btn_tick_save) { _, _ ->
                viewModel.saveNoteAndMaybeTick(index, noteInput.text.toString(), tickIfPending = !isTicked)
                showSnack(getString(if (!isTicked) R.string.msg_ticked_saved else R.string.msg_note_saved, amountStr))
            }
            .setNeutralButton(if (isTicked) R.string.cell_btn_untick else R.string.action_close) { _, _ ->
                if (isTicked) handleBoxTap(index)
            }
        if (isTicked) {
            builder.setNegativeButton(R.string.action_cancel, null)
        }
        builder.show()
    }

    private fun openGoalsSheet() {
        val app = viewModel.current()
        Sheets.showGoalsSheet(
            activity = this,
            state = app,
            onSwitch = { id ->
                lastStatusMessage = null
                viewModel.switchGoal(id)
            },
            onCreateNew = {
                Sheets.showGoalFormDialog(this, null, app.settings) { title, target, count, year, alloc ->
                    lastStatusMessage = null
                    val created = viewModel.createGoal(title, target, count, year, alloc)
                    showSnack(getString(R.string.msg_goal_created, created.title))
                }
            },
            onEdit = { target ->
                Sheets.showGoalFormDialog(this, target, app.settings) { title, targetAmt, count, year, alloc ->
                    viewModel.editGoal(target.id, title, targetAmt, count, year, alloc)
                    val exact = MoneyFormatter.format(alloc.sum(), app.settings.currencySymbol, app.settings.currencyCode)
                    showSnack(getString(R.string.goal_updated_exact, count, exact))
                }
            },
            onArchiveToggle = { target, archive ->
                viewModel.setArchived(target.id, archive)
                showSnack(getString(if (archive) R.string.msg_goal_archived else R.string.msg_goal_unarchived, target.title))
            },
            onDelete = { target ->
                viewModel.deleteGoal(target.id)
                showSnack(getString(R.string.msg_goal_deleted, target.title))
            }
        )
    }

    private fun openSettingsSheet() {
        val app = viewModel.current()
        Sheets.showSettingsSheet(
            activity = this,
            state = app,
            onCurrency = {
                Sheets.showCurrencyPicker(this, app) { code, symbol ->
                    viewModel.updateCurrency(code, symbol)
                    showSnack(getString(R.string.msg_currency_changed, viewModel.current().settings.currencyPillText()))
                }
            },
            onTheme = { mode -> viewModel.updateTheme(mode) },
            onLanguage = { lang -> viewModel.updateLanguage(lang) },
            onConfirmUntick = { enabled -> viewModel.updateConfirmUntick(enabled) },
            onReminderChanged = { enabled, hour, minute ->
                if (!enabled) {
                    viewModel.updateReminder(false, hour, minute)
                    showSnack(getString(R.string.msg_reminder_disabled))
                } else {
                    pendingReminderHour = hour
                    pendingReminderMinute = minute
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.updateReminder(true, hour, minute)
                        val t = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
                        showSnack(getString(R.string.msg_reminder_enabled, t))
                    }
                }
            },
            onEditGoal = {
                Sheets.showGoalFormDialog(this, app.activeGoal, app.settings) { title, targetAmt, count, year, alloc ->
                    viewModel.editGoal(app.activeGoal.id, title, targetAmt, count, year, alloc)
                    val exact = MoneyFormatter.format(alloc.sum(), app.settings.currencySymbol, app.settings.currencyCode)
                    showSnack(getString(R.string.goal_updated_exact, count, exact))
                }
            },
            onExportJson = {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                exportBackupLauncher.launch("kudukka_backup_$stamp.json")
            },
            onShareJson = { shareJsonBackup() },
            onImportJson = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
            onSaveGallery = { savePosterToGallery() },
            onReset = { confirmResetActiveGoal() },
            onSupportDeveloper = {
                Sheets.showSupportDeveloperSheet(this) { msg -> showSnack(msg) }
            },
            onSavingDay = { day ->
                viewModel.updateSavingDay(day)
                showSnack("${getString(R.string.settings_saving_day)}: ${Sheets.dayName(this, day)}")
            },
            onPotLocation = {
                val g = viewModel.currentGoal()
                Sheets.showPotLocationDialog(this, g) { tag, note ->
                    viewModel.updateGoalHabit(g.id, g.savingDayOfWeek, tag, note)
                    showSnack(getString(R.string.pot_check_saved))
                }
            },
            onGoalNotifs = { enabled ->
                viewModel.updateGoalNotifications(viewModel.currentGoal().id, enabled)
            },
            onSnoozeTime = { h, m ->
                viewModel.updateSnoozeTime(h, m)
                showSnack(String.format(Locale.getDefault(), "%s: %02d:%02d", getString(R.string.settings_snooze_time), h, m))
            },
            onQuietHours = { startH, endH ->
                viewModel.updateQuietHours(startH, endH)
                showSnack(getString(R.string.settings_quiet_hours_range, startH, endH))
            },
            onStreakNudge = { enabled -> viewModel.updateStreakNudge(enabled) },
            onMilestoneNotifs = { enabled -> viewModel.updateMilestoneNotif(enabled) },
            onAboutKudukka = { showWelcomeScreen(isAboutMode = true) },
            onAppIcon = {
                val app = viewModel.current()
                Sheets.showAppIconSheet(this, app.settings.appIcon) { iconId, label ->
                    viewModel.updateAppIcon(iconId)
                    showSnack(getString(R.string.msg_app_icon_changed, label))
                }
            },
            onSoundEnabled = { enabled ->
                sfx.enabled = enabled
                viewModel.updateSoundEnabled(enabled)
                if (enabled) sfx.playCoin()
            },
            onEditName = {
                Sheets.showNamePromptDialog(
                    activity = this,
                    currentName = viewModel.current().settings.userName,
                    isFirstTime = false
                ) { name ->
                    viewModel.saveUserName(name, markPromptSeen = true)
                }
            }
        )
    }

    private fun confirmResetActiveGoal() {
        val app = viewModel.current()
        val g = app.activeGoal
        if (g.checkedCount() == 0) {
            showSnack(getString(R.string.msg_board_empty))
            return
        }
        val savedStr = MoneyFormatter.format(g.totalSaved(), app.settings.currencySymbol, app.settings.currencyCode)
        MaterialAlertDialogBuilder(this, R.style.KalamDialogTheme)
            .setTitle(R.string.reset_title)
            .setMessage(getString(R.string.reset_message, g.checkedCount(), savedStr, g.title))
            .setPositiveButton(R.string.action_reset) { _, _ ->
                lastStatusMessage = null
                viewModel.resetActiveGoal()
                showSnack(getString(R.string.msg_board_cleared))
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun showShareDialog() {
        val options = arrayOf(
            getString(R.string.export_share_image),
            getString(R.string.export_save_gallery),
            getString(R.string.export_share_summary)
        )
        MaterialAlertDialogBuilder(this, R.style.KalamDialogTheme)
            .setTitle(R.string.export_title)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> sharePosterImage()
                    1 -> savePosterToGallery()
                    2 -> shareTextSummary()
                }
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun shareTextSummary() {
        val app = viewModel.current()
        val g = app.activeGoal
        val s = app.settings
        val summary = getString(
            R.string.export_summary_text,
            g.title,
            MoneyFormatter.format(g.totalSaved(), s.currencySymbol, s.currencyCode),
            MoneyFormatter.format(g.totalGoal(), s.currencySymbol, s.currencyCode),
            g.checkedCount(),
            g.boxCount,
            String.format(Locale.US, "%.1f%%", g.progressPercent())
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, summary)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.export_title)))
    }

    private fun shareJsonBackup() {
        runCatching {
            val exportDir = File(cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "kudukka_backup.json")
            outFile.writeText(viewModel.exportJson(), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, getString(R.string.settings_share_json)))
        }.onFailure { err ->
            showSnack(getString(R.string.msg_backup_failed, err.localizedMessage ?: "error"))
        }
    }

    private fun sharePosterImage() {
        runCatching {
            val app = viewModel.current()
            val g = app.activeGoal
            val s = app.settings
            val bitmap = BoardExporter.renderPosterBitmap(this, g, s, viewModel.currentStats())
            val exportDir = File(cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, "kudukka_progress.png")
            FileOutputStream(outFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", outFile)
            val summary = getString(
                R.string.export_summary_text,
                g.title,
                MoneyFormatter.format(g.totalSaved(), s.currencySymbol, s.currencyCode),
                MoneyFormatter.format(g.totalGoal(), s.currencySymbol, s.currencyCode),
                g.checkedCount(),
                g.boxCount,
                String.format(Locale.US, "%.1f%%", g.progressPercent())
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, summary)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, getString(R.string.export_share_image)))
        }.onFailure { err ->
            showSnack(getString(R.string.msg_image_failed, err.localizedMessage ?: "error"))
        }
    }

    private fun savePosterToGallery() {
        runCatching {
            val app = viewModel.current()
            val bitmap = BoardExporter.renderPosterBitmap(this, app.activeGoal, app.settings, viewModel.currentStats())
            val filename = "Kudukka_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Kudukka")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Cannot create MediaStore row")
            contentResolver.openOutputStream(uri)?.use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) error("PNG write failed")
            } ?: error("Cannot write image")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
            }
        }.onSuccess {
            showSnack(getString(R.string.msg_image_saved))
        }.onFailure { err ->
            showSnack(getString(R.string.msg_image_failed, err.localizedMessage ?: "error"))
        }
    }

    private fun showSnack(message: String) {
        val anchor = if (showingBoard) bottomDock else fabNewGoal
        Snackbar.make(rootContainer, message, Snackbar.LENGTH_SHORT)
            .setAnchorView(anchor)
            .show()
    }

    companion object {
        private const val KEY_SCROLL_Y = "scroll_y"
        private const val KEY_SHOWING_BOARD = "showing_board"
        const val EXTRA_OPEN_ACTIVE_GOAL = "open_active_goal"
        const val EXTRA_OPEN_CELEBRATION = "open_celebration"
        const val EXTRA_SHARE_ACHIEVEMENT = "share_achievement"
    }
}
