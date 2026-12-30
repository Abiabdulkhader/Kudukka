package com.kalam100.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.kalam100.app.data.AppRepository
import com.kalam100.app.data.AppSettings
import com.kalam100.app.reminders.ReminderScheduler

class KalamApp : Application() {

    lateinit var repository: AppRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = AppRepository(this)
        val settings = repository.load().settings
        com.kalam100.app.ui.KalamColors.activeAccent = settings.accentTheme
        applyTheme(settings.themeMode)
        applyLanguage(settings.language)
        if (settings.reminderEnabled) {
            ReminderScheduler.schedule(this, settings.reminderHour, settings.reminderMinute)
        }
    }

    companion object {
        fun applyTheme(mode: String) {
            val target = when (mode) {
                AppSettings.THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                AppSettings.THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
            if (AppCompatDelegate.getDefaultNightMode() != target) {
                AppCompatDelegate.setDefaultNightMode(target)
            }
        }

        fun applyLanguage(lang: String) {
            val desired = when (lang) {
                AppSettings.LANG_EN -> LocaleListCompat.forLanguageTags("en")
                AppSettings.LANG_ML -> LocaleListCompat.forLanguageTags("ml")
                else -> LocaleListCompat.getEmptyLocaleList()
            }
            if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != desired.toLanguageTags()) {
                AppCompatDelegate.setApplicationLocales(desired)
            }
        }
    }
}
