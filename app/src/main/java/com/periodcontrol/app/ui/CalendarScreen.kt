package com.periodcontrol.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.periodcontrol.app.R
import com.periodcontrol.app.domain.CycleOverview
import com.periodcontrol.app.domain.DayMark
import com.periodcontrol.app.domain.PeriodRecord
import com.periodcontrol.app.domain.daysBetween
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

private const val MONTHS_AHEAD = 12L
private const val RECENT_RECORDS = 3
private val MonthTitle = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", AppLocale)

@Composable
fun CalendarScreen(
    overview: CycleOverview,
    daysWithSymptoms: Set<LocalDate>,
    onDayClick: (LocalDate) -> Unit,
    onPeriodClick: (PeriodRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentMonth = YearMonth.from(overview.today)
    var month by rememberSaveable { mutableStateOf(currentMonth) }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { month = month.minusMonths(1) }) {
                    Icon(painterResource(R.drawable.ic_left), stringResource(R.string.previous_month))
                }
                Text(
                    month.format(MonthTitle).replaceFirstChar { it.titlecase(AppLocale) },
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                IconButton(
                    onClick = { month = month.plusMonths(1) },
                    enabled = month < currentMonth.plusMonths(MONTHS_AHEAD),
                ) {
                    Icon(painterResource(R.drawable.ic_right), stringResource(R.string.next_month))
                }
            }
            MonthGrid(month, overview, daysWithSymptoms, onDayClick)
            Legend()
        }
        History(overview, onPeriodClick)
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    overview: CycleOverview,
    daysWithSymptoms: Set<LocalDate>,
    onDayClick: (LocalDate) -> Unit,
) {
    // Semana começando no domingo, como nos calendários brasileiros.
    val blanks = month.atDay(1).dayOfWeek.value % 7
    val marks = remember(month, overview) {
        (1..month.lengthOfMonth()).map { month.atDay(it) to overview.markFor(month.atDay(it)) }
    }
    val cells: List<Pair<LocalDate, DayMark>?> = List(blanks) { null } + marks

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.clearAndSetSemantics {}) {
            repeat(7) {
                Text(
                    DayOfWeek.SUNDAY.plus(it.toLong()).getDisplayName(TextStyle.NARROW, AppLocale).uppercase(),
                    Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row {
                repeat(7) { column ->
                    val cell = week.getOrNull(column)
                    Box(Modifier.weight(1f).aspectRatio(1f)) {
                        if (cell != null) {
                            DayCell(
                                date = cell.first,
                                mark = cell.second,
                                isToday = cell.first == overview.today,
                                hasSymptoms = cell.first in daysWithSymptoms,
                                onClick = { onDayClick(cell.first) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, mark: DayMark, isToday: Boolean, hasSymptoms: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (fill, content) = markColors(mark)
    val description = listOfNotNull(
        date.long(),
        if (isToday) stringResource(R.string.mark_today) else null,
        mark.label?.let { stringResource(it) },
        if (hasSymptoms) stringResource(R.string.mark_symptoms) else null,
    ).joinToString()

    Box(
        Modifier
            .fillMaxSize()
            .padding(2.dp)
            .clip(CircleShape)
            .background(fill)
            .then(if (isToday) Modifier.border(2.dp, colors.onSurface, CircleShape) else Modifier)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick { onClick(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            date.dayOfMonth.toString(),
            color = content,
            fontWeight = if (isToday) FontWeight.Bold else null,
        )
        if (hasSymptoms) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp)
                    .size(5.dp)
                    .background(content, CircleShape),
            )
        }
    }
}

private val DayMark.label: Int?
    get() = when (this) {
        DayMark.NONE -> null
        DayMark.PERIOD -> R.string.mark_period
        DayMark.PREDICTED_PERIOD -> R.string.mark_predicted
        DayMark.FERTILE -> R.string.mark_fertile
        DayMark.OVULATION -> R.string.mark_ovulation
    }

/** Fundo e texto. Tons fortes são registros e a ovulação; tons claros, intervalos previstos. */
@Composable
private fun markColors(mark: DayMark): Pair<Color, Color> = with(MaterialTheme.colorScheme) {
    when (mark) {
        DayMark.NONE -> Color.Transparent to onSurface
        DayMark.PERIOD -> primary to onPrimary
        DayMark.PREDICTED_PERIOD -> primaryContainer to onPrimaryContainer
        DayMark.FERTILE -> tertiaryContainer to onTertiaryContainer
        DayMark.OVULATION -> tertiary to onTertiary
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    DayMark.entries.forEach { mark ->
        val label = mark.label ?: return@forEach
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(markColors(mark).first, CircleShape))
            Text(stringResource(label), Modifier.padding(start = 5.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun History(overview: CycleOverview, onPeriodClick: (PeriodRecord) -> Unit) =
    SectionCard(title = stringResource(R.string.history_title)) {
        var showAll by rememberSaveable { mutableStateOf(false) }
        val indices = overview.periods.indices.reversed()
        (if (showAll) indices else indices.take(RECENT_RECORDS)).forEach { index ->
            val period = overview.periods[index]
            val end = period.endDate
            val days = daysText(period.days(overview.today))
            val next = overview.periods.getOrNull(index + 1)
            val details = listOfNotNull(
                if (end == null) stringResource(R.string.history_open_days, days) else days,
                next?.let {
                    stringResource(R.string.history_cycle, daysText(daysBetween(period.startDate, it.startDate)))
                },
            ).joinToString(" · ")

            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button) { onPeriodClick(period) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(painterResource(R.drawable.ic_drop), null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text(
                        if (end == null) stringResource(R.string.history_open, period.startDate.long())
                        else stringResource(R.string.date_range, period.startDate.short(), if (end.year == overview.today.year) end.short() else end.long()),
                    )
                    Text(
                        details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(painterResource(R.drawable.ic_right), stringResource(R.string.action_edit))
            }
        }
        if (indices.count() > RECENT_RECORDS) {
            TextButton(onClick = { showAll = !showAll }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (showAll) R.string.history_less else R.string.history_all))
            }
        }
    }
