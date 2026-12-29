package com.periodcontrol.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.periodcontrol.app.R
import com.periodcontrol.app.data.BackupCodec

/** Pede a senha duas vezes, já que não há como recuperá-la, e o destino do arquivo. */
@Composable
fun CreateBackupScreen(onConfirm: (String, BackupDestination) -> Unit, onCancel: () -> Unit) {
    // Sem rememberSaveable: a senha não deve ir para o estado salvo pelo sistema.
    var password by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    val valid = password.length >= BackupCodec.MIN_PASSWORD_LENGTH && password == repeated

    BackupForm(stringResource(R.string.backup_export), onCancel) {
        Text(stringResource(R.string.backup_password_hint, BackupCodec.MIN_PASSWORD_LENGTH))
        PasswordField(stringResource(R.string.backup_password), password) { password = it }
        PasswordField(stringResource(R.string.backup_password_repeat), repeated) { repeated = it }
        Button(
            enabled = valid,
            onClick = { onConfirm(password, BackupDestination.SHARE) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.backup_share)) }
        Text(
            stringResource(R.string.backup_share_detail),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            enabled = valid,
            onClick = { onConfirm(password, BackupDestination.SAVE) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.backup_save)) }
    }
}

@Composable
fun RestoreBackupScreen(replacesData: Boolean, onConfirm: (String) -> Unit, onCancel: () -> Unit) {
    var password by remember { mutableStateOf("") }
    BackupForm(stringResource(R.string.backup_restore_title), onCancel) {
        if (replacesData) Text(stringResource(R.string.backup_replace_warning))
        PasswordField(stringResource(R.string.backup_password), password) { password = it }
        Button(
            enabled = password.isNotEmpty(),
            onClick = { onConfirm(password) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.backup_import)) }
    }
}

@Composable
private fun BackupForm(title: String, onCancel: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = onCancel)
    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        content()
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.action_cancel))
        }
    }
}

@Composable
private fun PasswordField(label: String, value: String, onChange: (String) -> Unit) = OutlinedTextField(
    value = value,
    onValueChange = onChange,
    label = { Text(label) },
    singleLine = true,
    modifier = Modifier.fillMaxWidth(),
    visualTransformation = PasswordVisualTransformation(),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
)
