package com.periodcontrol.app.domain

/**
 * Faixas de referência por idade.
 *
 * - Adultos: ciclos de 24 a 38 dias e variação máxima de 7 a 9 dias conforme a idade
 *   (FIGO, 2018).
 * - Adolescentes: ciclos de 21 a 45 dias; variações são comuns nos primeiros anos (ACOG, 651).
 * - Após os 45: a variação aumenta com a proximidade da menopausa, sem limite definido aqui.
 *
 * Em qualquer idade, merecem avaliação menstruações de mais de 8 dias e intervalos de mais de 90.
 */
data class AgeNorm(val cycleRange: IntRange, val maxVariation: Int?)

enum class InsightType {
    NOT_ENOUGH_DATA, NORMAL, SHORT_CYCLE, LONG_CYCLE, IRREGULAR,
    CURRENT_CYCLE_LONG, NO_PERIOD_90_DAYS, OPEN_PERIOD_LONG, LONG_PERIOD;

    val needsAttention: Boolean get() = this != NOT_ENOUGH_DATA && this != NORMAL
}

data class AgeInsight(
    val type: InsightType,
    val age: Int,
    val norm: AgeNorm,
    /** Dias a que [type] se refere: do ciclo, da menstruação ou da variação. */
    val days: Int,
)

object AgeAnalysis {
    const val MAX_PERIOD_DAYS = 8
    private const val MIN_CYCLES_FOR_VARIATION = 3
    private const val MAX_DAYS_WITHOUT_PERIOD = 90

    fun normFor(age: Int): AgeNorm = when {
        age < 18 -> AgeNorm(21..45, null)
        age <= 25 -> AgeNorm(24..38, 9)
        age <= 41 -> AgeNorm(24..38, 7)
        age <= 45 -> AgeNorm(24..38, 9)
        else -> AgeNorm(24..38, null)
    }

    /** [cycles] são as durações observadas, da mais antiga para a mais recente. */
    fun analyze(
        age: Int,
        cycles: List<Int>,
        typicalLength: Int,
        cycleDay: Int,
        latestPeriodDays: Int,
        periodIsOpen: Boolean,
    ): AgeInsight {
        val norm = normFor(age)
        fun insight(type: InsightType, days: Int) = AgeInsight(type, age, norm, days)

        val daysSinceLastStart = cycleDay - 1
        val latest = cycles.lastOrNull() ?: typicalLength
        val variation = if (cycles.size >= MIN_CYCLES_FOR_VARIATION) cycles.max() - cycles.min() else 0

        return when {
            // Antes dos demais: se o fim foi esquecido, corrigi-lo muda toda a análise.
            periodIsOpen && latestPeriodDays > MAX_PERIOD_DAYS ->
                insight(InsightType.OPEN_PERIOD_LONG, latestPeriodDays)
            daysSinceLastStart > MAX_DAYS_WITHOUT_PERIOD ->
                insight(InsightType.NO_PERIOD_90_DAYS, daysSinceLastStart)
            daysSinceLastStart > norm.cycleRange.last ->
                insight(InsightType.CURRENT_CYCLE_LONG, daysSinceLastStart)
            latestPeriodDays > MAX_PERIOD_DAYS -> insight(InsightType.LONG_PERIOD, latestPeriodDays)
            latest < norm.cycleRange.first -> insight(InsightType.SHORT_CYCLE, latest)
            latest > norm.cycleRange.last -> insight(InsightType.LONG_CYCLE, latest)
            norm.maxVariation != null && variation > norm.maxVariation ->
                insight(InsightType.IRREGULAR, variation)
            cycles.isEmpty() -> insight(InsightType.NOT_ENOUGH_DATA, latest)
            else -> insight(InsightType.NORMAL, latest)
        }
    }
}
