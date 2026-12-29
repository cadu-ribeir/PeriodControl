package com.periodcontrol.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ReminderPlannerTest {
    private val start = LocalDate.of(2026, 1, 1)

    private fun plan(end: LocalDate?) = ReminderPlanner.plan(
        CycleCalculator.overview(Profile("Ana", 30, start), listOf(PeriodRecord("a", start, end, null)), start),
    )

    @Test fun `planeja os avisos do ciclo`() = assertEquals(
        listOf(
            Reminder(LocalDate.of(2026, 1, 10), ReminderType.FERTILE_START),
            Reminder(LocalDate.of(2026, 1, 27), ReminderType.PERIOD_SOON),
            Reminder(LocalDate.of(2026, 1, 29), ReminderType.PERIOD_TODAY),
            Reminder(LocalDate.of(2026, 2, 1), ReminderType.LATE, 3),
            Reminder(LocalDate.of(2026, 2, 6), ReminderType.LATE, 8),
        ),
        plan(start.plusDays(4)),
    )

    @Test fun `em aberto lembra de marcar o fim e nao fala em atraso`() {
        val types = plan(null).map { it.type }
        assertEquals(ReminderType.MARK_END, types.first())
        assertEquals(false, ReminderType.LATE in types)
    }

    @Test fun `escolhe o proximo e o de hoje pelo horario`() {
        val plan = plan(start.plusDays(4))
        val day = LocalDate.of(2026, 1, 27)
        assertEquals(ReminderType.PERIOD_SOON, ReminderPlanner.next(plan, day.atTime(8, 59))?.type)
        assertNull(ReminderPlanner.dueNow(plan, day.atTime(8, 59)))
        assertEquals(ReminderType.PERIOD_TODAY, ReminderPlanner.next(plan, day.atTime(9, 0))?.type)
        assertEquals(ReminderType.PERIOD_SOON, ReminderPlanner.dueNow(plan, day.atTime(9, 0))?.type)
        assertNull(ReminderPlanner.next(plan, LocalDate.of(2026, 3, 1).atTime(9, 0)))
    }
}
