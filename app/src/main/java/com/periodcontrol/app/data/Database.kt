package com.periodcontrol.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Upsert
import com.periodcontrol.app.domain.FlowIntensity
import com.periodcontrol.app.domain.Symptom
import com.periodcontrol.app.domain.ThemeMode
import java.time.LocalDate

@Entity(tableName = "profile")
data class ProfileEntity(
    /** Só existe um perfil por aparelho. */
    @PrimaryKey val id: Int = 1,
    val name: String,
    val age: Int,
    val ageRecordedOn: LocalDate,
    val usualCycleLength: Int,
    val usualPeriodLength: Int,
    val notificationsEnabled: Boolean,
    val discreetNotifications: Boolean,
    val themeMode: ThemeMode,
)

@Entity(tableName = "period", indices = [Index("startDate", unique = true)])
data class PeriodEntity(
    @PrimaryKey val id: String,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val flow: FlowIntensity?,
)

@Entity(tableName = "symptom", primaryKeys = ["date", "symptom"])
data class SymptomEntity(val date: LocalDate, val symptom: Symptom)

/** Último dia em que um lembrete foi mostrado, para não repetir após reiniciar o aparelho. */
@Entity(tableName = "reminder_log")
data class ReminderLogEntity(@PrimaryKey val id: Int = 1, val lastShownOn: LocalDate)

class Converters {
    @TypeConverter fun toEpochDay(date: LocalDate?): Long? = date?.toEpochDay()
    @TypeConverter fun fromEpochDay(day: Long?): LocalDate? = day?.let(LocalDate::ofEpochDay)
}

@Dao
interface PeriodControlDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun profile(): ProfileEntity?

    @Query("SELECT * FROM period ORDER BY startDate")
    suspend fun periods(): List<PeriodEntity>

    @Query("SELECT * FROM symptom")
    suspend fun symptoms(): List<SymptomEntity>

    @Upsert suspend fun saveProfile(profile: ProfileEntity)
    @Upsert suspend fun savePeriods(periods: List<PeriodEntity>)
    @Upsert suspend fun saveSymptoms(symptoms: List<SymptomEntity>)

    @Query("DELETE FROM period WHERE id = :id")
    suspend fun deletePeriod(id: String)

    @Query("DELETE FROM symptom WHERE date = :date")
    suspend fun deleteSymptoms(date: LocalDate)

    @Query("SELECT lastShownOn FROM reminder_log WHERE id = 1")
    suspend fun lastReminderShownOn(): LocalDate?

    @Upsert suspend fun saveReminderLog(log: ReminderLogEntity)

    @Query("DELETE FROM profile") suspend fun clearProfile()
    @Query("DELETE FROM period") suspend fun clearPeriods()
    @Query("DELETE FROM symptom") suspend fun clearSymptoms()
    @Query("DELETE FROM reminder_log") suspend fun clearReminderLog()
}

@Database(
    entities = [ProfileEntity::class, PeriodEntity::class, SymptomEntity::class, ReminderLogEntity::class],
    version = 1,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): PeriodControlDao
}
