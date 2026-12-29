package com.periodcontrol.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.periodcontrol.app.R
import com.periodcontrol.app.domain.PeriodRecord
import com.periodcontrol.app.domain.Profile
import com.periodcontrol.app.domain.daysBetween
import java.time.LocalDate
import java.util.UUID

/** Depois disso, não faz sentido perguntar se a menstruação ainda está em andamento. */
private const val MAX_DAYS_TO_ASK_IF_OPEN = 14

@Composable
fun NameField(value: String, onChange: (String) -> Unit) = OutlinedTextField(
    value = value,
    onValueChange = { onChange(it.take(Profile.MAX_NAME_LENGTH)) },
    label = { Text(stringResource(R.string.field_name)) },
    singleLine = true,
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
    modifier = Modifier.fillMaxWidth(),
)

@Composable
fun AgeField(value: String, onChange: (String) -> Unit) {
    val invalid = value.isNotEmpty() && value.toIntOrNull() !in Profile.AGE_RANGE
    OutlinedTextField(
        value = value,
        onValueChange = { text -> onChange(text.filter(Char::isDigit).take(2)) },
        label = { Text(stringResource(R.string.field_age)) },
        singleLine = true,
        isError = invalid,
        supportingText = if (!invalid) null else {
            { Text(stringResource(R.string.field_age_error, Profile.AGE_RANGE.first, Profile.AGE_RANGE.last)) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun OnboardingScreen(
    today: LocalDate,
    onRegister: (Profile, PeriodRecord) -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var ageText by rememberSaveable { mutableStateOf("") }
    var start by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var stillOpen by rememberSaveable { mutableStateOf(false) }
    var cycleLength by rememberSaveable { mutableIntStateOf(Profile.DEFAULT_CYCLE_LENGTH) }
    var periodLength by rememberSaveable { mutableIntStateOf(Profile.DEFAULT_PERIOD_LENGTH) }

    val age = ageText.toIntOrNull()?.takeIf { it in Profile.AGE_RANGE }
    val canAskIfOpen = start?.let { daysBetween(it, today) <= MAX_DAYS_TO_ASK_IF_OPEN } ?: false

    Column(
        modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            stringResource(R.string.onboarding_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(stringResource(R.string.onboarding_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)

        NameField(name) { name = it }
        AgeField(ageText) { ageText = it }
        DateField(stringResource(R.string.field_last_period), start, today) {
            start = it
            stillOpen = daysBetween(it, today) < periodLength
        }
        if (canAskIfOpen) {
            SwitchRow(stringResource(R.string.field_still_open), stillOpen, { stillOpen = it })
        }

        SectionCard {
            Stepper(stringResource(R.string.field_cycle_length), cycleLength, Profile.CYCLE_RANGE) { cycleLength = it }
            Stepper(stringResource(R.string.field_period_length), periodLength, Profile.PERIOD_RANGE) { periodLength = it }
            Text(
                stringResource(R.string.onboarding_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Button(
            enabled = name.isNotBlank() && age != null && start != null,
            onClick = {
                val startDate = start ?: return@Button
                val profile = Profile(
                    name = name.trim(),
                    age = age ?: return@Button,
                    ageRecordedOn = today,
                    usualCycleLength = cycleLength,
                    usualPeriodLength = periodLength,
                )
                // Sem a data exata do fim, vale a duração que a pessoa informou como habitual.
                val end = if (canAskIfOpen && stillOpen) null
                else minOf(startDate.plusDays(periodLength - 1L), today)
                onRegister(profile, PeriodRecord(UUID.randomUUID().toString(), startDate, end, flow = null))
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.onboarding_start)) }
        TextButton(onClick = onRestore, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.onboarding_restore))
        }
        Text(
            stringResource(R.string.disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
