package rs.majstor.parkiranje.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import rs.majstor.parkiranje.data.AppStore
import rs.majstor.parkiranje.data.SessionStatus
import rs.majstor.parkiranje.sms.ParkingManager
import rs.majstor.parkiranje.sms.PayResult

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AppStore.init(context)
        val id = intent.getStringExtra(ReminderScheduler.EXTRA_SESSION) ?: return
        val type = intent.getStringExtra(ReminderScheduler.EXTRA_TYPE) ?: return
        val expires = intent.getLongExtra(ReminderScheduler.EXTRA_EXPIRES, 0)
        val session = AppStore.session(id) ?: return
        // Zastareo alarm (karta je u međuvremenu produžena ili prekinuta).
        if (session.status != SessionStatus.ACTIVE || session.expiresAt != expires) return
        when (type) {
            ReminderScheduler.TYPE_WARN -> Notifications.showExpiring(context, session)
            ReminderScheduler.TYPE_EXPIRED -> {
                Notifications.cancelOngoing(context, id)
                Notifications.showExpired(context, session)
            }
        }
    }
}

class ExtendReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_EXTEND = "rs.majstor.parkiranje.EXTEND"
        const val ACTION_DISMISS = "rs.majstor.parkiranje.DISMISS"
        const val EXTRA_SESSION = "session"
    }

    override fun onReceive(context: Context, intent: Intent) {
        AppStore.init(context)
        val id = intent.getStringExtra(EXTRA_SESSION) ?: return
        Notifications.cancelAlert(context, id)
        when (intent.action) {
            ACTION_EXTEND -> {
                val result = ParkingManager.extend(context, id, fromUi = false)
                if (result == PayResult.NEEDS_PERMISSION || result == PayResult.FAILED) {
                    AppStore.session(id)?.let { Notifications.showSmsFailed(context, it) }
                }
            }
            ACTION_DISMISS -> {
                val session = AppStore.session(id) ?: return
                if (session.expiresAt <= System.currentTimeMillis()) ParkingManager.stop(context, id)
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AppStore.init(context)
        AppStore.pruneSessions()
        ReminderScheduler.rescheduleAll(context)
    }
}
