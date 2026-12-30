package com.periodcontrol.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.periodcontrol.app.R
import com.periodcontrol.app.domain.Profile
import com.periodcontrol.app.domain.ThemeMode
import java.time.LocalDate

@Composable
fun SettingsScreen(
    profile: Profile,
    today: LocalDate,
    canNotify: Boolean,
    onProfileChange: (Profile) -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onDeleteAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ProfileSection(profile, today, onProfileChange)

        SectionCard(title = stringResource(R.string.settings_notifications)) {
            val active = profile.notificationsEnabled && canNotify
            SwitchRow(
                label = stringResource(R.string.settings_notifications_on),
                checked = active,
                onChange = onNotificationsChange,
            )
            SwitchRow(
                label = stringResource(R.string.settings_discreet),
                detail = stringResource(R.string.settings_discreet_detail),
                checked = profile.discreetNotifications,
                enabled = active,
                onChange = { onProfileChange(profile.copy(discreetNotifications = it)) },
            )
        }

        SectionCard(title = stringResource(R.string.settings_theme)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM).forEach { mode ->
                    val label = when (mode) {
                        ThemeMode.SYSTEM -> R.string.theme_system
                        ThemeMode.LIGHT -> R.string.theme_light
                        ThemeMode.DARK -> R.string.theme_dark
                    }
                    FilterChip(
                        selected = profile.themeMode == mode,
                        onClick = { onProfileChange(profile.copy(themeMode = mode)) },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
        }

        SectionCard(title = stringResource(R.string.settings_backup)) {
            Text(stringResource(R.string.settings_backup_detail), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onExport, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.backup_export))
                }
                OutlinedButton(onClick = onImport, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.backup_import))
                }
            }
        }

        TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_delete_all), color = MaterialTheme.colorScheme.error)
        }
        Text(
            stringResource(R.string.disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_all_title),
            text = stringResource(R.string.delete_all_text),
            confirm = stringResource(R.string.action_delete),
            onConfirm = onDeleteAll,
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun ProfileSection(profile: Profile, today: LocalDate, onSave: (Profile) -> Unit) =
    SectionCard(title = stringResource(R.string.settings_profile)) {
        val currentAge = profile.ageOn(today)
        var editing by rememberSaveable { mutableStateOf(false) }
        if (!editing) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.settings_profile_summary, profile.name, currentAge),
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(onClick = { editing = true }) {
                    Text(stringResource(R.string.settings_profile_edit))
                }
            }
            return@SectionCard
        }
        var name by rememberSaveable(profile.name) { mutableStateOf(profile.name) }
        var ageText by rememberSaveable(currentAge) { mutableStateOf(currentAge.toString()) }
        var cycle by rememberSaveable(profile.usualCycleLength) { mutableIntStateOf(profile.usualCycleLength) }
        var period by rememberSaveable(profile.usualPeriodLength) { mutableIntStateOf(profile.usualPeriodLength) }

        // A idade atual pode passar do limite do cadastro com os anos; só valida se for alterada.
        val age = ageText.toIntOrNull()?.takeIf { it in Profile.AGE_RANGE || it == currentAge }
        val edited = age?.let {
            val withAge = if (it == currentAge) profile else profile.copy(age = it, ageRecordedOn = today)
            withAge.copy(name = name.trim(), usualCycleLength = cycle, usualPeriodLength = period)
        }

        NameField(name) { name = it }
        AgeField(ageText) { ageText = it }
        Stepper(stringResource(R.string.field_cycle_length), cycle, Profile.CYCLE_RANGE) { cycle = it }
        Stepper(stringResource(R.string.field_period_length), period, Profile.PERIOD_RANGE) { period = it }
        Text(
            stringResource(R.string.onboarding_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            enabled = edited != null && edited != profile && name.isNotBlank(),
            onClick = { edited?.let(onSave); editing = false },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.action_save)) }
    }
