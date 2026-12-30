package com.periodcontrol.app.ui

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.core.content.FileProvider
import com.periodcontrol.app.R
import com.periodcontrol.app.domain.PeriodRecord
import com.periodcontrol.app.notifications.Reminders
import java.io.File
import java.time.LocalDate

private const val BACKUP_MIME = "application/octet-stream"

private enum class Tab(val label: Int, val icon: Int) {
    HOME(R.string.tab_home, R.drawable.ic_drop),
    CALENDAR(R.string.tab_calendar, R.drawable.ic_calendar),
    SETTINGS(R.string.tab_settings, R.drawable.ic_settings),
}

@Composable
fun AppRoot(state: UiState, viewModel: MainViewModel) {
    val context = LocalContext.current
    val resources by rememberUpdatedState(LocalResources.current)
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var canNotify by remember { mutableStateOf(Reminders.canNotify(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshToday()
        canNotify = Reminders.canNotify(context)
    }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbar.showSnackbar(resources.getString(it)) }
    }

    // --- Permissão de notificações: a única que o app pede ---
    var openSettingsIfDenied by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        canNotify = Reminders.canNotify(context)
        if (!granted && openSettingsIfDenied) context.openNotificationSettings()
    }
    fun requestNotifications(fromSettings: Boolean) {
        openSettingsIfDenied = fromSettings
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Reminders.hasPermission(context)) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (fromSettings && !Reminders.canNotify(context)) {
            context.openNotificationSettings()
        }
    }

    // --- Backup: a pessoa escolhe o destino pelo sistema, sem permissão de armazenamento ---
    var creatingBackup by rememberSaveable { mutableStateOf(false) }
    var importFrom by rememberSaveable { mutableStateOf<Uri?>(null) }
    val savePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BACKUP_MIME),
    ) { uri -> uri?.let(viewModel::saveBackupTo) }
    LaunchedEffect(viewModel) {
        viewModel.backups.collect { (file, destination) ->
            when (destination) {
                BackupDestination.SHARE -> context.shareBackup(file)
                BackupDestination.SAVE -> savePicker.launch(file.name)
            }
        }
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { importFrom = it }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (state is UiState.Ready && !creatingBackup && importFrom == null) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.background) {
                    Tab.entries.forEach {
                        NavigationBarItem(
                            selected = tab == it,
                            onClick = { tab = it },
                            icon = { Icon(painterResource(it.icon), null) },
                            label = { Text(stringResource(it.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            val restoring = importFrom
            when {
                creatingBackup -> CreateBackupScreen(
                    onConfirm = { password, destination ->
                        viewModel.createBackup(password, destination)
                        creatingBackup = false
                    },
                    onCancel = { creatingBackup = false },
                )
                restoring != null -> RestoreBackupScreen(
                    replacesData = state is UiState.Ready,
                    onConfirm = {
                        viewModel.importBackup(restoring, it)
                        importFrom = null
                        requestNotifications(fromSettings = false)
                    },
                    onCancel = { importFrom = null },
                )
                state is UiState.Onboarding -> OnboardingScreen(
                    today = LocalDate.now(),
                    onRegister = { profile, period ->
                        tab = Tab.HOME
                        viewModel.register(profile, period)
                        requestNotifications(fromSettings = false)
                    },
                    onRestore = { importPicker.launch(arrayOf("*/*")) },
                )
                state is UiState.Ready -> ReadyContent(
                    state = state,
                    tab = tab,
                    canNotify = canNotify,
                    viewModel = viewModel,
                    onNotificationsChange = { enabled ->
                        viewModel.updateProfile(state.data.profile.copy(notificationsEnabled = enabled))
                        if (enabled) requestNotifications(fromSettings = true)
                    },
                    onExport = { creatingBackup = true },
                    onImport = { importPicker.launch(arrayOf("*/*")) },
                )
            }
        }
    }
}

@Composable
private fun ReadyContent(
    state: UiState.Ready,
    tab: Tab,
    canNotify: Boolean,
    viewModel: MainViewModel,
    onNotificationsChange: (Boolean) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    val overview = state.overview
    var selectedDay by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var editing by remember { mutableStateOf<PeriodRecord?>(null) }

    when (tab) {
        Tab.HOME -> HomeScreen(
            name = state.data.profile.name,
            overview = overview,
            onStarted = { editing = overview.newPeriodDraft(overview.today) },
            // Abre o editor com o fim em hoje, para poder corrigir se acabou antes.
            onMarkEnd = { editing = overview.openPeriod?.copy(endDate = overview.today) },
            onSymptoms = { selectedDay = overview.today },
        )
        Tab.CALENDAR -> CalendarScreen(
            overview = overview,
            daysWithSymptoms = state.data.symptoms.keys,
            onDayClick = { selectedDay = it },
            onPeriodClick = { editing = it },
        )
        Tab.SETTINGS -> SettingsScreen(
            profile = state.data.profile,
            today = overview.today,
            canNotify = canNotify,
            onProfileChange = viewModel::updateProfile,
            onNotificationsChange = onNotificationsChange,
            onExport = onExport,
            onImport = onImport,
            onDeleteAll = viewModel::deleteEverything,
        )
    }

    selectedDay?.let { date ->
        DaySheet(
            date = date,
            overview = overview,
            symptoms = state.data.symptoms[date].orEmpty(),
            onStartHere = { selectedDay = null; editing = overview.newPeriodDraft(date) },
            onEndHere = { selectedDay = null; viewModel.savePeriod(it.copy(endDate = date)) },
            onEdit = { selectedDay = null; editing = it },
            onSymptomsChange = { viewModel.saveSymptoms(date, it) },
            onDismiss = { selectedDay = null },
        )
    }
    editing?.let { record ->
        PeriodEditor(
            initial = record,
            overview = overview,
            onSave = viewModel::savePeriod,
            onDelete = viewModel::deletePeriod,
            onDismiss = { editing = null },
        )
    }
}

private fun Context.openNotificationSettings() = startActivity(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
)

private fun Context.shareBackup(file: File) {
    val uri = FileProvider.getUriForFile(this, "$packageName.backup", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType(BACKUP_MIME)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // O clipData leva a permissão de leitura até o app escolhido.
    send.clipData = ClipData.newRawUri(null, uri)
    startActivity(Intent.createChooser(send, getString(R.string.backup_share)))
}
