package com.kalam100.app.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import com.kalam100.app.data.AppSettings

/**
 * Full-app Material 3 Expressive color system supporting 4 user-selectable
 * appearance palettes (Green, Red, Purple, Burgundy) in both Light & Dark modes.
 * Every palette is tuned for WCAG AA contrast on surfaces, unticked tiles,
 * ticked pills, and tonal containers.
 */
object KalamColors {

    data class PaletteColors(
        val surface: Int,
        val container: Int,
        val containerLow: Int,
        val containerHigh: Int,
        val outlineVariant: Int,
        val onSurface: Int,
        val onSurfaceVariant: Int,
        val tileUnticked: Int,
        val tileUntickedStroke: Int,
        val tileUntickedText: Int,
        val accent: Int,
        val accentBright: Int,
        val accentRim: Int,
        val onAccent: Int,
        val accentContainer: Int,
        val accentContainerStroke: Int,
        val onAccentContainer: Int
    )

    data class AppearancePalette(
        val id: String,
        val light: PaletteColors,
        val dark: PaletteColors
    )

    @Volatile
    var activeAccent: String = AppSettings.ACCENT_GREEN

    private val greenPalette = AppearancePalette(
        id = AppSettings.ACCENT_GREEN,
        light = PaletteColors(
            surface = Color.parseColor("#F5F7F5"),
            container = Color.parseColor("#FFFFFF"),
            containerLow = Color.parseColor("#EDF0ED"),
            containerHigh = Color.parseColor("#E5EAE6"),
            outlineVariant = Color.parseColor("#D4DCD6"),
            onSurface = Color.parseColor("#161D18"),
            onSurfaceVariant = Color.parseColor("#4E5B53"),
            tileUnticked = Color.parseColor("#E7EBE8"),
            tileUntickedStroke = Color.parseColor("#D2DAD4"),
            tileUntickedText = Color.parseColor("#18201C"),
            accent = Color.parseColor("#15803D"),
            accentBright = Color.parseColor("#16A34A"),
            accentRim = Color.parseColor("#4ADE80"),
            onAccent = Color.parseColor("#FFFFFF"),
            accentContainer = Color.parseColor("#DCFCE7"),
            accentContainerStroke = Color.parseColor("#86EFAC"),
            onAccentContainer = Color.parseColor("#14532D")
        ),
        dark = PaletteColors(
            surface = Color.parseColor("#101412"),
            container = Color.parseColor("#181D1A"),
            containerLow = Color.parseColor("#141916"),
            containerHigh = Color.parseColor("#22272D"),
            outlineVariant = Color.parseColor("#2A332E"),
            onSurface = Color.parseColor("#ECF2EE"),
            onSurfaceVariant = Color.parseColor("#9FAEA5"),
            tileUnticked = Color.parseColor("#22272D"),
            tileUntickedStroke = Color.parseColor("#303740"),
            tileUntickedText = Color.parseColor("#E7EDEA"),
            accent = Color.parseColor("#4ADE80"),
            accentBright = Color.parseColor("#6EE79B"),
            accentRim = Color.parseColor("#86EFAC"),
            onAccent = Color.parseColor("#052E16"),
            accentContainer = Color.parseColor("#143322"),
            accentContainerStroke = Color.parseColor("#226341"),
            onAccentContainer = Color.parseColor("#86EFAC")
        )
    )

    private val redPalette = AppearancePalette(
        id = AppSettings.ACCENT_RED,
        light = PaletteColors(
            surface = Color.parseColor("#FAF5F5"),
            container = Color.parseColor("#FFFFFF"),
            containerLow = Color.parseColor("#F3EBEB"),
            containerHigh = Color.parseColor("#EDE2E2"),
            outlineVariant = Color.parseColor("#DFCECE"),
            onSurface = Color.parseColor("#1E1515"),
            onSurfaceVariant = Color.parseColor("#624E4E"),
            tileUnticked = Color.parseColor("#ECE4E4"),
            tileUntickedStroke = Color.parseColor("#DACACA"),
            tileUntickedText = Color.parseColor("#241919"),
            accent = Color.parseColor("#C62828"),
            accentBright = Color.parseColor("#DC2626"),
            accentRim = Color.parseColor("#FCA5A5"),
            onAccent = Color.parseColor("#FFFFFF"),
            accentContainer = Color.parseColor("#FEE2E2"),
            accentContainerStroke = Color.parseColor("#FCA5A5"),
            onAccentContainer = Color.parseColor("#7F1D1D")
        ),
        dark = PaletteColors(
            surface = Color.parseColor("#161010"),
            container = Color.parseColor("#1F1717"),
            containerLow = Color.parseColor("#1B1313"),
            containerHigh = Color.parseColor("#2B2020"),
            outlineVariant = Color.parseColor("#3C2C2C"),
            onSurface = Color.parseColor("#F3EAEA"),
            onSurfaceVariant = Color.parseColor("#B59E9E"),
            tileUnticked = Color.parseColor("#2A2020"),
            tileUntickedStroke = Color.parseColor("#3C2E2E"),
            tileUntickedText = Color.parseColor("#EFE5E5"),
            accent = Color.parseColor("#F87171"),
            accentBright = Color.parseColor("#FCA5A5"),
            accentRim = Color.parseColor("#FECACA"),
            onAccent = Color.parseColor("#3B0A0A"),
            accentContainer = Color.parseColor("#3B1818"),
            accentContainerStroke = Color.parseColor("#7F1D1D"),
            onAccentContainer = Color.parseColor("#FECACA")
        )
    )

    private val purplePalette = AppearancePalette(
        id = AppSettings.ACCENT_PURPLE,
        light = PaletteColors(
            surface = Color.parseColor("#F7F5FB"),
            container = Color.parseColor("#FFFFFF"),
            containerLow = Color.parseColor("#EFEBF6"),
            containerHigh = Color.parseColor("#E8E2F2"),
            outlineVariant = Color.parseColor("#D7CDE6"),
            onSurface = Color.parseColor("#1B1523"),
            onSurfaceVariant = Color.parseColor("#5A4E6C"),
            tileUnticked = Color.parseColor("#EAE5F3"),
            tileUntickedStroke = Color.parseColor("#D5CAE7"),
            tileUntickedText = Color.parseColor("#201929"),
            accent = Color.parseColor("#7E22CE"),
            accentBright = Color.parseColor("#9333EA"),
            accentRim = Color.parseColor("#D8B4FE"),
            onAccent = Color.parseColor("#FFFFFF"),
            accentContainer = Color.parseColor("#F3E8FF"),
            accentContainerStroke = Color.parseColor("#D8B4FE"),
            onAccentContainer = Color.parseColor("#4C1D95")
        ),
        dark = PaletteColors(
            surface = Color.parseColor("#131018"),
            container = Color.parseColor("#1B1722"),
            containerLow = Color.parseColor("#17131D"),
            containerHigh = Color.parseColor("#272133"),
            outlineVariant = Color.parseColor("#372F46"),
            onSurface = Color.parseColor("#EFEAF6"),
            onSurfaceVariant = Color.parseColor("#AAA0BD"),
            tileUnticked = Color.parseColor("#262031"),
            tileUntickedStroke = Color.parseColor("#382F48"),
            tileUntickedText = Color.parseColor("#EAE4F2"),
            accent = Color.parseColor("#C084FC"),
            accentBright = Color.parseColor("#D8B4FE"),
            accentRim = Color.parseColor("#E9D5FF"),
            onAccent = Color.parseColor("#2E1065"),
            accentContainer = Color.parseColor("#2E1B47"),
            accentContainerStroke = Color.parseColor("#6B21A8"),
            onAccentContainer = Color.parseColor("#E9D5FF")
        )
    )

    private val burgundyPalette = AppearancePalette(
        id = AppSettings.ACCENT_BURGUNDY,
        light = PaletteColors(
            surface = Color.parseColor("#F9F4F6"),
            container = Color.parseColor("#FFFFFF"),
            containerLow = Color.parseColor("#F1E8EC"),
            containerHigh = Color.parseColor("#EBDFE5"),
            outlineVariant = Color.parseColor("#DBC9D1"),
            onSurface = Color.parseColor("#211419"),
            onSurfaceVariant = Color.parseColor("#634C56"),
            tileUnticked = Color.parseColor("#ECE1E6"),
            tileUntickedStroke = Color.parseColor("#D8C6CE"),
            tileUntickedText = Color.parseColor("#26181E"),
            accent = Color.parseColor("#881337"),
            accentBright = Color.parseColor("#9F1239"),
            accentRim = Color.parseColor("#FDA4AF"),
            onAccent = Color.parseColor("#FFFFFF"),
            accentContainer = Color.parseColor("#FCE7F3"),
            accentContainerStroke = Color.parseColor("#F9A8D4"),
            onAccentContainer = Color.parseColor("#500724")
        ),
        dark = PaletteColors(
            surface = Color.parseColor("#160F12"),
            container = Color.parseColor("#20161A"),
            containerLow = Color.parseColor("#1B1216"),
            containerHigh = Color.parseColor("#2C1E24"),
            outlineVariant = Color.parseColor("#3F2A33"),
            onSurface = Color.parseColor("#F4EAEE"),
            onSurfaceVariant = Color.parseColor("#B69CA7"),
            tileUnticked = Color.parseColor("#2B1E23"),
            tileUntickedStroke = Color.parseColor("#402C34"),
            tileUntickedText = Color.parseColor("#F0E5E9"),
            accent = Color.parseColor("#FB7185"),
            accentBright = Color.parseColor("#FDA4AF"),
            accentRim = Color.parseColor("#FECDD3"),
            onAccent = Color.parseColor("#4C0519"),
            accentContainer = Color.parseColor("#3B1221"),
            accentContainerStroke = Color.parseColor("#881337"),
            onAccentContainer = Color.parseColor("#FECDD3")
        )
    )

    val allPalettes: List<AppearancePalette> = listOf(
        greenPalette, redPalette, purplePalette, burgundyPalette
    )

    fun paletteFor(id: String?): AppearancePalette = when (id?.lowercase()) {
        AppSettings.ACCENT_RED -> redPalette
        AppSettings.ACCENT_PURPLE -> purplePalette
        AppSettings.ACCENT_BURGUNDY -> burgundyPalette
        else -> greenPalette
    }

    fun isDark(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    fun current(context: Context): PaletteColors {
        val pal = paletteFor(activeAccent)
        return if (isDark(context)) pal.dark else pal.light
    }

    fun colorsFor(context: Context, accentId: String?): PaletteColors {
        val pal = paletteFor(accentId?.takeIf { it.isNotBlank() } ?: activeAccent)
        return if (isDark(context)) pal.dark else pal.light
    }

    fun effectiveAccent(goal: com.kalam100.app.data.GoalBoard, settings: AppSettings): String =
        goal.accentTheme.lowercase().takeIf { it in AppSettings.ALL_ACCENTS } ?: settings.accentTheme

    fun swatchColor(context: Context, accentId: String): Int {
        val pal = paletteFor(accentId)
        return if (isDark(context)) pal.dark.accent else pal.light.accent
    }

    fun swatchContainerColor(context: Context, accentId: String): Int {
        val pal = paletteFor(accentId)
        return if (isDark(context)) pal.dark.accentContainer else pal.light.accentContainer
    }

    fun surface(context: Context): Int = current(context).surface
    fun surfaceContainer(context: Context): Int = current(context).container
    fun surfaceContainerLow(context: Context): Int = current(context).containerLow
    fun surfaceContainerHigh(context: Context): Int = current(context).containerHigh
    fun outlineVariant(context: Context): Int = current(context).outlineVariant
    fun onSurface(context: Context): Int = current(context).onSurface
    fun onSurfaceVariant(context: Context): Int = current(context).onSurfaceVariant

    // Uniform calm neutral unticked box tinted subtly to match the active appearance theme
    fun tileUnticked(context: Context): Int = current(context).tileUnticked
    fun tileUntickedStroke(context: Context): Int = current(context).tileUntickedStroke
    fun tileUntickedText(context: Context): Int = current(context).tileUntickedText

    // Active appearance accent (Green, Red, Purple, or Burgundy) — WCAG AA in both light & dark
    fun positive(context: Context): Int = current(context).accent
    fun positiveBright(context: Context): Int = current(context).accentBright
    fun positiveRim(context: Context): Int = current(context).accentRim
    fun onPositive(context: Context): Int = current(context).onAccent
    fun positiveContainer(context: Context): Int = current(context).accentContainer
    fun positiveContainerStroke(context: Context): Int = current(context).accentContainerStroke
    fun onPositiveContainer(context: Context): Int = current(context).onAccentContainer

    // ALWAYS-GREEN ticked signal across ALL Appearance themes (Light 5.02:1; Dark 8.55:1)
    fun tickFill(context: Context): Int = if (isDark(context)) greenPalette.dark.accent else greenPalette.light.accent
    fun tickBright(context: Context): Int = if (isDark(context)) greenPalette.dark.accentBright else greenPalette.light.accentBright
    fun tickRim(context: Context): Int = if (isDark(context)) greenPalette.dark.accentRim else greenPalette.light.accentRim
    fun onTick(context: Context): Int = if (isDark(context)) greenPalette.dark.onAccent else greenPalette.light.onAccent
    fun tickContainer(context: Context): Int = if (isDark(context)) greenPalette.dark.accentContainer else greenPalette.light.accentContainer
    fun tickContainerStroke(context: Context): Int = if (isDark(context)) greenPalette.dark.accentContainerStroke else greenPalette.light.accentContainerStroke
    fun onTickContainer(context: Context): Int = if (isDark(context)) greenPalette.dark.onAccentContainer else greenPalette.light.onAccentContainer
}
