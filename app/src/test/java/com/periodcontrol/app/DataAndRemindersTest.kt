package com.periodcontrol.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import androidx.room.Room
import com.periodcontrol.app.data.AppDatabase
import com.periodcontrol.app.data.BackupCodec
import com.periodcontrol.app.data.InvalidBackupException
import com.periodcontrol.app.data.PeriodRepository
import com.periodcontrol.app.data.UserData
import com.periodcontrol.app.domain.FlowIntensity
import com.periodcontrol.app.domain.PeriodError
import com.periodcontrol.app.domain.PeriodRecord
import com.periodcontrol.app.domain.Profile
import com.periodcontrol.app.domain.Symptom
import com.periodcontrol.app.notifications.Reminders
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** Usa um Application vazio para que o agendamento automático do app não interfira. */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class DataAndRemindersTest {
    private val context = RuntimeEnvironment.getApplication()
    private val start = LocalDate.of(2026, 1, 1)
    private val open = PeriodRecord(UUID.randomUUID().toString(), start, null, FlowIntensity.HEAVY)
    private val closed = open.copy(endDate = start.plusDays(4))
    private val data = UserData(
        Profile("Zoé 🌸", 30, start), listOf(closed), mapOf(start to setOf(Symptom.CRAMPS, Symptom.FATIGUE)),
    )
    private lateinit var database: AppDatabase
    private lateinit var repository: PeriodRepository

    @Before fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = PeriodRepository(database)
    }

    @After fun tearDown() = database.close()

    @Test fun `abre, encerra e protege o ultimo registro`() = runBlocking {
        repository.replaceAll(data.copy(periods = listOf(open)))
        assertEquals(null, repository.load()?.periods?.single()?.endDate)
        assertEquals(null, repository.savePeriod(closed, start.plusDays(6)))
        assertEquals(closed, repository.load()?.periods?.single())
        assertEquals(
            PeriodError.TOO_CLOSE,
            repository.savePeriod(PeriodRecord("x", start.plusDays(6), null, null), start.plusDays(6)),
        )
        repository.deletePeriod(closed.id)
        assertEquals(1, repository.load()?.periods?.size)
    }

    @Test fun `sintomas sao gravados por dia e apagar tudo limpa o banco`() = runBlocking {
        repository.replaceAll(data)
        repository.saveSymptoms(start, setOf(Symptom.ACNE))
        assertEquals(mapOf(start to setOf(Symptom.ACNE)), repository.load()?.symptoms)
        repository.deleteEverything()
        assertNull(repository.load())
    }

    @Test fun `backup restaura tudo e nao expoe o conteudo`() {
        val file = BackupCodec.encrypt(data, "senha-forte")
        assertEquals(data, BackupCodec.decrypt(file, "senha-forte", start.plusDays(9)))
        assertFalse(String(file, Charsets.ISO_8859_1).contains("2026"))
    }

    @Test fun `backup recusa senha errada e arquivo adulterado`() {
        val file = BackupCodec.encrypt(data, "senha-forte")
        assertThrows(InvalidBackupException::class.java) { BackupCodec.decrypt(file, "outra", start.plusDays(9)) }
        file[file.size - 1] = (file.last() + 1).toByte()
        assertThrows(InvalidBackupException::class.java) { BackupCodec.decrypt(file, "senha-forte", start.plusDays(9)) }
        assertThrows(InvalidBackupException::class.java) { BackupCodec.decrypt(ByteArray(3), "x", start) }
    }

    @Test fun `agenda um alarme para o proximo aviso e cancela quando desligado`() {
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
        val reminders = Reminders(context)
        reminders.schedule(data, start.atTime(12, 0))
        val expected = LocalDate.of(2026, 1, 10).atTime(9, 0).atZone(ZoneId.systemDefault())
        assertEquals(expected.toInstant().toEpochMilli(), alarms.scheduledAlarms.single().triggerAtMs)

        reminders.schedule(data.copy(profile = data.profile.copy(notificationsEnabled = false)), start.atTime(12, 0))
        assertEquals(0, alarms.scheduledAlarms.size)
    }

    @Test fun `notifica uma vez por dia e so com permissao`() = runBlocking {
        val shown = shadowOf(context.getSystemService(NotificationManager::class.java))
        val reminders = Reminders(context)
        val now = LocalDate.of(2026, 1, 27).atTime(9, 5)

        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        reminders.showDue(repository, data, now)
        assertEquals(0, shown.size())

        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        reminders.showDue(repository, data, now)
        assertEquals("Sua menstruação deve descer em 2 dias.", text(shown.allNotifications.single()))
        assertEquals("Você tem um lembrete no app.", text(shown.allNotifications.single().publicVersion))

        reminders.cancelShown()
        reminders.showDue(repository, data, now.plusHours(3))
        assertEquals(0, shown.size())
    }

    @Test fun `modo discreto nao menciona o ciclo`() = runBlocking {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val discreet = data.copy(profile = data.profile.copy(discreetNotifications = true))
        Reminders(context).showDue(repository, discreet, LocalDate.of(2026, 1, 27).atTime(9, 5))
        val shown = shadowOf(context.getSystemService(NotificationManager::class.java))
        assertEquals("Você tem um lembrete no app.", text(shown.allNotifications.single()))
    }

    private fun text(notification: android.app.Notification) =
        notification.extras.getCharSequence(android.app.Notification.EXTRA_TEXT).toString()
}
