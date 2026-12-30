package com.kalam100.app.data

/**
 * Pure-Kotlin catalog of all 13 selectable launcher icons:
 * - "default" -> existing `.MainActivity` alias (enabled by default)
 * - "icon_1" .. "icon_12" -> `.LauncherIcon1` .. `.LauncherIcon12` aliases
 */
data class AppIconOption(
    val id: String,
    val number: Int, // 0 for Default, 1..12 for alternate icons
    val aliasRelativeName: String
)

object AppIconCatalog {
    const val DEFAULT_ID = "default"
    const val PACKAGE_PREFIX = "com.kalam100.app"

    val all: List<AppIconOption> = buildList {
        add(AppIconOption(DEFAULT_ID, 0, ".MainActivity"))
        for (i in 1..12) {
            add(AppIconOption("icon_$i", i, ".LauncherIcon$i"))
        }
    }

    val allIds: Set<String> = all.map { it.id }.toSet()

    fun validOrDefault(id: String?): String =
        if (id != null && allIds.contains(id)) id else DEFAULT_ID

    fun find(id: String?): AppIconOption =
        all.firstOrNull { it.id == validOrDefault(id) } ?: all.first()

    fun aliasComponentName(option: AppIconOption): String =
        "$PACKAGE_PREFIX${option.aliasRelativeName}"
}
