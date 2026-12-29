package com.periodcontrol.app.domain

import java.time.LocalDate
import kotlin.math.roundToInt

enum class CyclePhase { PERIOD, REGULAR, FERTILE, OVULATION, PERIOD_SOON, DUE_TODAY, LATE }

enum class DayMark { NONE, PERIOD, PREDICTED_PERIOD, FERTILE, OVULATION }

data class FertileWindow(val start: LocalDate, val ovulation: LocalDate, val end: LocalDate) {
    operator fun contains(date: LocalDate) = date in start..end
}

data class CycleOverview(
    val today: LocalDate,
    /** Em ordem de data; nunca vazia. */
    val periods: List<PeriodRecord>,
    val phase: CyclePhase,
    /** Dia do ciclo atual, começando em 1. */
    val cycleDay: Int,
    /** Intervalo previsto entre menstruações. */
    val cycleLength: Int,
    /** Duração prevista da menstruação. */
    val periodLength: Int,
    val expectedStart: LocalDate,
    /** Negativo enquanto a data prevista não chegou. */
    val daysLate: Int,
    /** Janela do ciclo atual, mesmo que já tenha passado. */
    val currentWindow: FertileWindow,
    /** Janela em andamento ou a próxima; nula em atraso, quando não há como estimar. */
    val upcomingWindow: FertileWindow?,
    val insight: AgeInsight,
) {
    val latest: PeriodRecord get() = periods.last()
    val openPeriod: PeriodRecord? get() = latest.takeIf { it.isOpen }
    val daysUntilPeriod: Int get() = -daysLate
    val expectedEnd: LocalDate get() = expectedStart.plusDays(periodLength - 1L)

    fun periodOn(date: LocalDate): PeriodRecord? = periods.firstOrNull { it.covers(date, today) }

    /** Classifica um dia para o calendário, com cerca de um ano de previsões. */
    fun markFor(date: LocalDate): DayMark {
        if (periodOn(date) != null) return DayMark.PERIOD
        if (date < periods.first().startDate) return DayMark.NONE

        // Em atraso, a menstruação ainda pode descer a partir de hoje.
        val anchor = maxOf(expectedStart, today)
        val projected = (0L..12L).map { anchor.plusDays(it * cycleLength) }
        fun predicted(start: LocalDate) = date in start..start.plusDays(periodLength - 1L)
        val restOfOpenPeriod = openPeriod?.let { predicted(it.startDate) } ?: false
        if (restOfOpenPeriod || (date >= today && projected.any(::predicted))) return DayMark.PREDICTED_PERIOD

        val windows = periods.drop(1).map { CycleCalculator.windowBefore(it.startDate) } +
            currentWindow + projected.drop(1).map(CycleCalculator::windowBefore)
        return when {
            windows.any { it.ovulation == date } -> DayMark.OVULATION
            windows.any { date in it } -> DayMark.FERTILE
            else -> DayMark.NONE
        }
    }
}

object CycleCalculator {
    /** A ovulação ocorre cerca de 14 dias antes da menstruação seguinte, seja qual for o ciclo. */
    private const val LUTEAL_DAYS = 14L
    private const val FERTILE_DAYS_BEFORE_OVULATION = 5L
    private const val FERTILE_DAYS_AFTER_OVULATION = 1L

    private const val RECENT_RECORDS = 6
    private const val PERIOD_SOON_DAYS = 3

    /** Fora destas faixas, o mais provável é haver um registro errado ou esquecido. */
    private val USABLE_CYCLES = 15..90
    private val USABLE_PERIODS = 1..15

    fun cycleLengths(sorted: List<PeriodRecord>): List<Int> =
        sorted.zipWithNext { a, b -> daysBetween(a.startDate, b.startDate) }

    fun typicalCycleLength(sorted: List<PeriodRecord>, usual: Int): Int =
        typical(cycleLengths(sorted).filter { it in USABLE_CYCLES }, usual)

    /** Só menstruações encerradas contam; a que está em aberto ainda não tem duração. */
    fun typicalPeriodLength(sorted: List<PeriodRecord>, usual: Int): Int = typical(
        sorted.mapNotNull { p -> p.endDate?.let { daysBetween(p.startDate, it) + 1 } }.filter { it in USABLE_PERIODS },
        usual,
    )

    /**
     * Mediana dos registros recentes, que resiste a um mês fora do comum. Enquanto houver
     * menos de três, o valor informado no cadastro entra como mais uma amostra.
     */
    private fun typical(observed: List<Int>, usual: Int): Int {
        val recent = observed.takeLast(RECENT_RECORDS)
        val samples = (if (recent.size < 3) recent + usual else recent).sorted()
        val middle = samples.size / 2
        return if (samples.size % 2 == 1) samples[middle]
        else ((samples[middle - 1] + samples[middle]) / 2.0).roundToInt()
    }

    fun windowBefore(nextPeriod: LocalDate): FertileWindow {
        val ovulation = nextPeriod.minusDays(LUTEAL_DAYS)
        return FertileWindow(
            start = ovulation.minusDays(FERTILE_DAYS_BEFORE_OVULATION),
            ovulation = ovulation,
            end = ovulation.plusDays(FERTILE_DAYS_AFTER_OVULATION),
        )
    }

    fun overview(profile: Profile, periods: List<PeriodRecord>, today: LocalDate): CycleOverview {
        require(periods.isNotEmpty()) { "É preciso ao menos um registro" }
        val sorted = periods.sortedBy { it.startDate }
        val latest = sorted.last()
        val length = typicalCycleLength(sorted, profile.usualCycleLength)
        val expected = latest.startDate.plusDays(length.toLong())
        val daysLate = daysBetween(expected, today)
        val cycleDay = (daysBetween(latest.startDate, today) + 1).coerceAtLeast(1)
        val window = windowBefore(expected)

        val phase = when {
            latest.covers(today, today) -> CyclePhase.PERIOD
            daysLate > 0 -> CyclePhase.LATE
            daysLate == 0 -> CyclePhase.DUE_TODAY
            today == window.ovulation -> CyclePhase.OVULATION
            today in window -> CyclePhase.FERTILE
            -daysLate <= PERIOD_SOON_DAYS -> CyclePhase.PERIOD_SOON
            else -> CyclePhase.REGULAR
        }

        return CycleOverview(
            today = today,
            periods = sorted,
            phase = phase,
            cycleDay = cycleDay,
            cycleLength = length,
            periodLength = typicalPeriodLength(sorted, profile.usualPeriodLength),
            expectedStart = expected,
            daysLate = daysLate,
            currentWindow = window,
            upcomingWindow = when {
                daysLate > 0 -> null
                today <= window.end -> window
                else -> windowBefore(expected.plusDays(length.toLong()))
            },
            insight = AgeAnalysis.analyze(
                age = profile.ageOn(today),
                cycles = cycleLengths(sorted).takeLast(RECENT_RECORDS),
                typicalLength = length,
                cycleDay = cycleDay,
                latestPeriodDays = latest.days(today),
                periodIsOpen = latest.isOpen,
            ),
        )
    }
}
