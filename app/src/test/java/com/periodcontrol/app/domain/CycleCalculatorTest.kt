package com.periodcontrol.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CycleCalculatorTest {
    private val start = LocalDate.of(2026, 1, 1)
    private val profile = Profile("Ana", 30, start)

    private fun period(from: LocalDate, days: Int? = 5) =
        PeriodRecord("$from", from, days?.let { from.plusDays(it - 1L) }, FlowIntensity.MODERATE)

    private fun at(day: Long, vararg periods: PeriodRecord = arrayOf(period(start))) =
        CycleCalculator.overview(profile, periods.toList(), start.plusDays(day))

    @Test fun `preve a proxima menstruacao e a janela fertil num ciclo de 28 dias`() {
        val o = at(8)
        assertEquals(LocalDate.of(2026, 1, 29), o.expectedStart)
        assertEquals(LocalDate.of(2026, 2, 2), o.expectedEnd)
        assertEquals(20, o.daysUntilPeriod)
        assertEquals(LocalDate.of(2026, 1, 15), o.currentWindow.ovulation)
        assertEquals(LocalDate.of(2026, 1, 10), o.currentWindow.start)
        assertEquals(LocalDate.of(2026, 1, 16), o.currentWindow.end)
    }

    @Test fun `percorre as fases do ciclo`() {
        assertEquals(CyclePhase.PERIOD, at(4).phase)
        assertEquals(CyclePhase.REGULAR, at(5).phase)
        assertEquals(CyclePhase.FERTILE, at(9).phase)
        assertEquals(CyclePhase.OVULATION, at(14).phase)
        assertEquals(CyclePhase.REGULAR, at(16).phase)
        assertEquals(CyclePhase.PERIOD_SOON, at(25).phase)
        assertEquals(CyclePhase.DUE_TODAY, at(28).phase)
        assertEquals(CyclePhase.LATE, at(29).phase)
        assertEquals(1, at(29).daysLate)
        assertNull(at(29).upcomingWindow)
    }

    @Test fun `menstruacao em aberto conta os dias ate ser encerrada`() {
        val open = period(start, days = null)
        assertEquals(7, at(6, open).latest.days(start.plusDays(6)))
        assertEquals(CyclePhase.PERIOD, at(6, open).phase)
        assertEquals(DayMark.PERIOD, at(6, open).markFor(start.plusDays(6)))
        // Os dias restantes da duração prevista aparecem como previsão.
        assertEquals(DayMark.PREDICTED_PERIOD, at(1, open).markFor(start.plusDays(4)))
        assertEquals(DayMark.NONE, at(1, open).markFor(start.plusDays(5)))
    }

    @Test fun `aprende o intervalo e a duracao com os registros`() {
        val b = start.plusDays(30); val c = b.plusDays(32); val d = c.plusDays(31)
        val o = CycleCalculator.overview(
            profile, listOf(period(start, 4), period(b, 7), period(c, 7), period(d, null)), d,
        )
        assertEquals(31, o.cycleLength)
        assertEquals(7, o.periodLength)
        assertEquals(d.plusDays(31), o.expectedStart)
    }

    @Test fun `mistura o valor do cadastro enquanto ha poucos ciclos`() {
        // Observado 32 e informado 28.
        assertEquals(30, at(32, period(start), period(start.plusDays(32))).cycleLength)
    }

    @Test fun `ignora intervalo com registro esquecido`() {
        assertEquals(28, at(200, period(start), period(start.plusDays(200))).cycleLength)
    }

    @Test fun `calendario marca registros, previsao, janela fertil e meses seguintes`() {
        val o = at(5)
        assertEquals(DayMark.PERIOD, o.markFor(start))
        assertEquals(DayMark.NONE, o.markFor(start.minusDays(14)))
        assertEquals(DayMark.FERTILE, o.markFor(start.plusDays(9)))
        assertEquals(DayMark.OVULATION, o.markFor(start.plusDays(14)))
        assertEquals(DayMark.PREDICTED_PERIOD, o.markFor(start.plusDays(28)))
        assertEquals(DayMark.PREDICTED_PERIOD, o.markFor(start.plusDays(56)))
        assertEquals(DayMark.OVULATION, o.markFor(start.plusDays(42)))
    }

    @Test fun `em atraso nao preve menstruacao no passado`() {
        val o = at(33)
        assertEquals(DayMark.NONE, o.markFor(start.plusDays(30)))
        assertEquals(DayMark.PREDICTED_PERIOD, o.markFor(start.plusDays(33)))
    }

    @Test fun `idade avanca com o tempo`() {
        assertEquals(30, profile.ageOn(start.plusDays(364)))
        assertEquals(31, profile.ageOn(start.plusYears(1)))
    }
}
