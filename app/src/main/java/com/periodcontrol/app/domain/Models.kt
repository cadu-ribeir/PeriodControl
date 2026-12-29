package com.periodcontrol.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class FlowIntensity { LIGHT, MODERATE, HEAVY }

enum class Symptom {
    CRAMPS, HEADACHE, BACK_PAIN, BREAST_TENDERNESS, BLOATING, NAUSEA,
    FATIGUE, ACNE, CRAVINGS, MOOD_SWINGS, IRRITABILITY, ANXIETY,
}

data class Profile(
    val name: String,
    /** Idade informada em [ageRecordedOn]; use [ageOn] para a idade atual. */
    val age: Int,
    val ageRecordedOn: LocalDate,
    val usualCycleLength: Int = DEFAULT_CYCLE_LENGTH,
    val usualPeriodLength: Int = DEFAULT_PERIOD_LENGTH,
    val notificationsEnabled: Boolean = true,
    val discreetNotifications: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
) {
    fun ageOn(date: LocalDate): Int =
        age + ChronoUnit.YEARS.between(ageRecordedOn, date).toInt().coerceAtLeast(0)

    companion object {
        const val DEFAULT_CYCLE_LENGTH = 28
        const val DEFAULT_PERIOD_LENGTH = 5
        const val MAX_NAME_LENGTH = 30
        val AGE_RANGE = 9..60
        val CYCLE_RANGE = 15..60
        val PERIOD_RANGE = 1..12
    }
}

/** Uma menstruação. Sem [endDate], está em aberto e os dias continuam sendo contados. */
data class PeriodRecord(
    val id: String,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val flow: FlowIntensity?,
) {
    val isOpen: Boolean get() = endDate == null

    fun lastDay(today: LocalDate): LocalDate = endDate ?: maxOf(today, startDate)

    fun covers(date: LocalDate, today: LocalDate): Boolean = date in startDate..lastDay(today)

    /** Duração até o fim ou, em aberto, até hoje. O primeiro dia conta como 1. */
    fun days(today: LocalDate): Int = daysBetween(startDate, lastDay(today)) + 1
}

fun daysBetween(from: LocalDate, to: LocalDate): Int = ChronoUnit.DAYS.between(from, to).toInt()
