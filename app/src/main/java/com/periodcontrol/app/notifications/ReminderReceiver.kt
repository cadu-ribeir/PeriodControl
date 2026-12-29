package com.periodcontrol.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.periodcontrol.app.PeriodControlApp
import kotlinx.coroutines.launch

/** Acionado pelo alarme e quando o aparelho reinicia ou muda de horário. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as PeriodControlApp
        val pending = goAsync()
        app.scope.launch {
            try {
                val data = app.repository.load()
                app.reminders.showDue(app.repository, data)
                app.reminders.schedule(data)
            } finally {
                pending.finish()
            }
        }
    }
}
