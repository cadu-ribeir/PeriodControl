package com.periodcontrol.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.periodcontrol.app.R
import com.periodcontrol.app.domain.CycleOverview
import com.periodcontrol.app.domain.FlowIntensity
import com.periodcontrol.app.domain.PeriodRecord
import com.periodcontrol.app.domain.PeriodRules
import com.periodcontrol.app.domain.daysBetween
import java.time.LocalDate
import java.util.UUID

/**
 * Rascunho para uma menstruação que começou em [start]. Fica em aberto se for a mais recente
 * e ainda couber na duração prevista; senão, sugere um fim que a pessoa pode ajustar.
 */
fun CycleOverview.newPeriodDraft(start: LocalDate): PeriodRecord {
    val likelyOngoing = start > latest.startDate && daysBetween(start, today) < periodLength
    val end = if (likelyOngoing) null else minOf(start.plusDays(periodLength - 1L), today)
    return PeriodRecord(UUID.randomUUID().toString(), start, end, FlowIntensity.MODERATE)
}

/** Cria ou edita um registro, conforme [initial] já exista ou não em [overview]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeriodEditor(
    initial: PeriodRecord,
    overview: CycleOverview,
    onSave: (PeriodRecord) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val today = overview.today
    val exists = overview.periods.any { it.id == initial.id }
    var start by rememberSaveable { mutableStateOf(initial.startDate) }
    var end by rememberSaveable { mutableStateOf(initial.endDate) }
    var flow by rememberSaveable { mutableStateOf(initial.flow) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val draft = PeriodRecord(initial.id, start, end, flow)
    val error = PeriodRules.validate(draft, overview.periods, today)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (exists) R.string.editor_edit else R.string.editor_new)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                DateField(stringResource(R.string.editor_start), start, today) { start = it }
                SwitchRow(
                    label = stringResource(R.string.editor_open),
                    checked = end == null,
                    onChange = { open ->
                        end = if (open) null else minOf(start.plusDays(overview.periodLength - 1L), today)
                    },
                )
                end?.let { DateField(stringResource(R.string.editor_end), it, today) { picked -> end = picked } }

                Text(stringResource(R.string.editor_flow))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowIntensity.entries.forEach {
                        FilterChip(
                            selected = flow == it,
                            onClick = { flow = it },
                            label = { Text(stringResource(it.label)) },
                        )
                    }
                }
                if (error != null) {
                    Text(stringResource(error.message), color = MaterialTheme.colorScheme.error)
                }
                if (exists) {
                    if (overview.periods.size > 1) {
                        TextButton(onClick = { confirmDelete = true }) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(painterResource(R.drawable.ic_delete), null)
                                Text(stringResource(R.string.action_delete))
                            }
                        }
                    } else {
                        Text(
                            stringResource(R.string.delete_period_last),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = error == null, onClick = { onSave(draft); onDismiss() }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_period_title),
            text = stringResource(R.string.delete_period_text),
            confirm = stringResource(R.string.action_delete),
            onConfirm = { onDelete(initial.id); onDismiss() },
            onDismiss = { confirmDelete = false },
        )
    }
}
