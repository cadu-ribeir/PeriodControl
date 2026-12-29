package com.periodcontrol.app.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class ReminderType { MARK_END, FERTILE_START, PERIOD_SOON, PERIOD_TODAY, LATE }

data class Reminder(val date: LocalDate, val type: ReminderType, val daysLate: Int = 0)

object ReminderPlanner {
    val REMINDER_TIME: LocalTime = LocalTime.of(9, 0)
    const val PERIOD_SOON_DAYS = 2
    private val LATE_REMINDER_DAYS = listOf(3, 8)

    /** Lembretes do ciclo atual, em ordem de data. Qualquer mudança nos registros refaz o plano. */
    fun plan(overview: CycleOverview): List<Reminder> {
        val expected = overview.expectedStart
        val latest = overview.latest
        val endReminder = latest.startDate.plusDays(overview.periodLength.toLong())
        return buildList {
            // Em ciclos muito curtos a janela pode começar junto com a menstruação.
            if (overview.currentWindow.start > latest.startDate) {
                add(Reminder(overview.currentWindow.start, ReminderType.FERTILE_START))
            }
            add(Reminder(expected.minusDays(PERIOD_SOON_DAYS.toLong()), ReminderType.PERIOD_SOON))
            add(Reminder(expected, ReminderType.PERIOD_TODAY))
            if (latest.isOpen) {
                // Por último, para ter prioridade quando cair no mesmo dia de outro.
                add(Reminder(endReminder, ReminderType.MARK_END))
            } else {
                LATE_REMINDER_DAYS.forEach {
                    add(Reminder(expected.plusDays(it.toLong()), ReminderType.LATE, it))
                }
            }
        }.sortedBy { it.date }
    }

    fun next(reminders: List<Reminder>, now: LocalDateTime): Reminder? =
        reminders.firstOrNull { it.date.atTime(REMINDER_TIME) > now }

    fun dueNow(reminders: List<Reminder>, now: LocalDateTime): Reminder? =
        reminders.lastOrNull { it.date == now.toLocalDate() }
            .takeIf { now.toLocalTime() >= REMINDER_TIME }
}
