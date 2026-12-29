package com.periodcontrol.app.ui

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.periodcontrol.app.PeriodControlApp
import com.periodcontrol.app.R
import com.periodcontrol.app.data.BackupCodec
import com.periodcontrol.app.data.InvalidBackupException
import com.periodcontrol.app.data.UserData
import com.periodcontrol.app.domain.CycleCalculator
import com.periodcontrol.app.domain.CycleOverview
import com.periodcontrol.app.domain.PeriodRecord
import com.periodcontrol.app.domain.Profile
import com.periodcontrol.app.domain.Symptom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.LocalDate

sealed interface UiState {
    data object Loading : UiState
    data object Onboarding : UiState
    data class Ready(val data: UserData, val overview: CycleOverview) : UiState
}

enum class BackupDestination { SHARE, SAVE }

/** Backup já criptografado, pronto para ir ao destino escolhido. */
data class BackupReady(val file: File, val destination: BackupDestination)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PeriodControlApp
    private val repository = app.repository
    private val today = MutableStateFlow(LocalDate.now())

    val state: StateFlow<UiState> = combine(repository.userData, today) { data, today ->
        if (data == null) UiState.Onboarding
        else UiState.Ready(data, CycleCalculator.overview(data.profile, data.periods, today))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    private val messageChannel = Channel<Int>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    private val backupDir = File(app.cacheDir, "backup")
    private val backupChannel = Channel<BackupReady>(Channel.BUFFERED)
    val backups = backupChannel.receiveAsFlow()

    /** O app pode ficar aberto na virada do dia. */
    fun refreshToday() {
        today.value = LocalDate.now()
    }

    fun register(profile: Profile, lastPeriod: PeriodRecord) = launch {
        repository.replaceAll(UserData(profile, listOf(lastPeriod)))
    }

    fun savePeriod(record: PeriodRecord) = launch {
        // As telas já validam antes; esta checagem cobre mudanças entre abrir e salvar.
        val error = repository.savePeriod(record, LocalDate.now())
        if (error == null) app.reminders.cancelShown() else messageChannel.send(error.message)
    }

    fun deletePeriod(id: String) = launch { repository.deletePeriod(id) }

    fun saveSymptoms(date: LocalDate, symptoms: Set<Symptom>) = launch { repository.saveSymptoms(date, symptoms) }

    fun updateProfile(profile: Profile) = launch { repository.updateProfile(profile) }

    fun deleteEverything() = launch {
        app.reminders.cancelShown()
        repository.deleteEverything()
        withContext(Dispatchers.IO) { backupDir.deleteRecursively() }
    }

    /** Gera o arquivo criptografado e avisa a tela, que abre o compartilhamento ou o seletor. */
    fun createBackup(password: String, destination: BackupDestination) = launch {
        val file = withContext(Dispatchers.IO) {
            try {
                val bytes = BackupCodec.encrypt(checkNotNull(repository.load()), password)
                backupDir.deleteRecursively()
                backupDir.mkdirs()
                File(backupDir, "periodcontrol-${LocalDate.now()}.pcbk").apply { writeBytes(bytes) }
            } catch (_: IOException) {
                null
            }
        }
        if (file == null) notify(R.string.backup_export_failed)
        else backupChannel.send(BackupReady(file, destination))
    }

    fun saveBackupTo(uri: Uri) = launch {
        val saved = withContext(Dispatchers.IO) {
            try {
                val file = backupDir.listFiles()?.singleOrNull() ?: throw IOException()
                // "wt" trunca o arquivo caso a pessoa escolha sobrescrever um backup maior.
                val output = app.contentResolver.openOutputStream(uri, "wt") ?: throw IOException()
                output.use { out -> file.inputStream().use { it.copyTo(out) } }
                true
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }
        notify(if (saved) R.string.backup_exported else R.string.backup_export_failed)
    }

    fun importBackup(uri: Uri, password: String) = launch {
        val data = withContext(Dispatchers.IO) {
            try {
                BackupCodec.decrypt(readLimited(uri), password, LocalDate.now())
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            } catch (_: InvalidBackupException) {
                null
            }
        }
        if (data != null) repository.replaceAll(data)
        notify(if (data != null) R.string.backup_imported else R.string.backup_import_failed)
    }

    private fun readLimited(uri: Uri): ByteArray {
        val input = app.contentResolver.openInputStream(uri) ?: throw IOException()
        return input.use {
            val buffer = ByteArray(BackupCodec.MAX_FILE_BYTES + 1)
            var size = 0
            while (size < buffer.size) {
                val read = it.read(buffer, size, buffer.size - size)
                if (read < 0) break
                size += read
            }
            if (size == buffer.size) throw IOException("Arquivo grande demais")
            buffer.copyOf(size)
        }
    }

    private suspend fun notify(@StringRes message: Int) = messageChannel.send(message)

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
