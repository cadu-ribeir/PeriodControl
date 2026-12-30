package com.periodcontrol.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.periodcontrol.app.R
import com.periodcontrol.app.domain.AgeInsight
import com.periodcontrol.app.domain.CycleOverview
import com.periodcontrol.app.domain.CyclePhase
import com.periodcontrol.app.domain.InsightType
import com.periodcontrol.app.domain.daysBetween
import kotlin.math.cos
import kotlin.math.sin

/** Até aqui, o atraso é tratado como variação comum. */
private const val COMMON_DELAY_DAYS = 7

@Composable
fun HomeScreen(
    name: String,
    overview: CycleOverview,
    onStarted: () -> Unit,
    onMarkEnd: () -> Unit,
    onSymptoms: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDetails by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            stringResource(R.string.greeting, name),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth(),
        )
        CycleRing(overview)
        Text(
            statusText(overview),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (overview.openPeriod != null) {
                Button(onClick = onMarkEnd, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.button_mark_end))
                }
            } else {
                Button(onClick = onStarted, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.button_started))
                }
            }
            FilledTonalButton(onClick = onSymptoms, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.button_symptoms))
            }
        }

        if (overview.insight.type.needsAttention) InsightCard(overview.insight)

        val window = overview.upcomingWindow
        SectionCard {
            InfoRow(
                label = stringResource(R.string.card_next_period),
                value = if (overview.daysLate > 0) {
                    stringResource(R.string.card_next_period_late, overview.expectedStart.short())
                } else {
                    stringResource(R.string.date_range, overview.expectedStart.short(), overview.expectedEnd.short())
                },
                dot = MaterialTheme.colorScheme.primary,
            )
            // Durante o atraso não há janela fértil prevista.
            if (window != null) {
                InfoRow(
                    label = stringResource(R.string.card_fertile),
                    value = stringResource(R.string.date_range, window.start.short(), window.end.short()),
                    dot = MaterialTheme.colorScheme.tertiary,
                )
            }
            if (showDetails) {
                if (window != null) {
                    InfoRow(stringResource(R.string.mark_ovulation), window.ovulation.short())
                }
                InfoRow(stringResource(R.string.card_cycle), daysText(overview.cycleLength))
                InfoRow(stringResource(R.string.card_duration), daysText(overview.periodLength))
            }
        }
        if (showDetails && !overview.insight.type.needsAttention) InsightCard(overview.insight)
        TextButton(onClick = { showDetails = !showDetails }) {
            Text(stringResource(if (showDetails) R.string.details_hide else R.string.details_show))
        }
        Text(
            stringResource(R.string.disclaimer_short),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun statusText(overview: CycleOverview): String = stringResource(
    when (overview.phase) {
        CyclePhase.PERIOD ->
            if (overview.openPeriod != null) R.string.status_period_open else R.string.status_period_closed
        CyclePhase.REGULAR -> R.string.status_regular
        CyclePhase.FERTILE -> R.string.status_fertile
        CyclePhase.OVULATION -> R.string.status_ovulation
        CyclePhase.PERIOD_SOON -> R.string.status_soon
        CyclePhase.DUE_TODAY -> R.string.status_due
        CyclePhase.LATE ->
            if (overview.daysLate <= COMMON_DELAY_DAYS) R.string.status_late_ok else R.string.status_late
    },
)

/** O ciclo como um anel: rosa na menstruação, azul no período fértil e um marcador em hoje. */
@Composable
private fun CycleRing(overview: CycleOverview) {
    val colors = MaterialTheme.colorScheme
    val periodDays = overview.latest.days(overview.today)
        .let { if (overview.openPeriod != null) maxOf(it, overview.periodLength) else it }
    val fertileOffset = daysBetween(overview.latest.startDate, overview.currentWindow.start)
    val fertileDays = daysBetween(overview.currentWindow.start, overview.currentWindow.end) + 1

    val (big, small) = when (overview.phase) {
        CyclePhase.PERIOD -> stringResource(R.string.ring_period_day, overview.cycleDay) to
            stringResource(R.string.ring_period_label)
        CyclePhase.DUE_TODAY -> stringResource(R.string.ring_today) to stringResource(R.string.ring_today_label)
        CyclePhase.LATE -> daysText(overview.daysLate) to stringResource(R.string.ring_late_label)
        else -> daysText(overview.daysUntilPeriod) to stringResource(R.string.ring_until_label)
    }

    Box(Modifier.size(232.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(14.dp)) {
            val width = 18.dp.toPx()
            val degreesPerDay = 360f / overview.cycleLength
            val arcSize = Size(size.width - width, size.height - width)
            val topLeft = Offset(width / 2, width / 2)

            // As pontas redondas avançam além do traço; o recuo mantém cada faixa nos seus dias.
            val capDegrees = Math.toDegrees((width / arcSize.width).toDouble()).toFloat()

            fun arc(color: Color, firstDay: Int, days: Int) {
                val sweep = days * degreesPerDay
                val inset = minOf(capDegrees, sweep / 2 - 0.05f)
                drawArc(
                    color = color,
                    startAngle = -90f + firstDay * degreesPerDay + inset,
                    sweepAngle = sweep - 2 * inset,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width, cap = StrokeCap.Round),
                )
            }
            drawCircle(colors.surfaceVariant, arcSize.width / 2, style = Stroke(width))
            arc(colors.tertiary, fertileOffset, fertileDays)
            arc(colors.primary, 0, periodDays.coerceAtMost(overview.cycleLength))

            val day = overview.cycleDay.coerceAtMost(overview.cycleLength) - 0.5f
            val angle = Math.toRadians(-90.0 + day * degreesPerDay)
            val radius = arcSize.width / 2
            val marker = center + Offset((radius * cos(angle)).toFloat(), (radius * sin(angle)).toFloat())
            drawCircle(colors.surface, 15.dp.toPx(), marker)
            drawCircle(colors.onSurface, 9.dp.toPx(), marker)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                big,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = colors.primary,
            )
            Text(small, style = MaterialTheme.typography.titleMedium)
            if (overview.phase != CyclePhase.PERIOD) {
                Text(
                    stringResource(R.string.cycle_day, overview.cycleDay),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, dot: Color = Color.Transparent) = Row(
    Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Box(Modifier.size(10.dp).background(dot, CircleShape))
    Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, fontWeight = FontWeight.Medium, textAlign = TextAlign.End)
}

@Composable
private fun InsightCard(insight: AgeInsight) {
    val colors = MaterialTheme.colorScheme
    val attention = insight.type.needsAttention
    val title = when {
        attention -> stringResource(R.string.insight_title_attention)
        insight.type == InsightType.NORMAL -> stringResource(R.string.insight_title_ok, insight.age)
        else -> stringResource(R.string.insight_title_learning)
    }
    val text = stringResource(
        when (insight.type) {
            InsightType.NOT_ENOUGH_DATA -> R.string.insight_learning
            InsightType.NORMAL -> R.string.insight_normal
            InsightType.SHORT_CYCLE -> R.string.insight_short
            InsightType.LONG_CYCLE -> R.string.insight_long
            InsightType.IRREGULAR -> R.string.insight_irregular
            InsightType.CURRENT_CYCLE_LONG -> R.string.insight_current_long
            InsightType.NO_PERIOD_90_DAYS -> R.string.insight_90_days
            InsightType.OPEN_PERIOD_LONG -> R.string.insight_open_long
            InsightType.LONG_PERIOD -> R.string.insight_long_period
        },
        insight.norm.cycleRange.first,
        insight.norm.cycleRange.last,
        insight.days,
    )
    val ageNote = when {
        insight.age < 18 -> R.string.insight_teen
        insight.age > 45 -> R.string.insight_45
        else -> null
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (attention) colors.primaryContainer else colors.surfaceContainer,
            contentColor = if (attention) colors.onPrimaryContainer else colors.onSurface,
        ),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium)
            if (ageNote != null) Text(stringResource(ageNote), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
