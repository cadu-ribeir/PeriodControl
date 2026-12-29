package com.periodcontrol.app.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.periodcontrol.app.MainActivity
import com.periodcontrol.app.R
import com.periodcontrol.app.data.PeriodRepository
import com.periodcontrol.app.data.UserData
import com.periodcontrol.app.domain.CycleCalculator
import com.periodcontrol.app.domain.Profile
import com.periodcontrol.app.domain.Reminder
import com.periodcontrol.app.domain.ReminderPlanner
import com.periodcontrol.app.domain.ReminderType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Mantém um único alarme, apontando para o próximo lembrete. O alarme é inexato, o que
 * dispensa a permissão de alarmes exatos: a notificação chega por volta das 9h.
 */
class Reminders(private val context: Context) {

    fun schedule(data: UserData?, now: LocalDateTime = LocalDateTime.now()) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val next = plan(data, now.toLocalDate())?.let { ReminderPlanner.next(it, now) }
        if (next == null) {
            alarms.cancel(alarmIntent())
            return
        }
        val at = next.date.atTime(ReminderPlanner.REMINDER_TIME)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent())
    }

    /** Mostra o lembrete de hoje, no máximo uma vez por dia. */
    suspend fun showDue(repository: PeriodRepository, data: UserData?, now: LocalDateTime = LocalDateTime.now()) {
        val today = now.toLocalDate()
        val due = plan(data, today)?.let { ReminderPlanner.dueNow(it, now) } ?: return
        if (data == null || !canNotify(context) || repository.lastReminderShownOn() == today) return
        show(data.profile, due)
        repository.markReminderShown(today)
    }

    fun cancelShown() = NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)

    private fun plan(data: UserData?, today: LocalDate): List<Reminder>? = data
        ?.takeIf { it.profile.notificationsEnabled }
        ?.let { CycleCalculator.overview(it.profile, it.periods, today) }
        ?.let(ReminderPlanner::plan)

    private fun show(profile: Profile, reminder: Reminder) {
        if (!canNotify(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )

        val discreetText = context.getString(R.string.notification_discreet)
        val text = if (profile.discreetNotifications) discreetText else textFor(reminder)
        val title = context.getString(R.string.notification_title, profile.name)

        fun builder(body: String) = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(if (profile.discreetNotifications) R.drawable.ic_calendar else R.drawable.ic_drop)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)

        // Com o conteúdo oculto na tela de bloqueio, aparece só a versão discreta.
        val notification = builder(text)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(builder(discreetText).build())
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun textFor(reminder: Reminder): String = when (reminder.type) {
        ReminderType.MARK_END -> context.getString(R.string.notification_mark_end)
        ReminderType.FERTILE_START -> context.getString(R.string.notification_fertile)
        ReminderType.PERIOD_SOON ->
            context.getString(R.string.notification_period_soon, ReminderPlanner.PERIOD_SOON_DAYS)
        ReminderType.PERIOD_TODAY -> context.getString(R.string.notification_period_today)
        ReminderType.LATE -> context.getString(R.string.notification_late, reminder.daysLate)
    }

    private fun alarmIntent() = PendingIntent.getBroadcast(
        context, 0, Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun openAppIntent() = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val CHANNEL_ID = "reminders"
        const val NOTIFICATION_ID = 1

        fun hasPermission(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED

        fun canNotify(context: Context): Boolean =
            hasPermission(context) && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}
