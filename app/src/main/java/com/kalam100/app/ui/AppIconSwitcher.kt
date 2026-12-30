package com.kalam100.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.kalam100.app.R
import com.kalam100.app.data.AppIconCatalog
import com.kalam100.app.data.AppIconOption

/**
 * Safely switches the active launcher icon using activity-alias enable/disable.
 * Always enables the target alias FIRST, then disables all others with
 * [PackageManager.DONT_KILL_APP], ensuring exactly ONE launcher icon is enabled
 * at any time and `.ui.MainActivity` (used by widgets/notifications) stays intact.
 */
object AppIconSwitcher {

    fun apply(context: Context, iconId: String) {
        val pm = context.packageManager
        val target = AppIconCatalog.find(iconId)
        val pkg = context.packageName

        // 1. Enable the newly chosen alias first so there are never 0 launcher entries
        val targetComponent = ComponentName(pkg, "$pkg${target.aliasRelativeName}")
        pm.setComponentEnabledSetting(
            targetComponent,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )

        // 2. Disable all other aliases
        for (option in AppIconCatalog.all) {
            if (option.id == target.id) continue
            val other = ComponentName(pkg, "$pkg${option.aliasRelativeName}")
            pm.setComponentEnabledSetting(
                other,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }

    fun previewDrawableRes(option: AppIconOption): Int = when (option.number) {
        1 -> R.drawable.icon_preview_1
        2 -> R.drawable.icon_preview_2
        3 -> R.drawable.icon_preview_3
        4 -> R.drawable.icon_preview_4
        5 -> R.drawable.icon_preview_5
        6 -> R.drawable.icon_preview_6
        7 -> R.drawable.icon_preview_7
        8 -> R.drawable.icon_preview_8
        9 -> R.drawable.icon_preview_9
        10 -> R.drawable.icon_preview_10
        11 -> R.drawable.icon_preview_11
        12 -> R.drawable.icon_preview_12
        else -> R.drawable.icon_preview_9
    }
}
