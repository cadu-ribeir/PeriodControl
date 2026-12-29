package com.periodcontrol.app

import android.app.Application
import androidx.room.Room
import com.periodcontrol.app.data.AppDatabase
import com.periodcontrol.app.data.PeriodRepository
import com.periodcontrol.app.notifications.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PeriodControlApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val repository by lazy {
        PeriodRepository(Room.databaseBuilder(this, AppDatabase::class.java, "periodcontrol.db").build())
    }
    val reminders by lazy { Reminders(this) }

    override fun onCreate() {
        super.onCreate()
        // Qualquer mudança nos dados refaz o agendamento.
        scope.launch { repository.userData.collect { reminders.schedule(it) } }
    }
}
