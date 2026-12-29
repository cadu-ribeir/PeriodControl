package com.periodcontrol.app.domain

import java.time.LocalDate
import kotlin.math.abs

enum class PeriodError { IN_FUTURE, END_BEFORE_START, OVERLAPS, TOO_CLOSE, PREVIOUS_STILL_OPEN, ONLY_LATEST_CAN_BE_OPEN }

object PeriodRules {
    /** Inícios mais próximos do que isto são tratados como a mesma menstruação. */
    const val MIN_DAYS_BETWEEN_STARTS = 10

    /** Retorna o motivo pelo qual [candidate] não pode ser salvo, ou nulo se for válido. */
    fun validate(candidate: PeriodRecord, existing: List<PeriodRecord>, today: LocalDate): PeriodError? {
        val others = existing.filter { it.id != candidate.id }
        val start = candidate.startDate
        val end = candidate.endDate
        return when {
            start > today || (end != null && end > today) -> PeriodError.IN_FUTURE
            end != null && end < start -> PeriodError.END_BEFORE_START
            others.any { it.isOpen && it.startDate < start } -> PeriodError.PREVIOUS_STILL_OPEN
            end == null && others.any { it.startDate > start } -> PeriodError.ONLY_LATEST_CAN_BE_OPEN
            others.any { start <= it.lastDay(today) && candidate.lastDay(today) >= it.startDate } ->
                PeriodError.OVERLAPS
            others.any { abs(daysBetween(it.startDate, start)) < MIN_DAYS_BETWEEN_STARTS } ->
                PeriodError.TOO_CLOSE
            else -> null
        }
    }
}
