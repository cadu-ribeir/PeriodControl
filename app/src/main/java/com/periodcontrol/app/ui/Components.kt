package com.periodcontrol.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.periodcontrol.app.R
import com.periodcontrol.app.domain.FlowIntensity
import com.periodcontrol.app.domain.PeriodError
import com.periodcontrol.app.domain.Symptom
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

val AppLocale: Locale = Locale.forLanguageTag("pt-BR")
private val ShortDate = DateTimeFormatter.ofPattern("d 'de' MMM", AppLocale)
private val LongDate = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", AppLocale)

fun LocalDate.short(): String = format(ShortDate).removeSuffix(".")
fun LocalDate.long(): String = format(LongDate)

@Composable
fun daysText(days: Int): String = pluralStringResource(R.plurals.days, days, days)

@get:StringRes
val FlowIntensity.label: Int
    get() = when (this) {
        FlowIntensity.LIGHT -> R.string.flow_light
        FlowIntensity.MODERATE -> R.string.flow_moderate
        FlowIntensity.HEAVY -> R.string.flow_heavy
    }

@get:StringRes
val PeriodError.message: Int
    get() = when (this) {
        PeriodError.IN_FUTURE -> R.string.error_future
        PeriodError.END_BEFORE_START -> R.string.error_end_before_start
        PeriodError.OVERLAPS -> R.string.error_overlaps
        PeriodError.TOO_CLOSE -> R.string.error_too_close
        PeriodError.PREVIOUS_STILL_OPEN -> R.string.error_previous_open
        PeriodError.ONLY_LATEST_CAN_BE_OPEN -> R.string.error_only_latest_open
    }

@get:StringRes
val Symptom.label: Int
    get() = when (this) {
        Symptom.CRAMPS -> R.string.symptom_cramps
        Symptom.HEADACHE -> R.string.symptom_headache
        Symptom.BACK_PAIN -> R.string.symptom_back_pain
        Symptom.BREAST_TENDERNESS -> R.string.symptom_breast_tenderness
        Symptom.BLOATING -> R.string.symptom_bloating
        Symptom.NAUSEA -> R.string.symptom_nausea
        Symptom.FATIGUE -> R.string.symptom_fatigue
        Symptom.ACNE -> R.string.symptom_acne
        Symptom.CRAVINGS -> R.string.symptom_cravings
        Symptom.MOOD_SWINGS -> R.string.symptom_mood_swings
        Symptom.IRRITABILITY -> R.string.symptom_irritability
        Symptom.ANXIETY -> R.string.symptom_anxiety
    }

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
fun Stepper(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    val less = stringResource(R.string.decrease, label)
    val more = stringResource(R.string.increase, label)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        FilledTonalIconButton(
            onClick = { onChange(value - 1) },
            enabled = value > range.first,
            modifier = Modifier.semantics { contentDescription = less },
        ) { Text("−", style = MaterialTheme.typography.titleLarge) }
        Text(daysText(value), Modifier.widthIn(min = 72.dp), textAlign = TextAlign.Center)
        FilledTonalIconButton(
            onClick = { onChange(value + 1) },
            enabled = value < range.last,
            modifier = Modifier.semantics { contentDescription = more },
        ) { Text("+", style = MaterialTheme.typography.titleLarge) }
    }
}

@Composable
fun SwitchRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    detail: String? = null,
    enabled: Boolean = true,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label)
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** Mostra a data escolhida e abre o seletor, que não aceita datas futuras. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, date: LocalDate?, today: LocalDate, onPick: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label)
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(date?.long() ?: stringResource(R.string.field_pick_date))
        }
    }
    if (open) {
        // O seletor trabalha com meia-noite em UTC.
        val limit = today.toUtcMillis()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date?.toUtcMillis(),
            initialDisplayedMonthMillis = (date ?: today).toUtcMillis(),
            yearRange = (today.year - 5)..today.year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= limit
            },
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(
                    enabled = state.selectedDateMillis != null,
                    onClick = {
                        state.selectedDateMillis?.let {
                            onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        open = false
                    },
                ) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) { DatePicker(state) }
    }
}

private fun LocalDate.toUtcMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) {
                Text(confirm, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
