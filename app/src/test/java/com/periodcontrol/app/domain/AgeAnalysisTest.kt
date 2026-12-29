package com.periodcontrol.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AgeAnalysisTest {
    private fun type(age: Int, vararg cycles: Int, day: Int = 10, periodDays: Int = 5, open: Boolean = false) =
        AgeAnalysis.analyze(age, cycles.toList(), 28, day, periodDays, open).type

    @Test fun `mesmo ciclo pode ser comum na adolescencia e longo na vida adulta`() {
        assertEquals(InsightType.NORMAL, type(15, 43))
        assertEquals(InsightType.LONG_CYCLE, type(30, 43))
        assertEquals(InsightType.NORMAL, type(15, 22))
        assertEquals(InsightType.SHORT_CYCLE, type(30, 22))
    }

    @Test fun `variacao aceita depende da idade`() {
        assertEquals(InsightType.NORMAL, type(22, 26, 30, 35))
        assertEquals(InsightType.IRREGULAR, type(30, 26, 30, 35))
        assertEquals(InsightType.NORMAL, type(43, 26, 30, 35))
        assertEquals(InsightType.NORMAL, type(16, 22, 30, 44))
    }

    @Test fun `alerta sobre ciclo atual longo e ausencia prolongada`() {
        assertEquals(InsightType.NORMAL, type(30, 28, day = 39))
        assertEquals(InsightType.CURRENT_CYCLE_LONG, type(30, 28, day = 40))
        assertEquals(InsightType.NORMAL, type(15, 28, day = 40))
        assertEquals(InsightType.NO_PERIOD_90_DAYS, type(15, 28, day = 92))
    }

    @Test fun `alerta sobre menstruacao longa`() {
        assertEquals(InsightType.NORMAL, type(30, 28, periodDays = 8, open = true))
        assertEquals(InsightType.OPEN_PERIOD_LONG, type(30, 28, periodDays = 9, open = true))
        assertEquals(InsightType.LONG_PERIOD, type(30, 28, periodDays = 9))
    }

    @Test fun `sem ciclos completos ainda nao conclui`() =
        assertEquals(InsightType.NOT_ENOUGH_DATA, type(30))
}
