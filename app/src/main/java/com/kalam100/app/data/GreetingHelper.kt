package com.kalam100.app.data

import java.util.Calendar
import java.util.TimeZone

/**
 * Pure Kotlin time-of-day greeting buckets for Home screen personalization.
 */
object GreetingHelper {

    enum class Period { MORNING, AFTERNOON, EVENING, NIGHT }

    fun periodForHour(hourOfDay: Int): Period = when (hourOfDay.coerceIn(0, 23)) {
        in 5..11 -> Period.MORNING
        in 12..16 -> Period.AFTERNOON
        in 17..20 -> Period.EVENING
        else -> Period.NIGHT
    }

    fun currentPeriod(
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Period {
        val hour = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
        return periodForHour(hour)
    }

    fun formatGreeting(greetingPhrase: String, rawName: String): String {
        val name = rawName.trim()
        return if (name.isEmpty()) "$greetingPhrase!" else "$greetingPhrase, $name!"
    }
}
