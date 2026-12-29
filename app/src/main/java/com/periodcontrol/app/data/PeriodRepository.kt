package com.periodcontrol.app.data

import androidx.room.withTransaction
import com.periodcontrol.app.domain.PeriodError
import com.periodcontrol.app.domain.PeriodRecord
import com.periodcontrol.app.domain.PeriodRules
import com.periodcontrol.app.domain.Profile
import com.periodcontrol.app.domain.Symptom
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.LocalDate

data class UserData(
    val profile: Profile,
    val periods: List<PeriodRecord>,
    val symptoms: Map<LocalDate, Set<Symptom>> = emptyMap(),
)

/** Único ponto de acesso aos dados; o resto do app não conhece o Room. */
class PeriodRepository(private val database: AppDatabase) {
    private val dao = database.dao()

    /** Nulo enquanto o cadastro inicial não foi feito. */
    val userData: Flow<UserData?> =
        // Lê as tabelas juntas para nunca emitir um perfil sem os registros dele.
        database.invalidationTracker.createFlow("profile", "period", "symptom")
            .map { load() }
            .distinctUntilChanged()

    suspend fun load(): UserData? = database.withTransaction {
        val profile = dao.profile()?.toDomain()
        val periods = dao.periods().map { it.toDomain() }
        val symptoms = dao.symptoms().groupBy({ it.date }, { it.symptom }).mapValues { it.value.toSet() }
        if (profile == null || periods.isEmpty()) null else UserData(profile, periods, symptoms)
    }

    suspend fun updateProfile(profile: Profile) = dao.saveProfile(profile.toEntity())

    /** Cria ou atualiza um registro. Retorna o motivo da recusa, ou nulo se foi salvo. */
    suspend fun savePeriod(record: PeriodRecord, today: LocalDate): PeriodError? = database.withTransaction {
        val existing = dao.periods().map { it.toDomain() }
        PeriodRules.validate(record, existing, today).also { error ->
            if (error == null) dao.savePeriods(listOf(record.toEntity()))
        }
    }

    /** O último registro restante não pode ser apagado: sem ele não há o que calcular. */
    suspend fun deletePeriod(id: String) = database.withTransaction {
        if (dao.periods().size > 1) dao.deletePeriod(id)
    }

    suspend fun saveSymptoms(date: LocalDate, symptoms: Set<Symptom>) = database.withTransaction {
        dao.deleteSymptoms(date)
        dao.saveSymptoms(symptoms.map { SymptomEntity(date, it) })
    }

    suspend fun replaceAll(data: UserData) = database.withTransaction {
        deleteEverything()
        dao.saveProfile(data.profile.toEntity())
        dao.savePeriods(data.periods.map { it.toEntity() })
        dao.saveSymptoms(data.symptoms.flatMap { (date, set) -> set.map { SymptomEntity(date, it) } })
    }

    suspend fun deleteEverything() = database.withTransaction {
        dao.clearProfile()
        dao.clearPeriods()
        dao.clearSymptoms()
        dao.clearReminderLog()
    }

    suspend fun lastReminderShownOn(): LocalDate? = dao.lastReminderShownOn()

    suspend fun markReminderShown(date: LocalDate) = dao.saveReminderLog(ReminderLogEntity(lastShownOn = date))
}

private fun PeriodEntity.toDomain() = PeriodRecord(id, startDate, endDate, flow)

private fun PeriodRecord.toEntity() = PeriodEntity(id, startDate, endDate, flow)

private fun ProfileEntity.toDomain() = Profile(
    name, age, ageRecordedOn, usualCycleLength, usualPeriodLength,
    notificationsEnabled, discreetNotifications, themeMode,
)

private fun Profile.toEntity() = ProfileEntity(
    name = name, age = age, ageRecordedOn = ageRecordedOn,
    usualCycleLength = usualCycleLength, usualPeriodLength = usualPeriodLength,
    notificationsEnabled = notificationsEnabled,
    discreetNotifications = discreetNotifications, themeMode = themeMode,
)
