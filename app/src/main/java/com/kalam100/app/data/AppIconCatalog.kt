package com.kalam100.app.data

/**
 * Pure-Kotlin catalog of selectable launcher icons.
 *
 * - `all` keeps all 13 manifest `activity-alias` entries so users upgrading from
 *   v2.5.3 who picked `icon_9` never lose their launcher icon.
 * - `pickerOptions` presents a clean, duplicate-free 12-icon (4x3) grid where
 *   icon #9 is the Default icon (`.MainActivity` alias).
 */
data class AppIconOption(
    val id: String,
    val number: Int, // 0 for Default (icon #9), 1..12 for alternate icons
    val aliasRelativeName: String
)

object AppIconCatalog {
    const val DEFAULT_ID = "default"
    const val DEFAULT_VISUAL_NUMBER = 9
    const val PACKAGE_PREFIX = "com.kalam100.app"

    val all: List<AppIconOption> = buildList {
        add(AppIconOption(DEFAULT_ID, 0, ".MainActivity"))
        for (i in 1..12) {
            add(AppIconOption("icon_$i", i, ".LauncherIcon$i"))
        }
    }

    /** Clean 4x3 grid of 12 unique icons: #1–#8, Default (#9), #10–#12. */
    val pickerOptions: List<AppIconOption> = buildList {
        for (i in 1..8) add(AppIconOption("icon_$i", i, ".LauncherIcon$i"))
        add(AppIconOption(DEFAULT_ID, 0, ".MainActivity"))
        for (i in 10..12) add(AppIconOption("icon_$i", i, ".LauncherIcon$i"))
    }

    val allIds: Set<String> = all.map { it.id }.toSet()

    fun validOrDefault(id: String?): String =
        if (id != null && allIds.contains(id)) id else DEFAULT_ID

    fun isSameAsDefault(id: String?): Boolean {
        val valid = validOrDefault(id)
        return valid == DEFAULT_ID || valid == "icon_$DEFAULT_VISUAL_NUMBER"
    }

    fun find(id: String?): AppIconOption =
        all.firstOrNull { it.id == validOrDefault(id) } ?: all.first()

    fun aliasComponentName(option: AppIconOption): String =
        "$PACKAGE_PREFIX${option.aliasRelativeName}"
}
