package com.periodcontrol.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.periodcontrol.app.R
import com.periodcontrol.app.domain.CycleOverview
import com.periodcontrol.app.domain.DayMark
import com.periodcontrol.app.domain.PeriodRecord
import com.periodcontrol.app.domain.Symptom
import com.periodcontrol.app.domain.daysBetween
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaySheet(
    date: LocalDate,
    overview: CycleOverview,
    symptoms: Set<Symptom>,
    onStartHere: () -> Unit,
    onEndHere: (PeriodRecord) -> Unit,
    onEdit: (PeriodRecord) -> Unit,
    onSymptomsChange: (Set<Symptom>) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        DayDetails(date, overview, symptoms, onStartHere, onEndHere, onEdit, onSymptomsChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayDetails(
    date: LocalDate,
    overview: CycleOverview,
    symptoms: Set<Symptom>,
    onStartHere: () -> Unit,
    onEndHere: (PeriodRecord) -> Unit,
    onEdit: (PeriodRecord) -> Unit,
    onSymptomsChange: (Set<Symptom>) -> Unit,
) {
    val period = overview.periodOn(date)
    val description = when (overview.markFor(date)) {
        DayMark.PERIOD -> stringResource(
            R.string.day_period,
            daysBetween(checkNotNull(period).startDate, date) + 1,
        )
        DayMark.PREDICTED_PERIOD -> stringResource(R.string.day_predicted)
        DayMark.FERTILE -> stringResource(R.string.day_fertile)
        DayMark.OVULATION -> stringResource(R.string.day_ovulation)
        DayMark.NONE -> stringResource(R.string.day_none)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(date.long(), style = MaterialTheme.typography.titleLarge)
        Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (date > overview.today) {
            Text(stringResource(R.string.day_future), style = MaterialTheme.typography.bodyMedium)
            return@Column
        }

        if (period == null) {
            Button(onClick = onStartHere, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.day_start_here))
            }
        } else {
            if (period.endDate != date) {
                Button(onClick = { onEndHere(period) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.day_end_here))
                }
            }
            OutlinedButton(onClick = { onEdit(period) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_edit))
            }
        }

        Text(stringResource(R.string.day_symptoms), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Symptom.entries.forEach { symptom ->
                val selected = symptom in symptoms
                FilterChip(
                    selected = selected,
                    onClick = { onSymptomsChange(if (selected) symptoms - symptom else symptoms + symptom) },
                    label = { Text(stringResource(symptom.label)) },
                )
            }
        }
    }
}
