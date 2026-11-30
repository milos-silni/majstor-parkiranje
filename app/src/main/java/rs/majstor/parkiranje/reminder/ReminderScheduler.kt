package rs.majstor.parkiranje.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import rs.majstor.parkiranje.data.AppStore
import rs.majstor.parkiranje.data.ParkingSession
import rs.majstor.parkiranje.data.SessionStatus

object ReminderScheduler {
    const val TYPE_WARN = "warn"
    const val TYPE_EXPIRED = "expired"
    const val EXTRA_SESSION = "session"
    const val EXTRA_TYPE = "type"
    const val EXTRA_EXPIRES = "expires"

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService(AlarmManager::class.java)
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
    }

    fun schedule(context: Context, session: ParkingSession) {
        cancel(context, session.id)
        val now = System.currentTimeMillis()
        // Kod kratkih karata podsetnik stiže najkasnije na polovini trajanja.
        val lead = minOf(AppStore.settings.value.reminderLeadMin * 60_000L, session.durationMin * 30_000L)
        val warnAt = session.expiresAt - lead
        if (warnAt > now) set(context, warnAt, pending(context, session, TYPE_WARN))
        if (session.expiresAt > now) set(context, session.expiresAt, pending(context, session, TYPE_EXPIRED))
    }

    fun cancel(context: Context, sessionId: String) {
        val am = context.getSystemService(AlarmManager::class.java)
        for (type in listOf(TYPE_WARN, TYPE_EXPIRED)) {
            val pi = PendingIntent.getBroadcast(
                context, requestCode(sessionId, type), Intent(context, ReminderReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }
    }

    fun rescheduleAll(context: Context) {
        AppStore.sessions.value.filter { it.status == SessionStatus.ACTIVE }.forEach {
            schedule(context, it)
            Notifications.showOngoing(context, it)
        }
    }

    private fun set(context: Context, at: Long, pi: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        if (canScheduleExact(context)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            // Bez dozvole za tačne alarme sistem može malo da zakasni.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun pending(context: Context, session: ParkingSession, type: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra(EXTRA_SESSION, session.id)
            .putExtra(EXTRA_TYPE, type)
            .putExtra(EXTRA_EXPIRES, session.expiresAt)
        return PendingIntent.getBroadcast(
            context, requestCode(session.id, type), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun requestCode(sessionId: String, type: String) = (sessionId + type).hashCode()
}
