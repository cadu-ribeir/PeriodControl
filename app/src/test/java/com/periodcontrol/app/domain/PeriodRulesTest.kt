package com.periodcontrol.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PeriodRulesTest {
    private val today = LocalDate.of(2026, 3, 31)
    private fun day(ago: Long) = today.minusDays(ago)
    private fun record(id: String, start: Long, end: Long?) = PeriodRecord(id, day(start), end?.let(::day), null)
    private val existing = listOf(record("a", 60, 56), record("b", 30, 26))

    private fun check(record: PeriodRecord, others: List<PeriodRecord> = existing) =
        PeriodRules.validate(record, others, today)

    @Test fun `aceita registro novo, antigo e edicao do proprio`() {
        assertEquals(null, check(record("n", 0, null)))
        assertEquals(null, check(record("n", 90, 85)))
        assertEquals(null, check(record("b", 29, 25)))
        assertEquals(null, check(record("b", 30, null)))
    }

    @Test fun `recusa datas invalidas e conflitos`() {
        assertEquals(PeriodError.IN_FUTURE, check(record("n", -1, null)))
        assertEquals(PeriodError.IN_FUTURE, check(record("n", 2, -1)))
        assertEquals(PeriodError.END_BEFORE_START, check(record("n", 5, 6)))
        assertEquals(PeriodError.OVERLAPS, check(record("n", 28, 27)))
        assertEquals(PeriodError.TOO_CLOSE, check(record("n", 22, 20)))
        assertEquals(PeriodError.ONLY_LATEST_CAN_BE_OPEN, check(record("n", 45, null)))
        assertEquals(PeriodError.PREVIOUS_STILL_OPEN, check(record("n", 0, null), listOf(record("a", 28, null))))
    }
}
