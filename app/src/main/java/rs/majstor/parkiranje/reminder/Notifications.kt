package rs.majstor.parkiranje.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import rs.majstor.parkiranje.MainActivity
import rs.majstor.parkiranje.R
import rs.majstor.parkiranje.data.AppStore
import rs.majstor.parkiranje.data.ParkingSession
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Notifications {
    private const val CH_ALERT = "expiry"
    private const val CH_STATUS = "status"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERT, "Istek parkinga", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Podsetnik pre isteka parking karte i ponuda za produženje"
                enableVibration(true)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_STATUS, "Aktivan parking", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Odbrojavanje preostalog vremena"
                setShowBadge(false)
            },
        )
    }

    private fun alertId(sessionId: String) = sessionId.hashCode()
    private fun statusId(sessionId: String) = sessionId.hashCode() + 1

    private fun canNotify(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED ||
            android.os.Build.VERSION.SDK_INT < 33

    private fun time(ms: Long) = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

    private fun openAppIntent(context: Context, sessionId: String? = null, extend: Boolean = false): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (extend && sessionId != null) {
            intent.action = MainActivity.ACTION_EXTEND
            intent.putExtra(MainActivity.EXTRA_SESSION, sessionId)
        }
        return PendingIntent.getActivity(
            context, (sessionId + extend).hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Akcija "Produži": direktno slanje SMS-a u pozadini, ili otvaranje aplikacije ako se SMS šalje preko SMS aplikacije. */
    private fun extendAction(context: Context, session: ParkingSession): PendingIntent =
        if (AppStore.settings.value.sendDirect) {
            PendingIntent.getBroadcast(
                context, (session.id + "ext").hashCode(),
                Intent(context, ExtendReceiver::class.java)
                    .setAction(ExtendReceiver.ACTION_EXTEND)
                    .putExtra(ExtendReceiver.EXTRA_SESSION, session.id),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        } else {
            openAppIntent(context, session.id, extend = true)
        }

    private fun dismissAction(context: Context, session: ParkingSession): PendingIntent =
        PendingIntent.getBroadcast(
            context, (session.id + "dis").hashCode(),
            Intent(context, ExtendReceiver::class.java)
                .setAction(ExtendReceiver.ACTION_DISMISS)
                .putExtra(ExtendReceiver.EXTRA_SESSION, session.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun showExpiring(context: Context, session: ParkingSession) {
        if (!canNotify(context)) return
        val minutesLeft = ((session.expiresAt - System.currentTimeMillis() + 59_999) / 60_000).coerceAtLeast(0)
        val canExtend = session.canExtend()
        val text = if (session.dayTicket) {
            "${session.plateDisplay} · ${session.cityName}, ${session.zoneName}. Dnevna karta uskoro ističe."
        } else if (canExtend) {
            "${session.plateDisplay} · ${session.cityName}, ${session.zoneName}. Da li želite da produžite parking za ${session.durationMin} min?"
        } else {
            "${session.plateDisplay} · ${session.zoneName}: dostignuto je maksimalno vreme zadržavanja u zoni — karta se ne može produžiti, pomerite vozilo."
        }
        val b = NotificationCompat.Builder(context, CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_parking)
            .setContentTitle("Parking ističe za $minutesLeft min (u ${time(session.expiresAt)})")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openAppIntent(context, session.id))
            .setAutoCancel(true)
        if (canExtend) {
            b.addAction(0, "Produži +${session.durationMin} min", extendAction(context, session))
            b.addAction(0, "Ne", dismissAction(context, session))
        }
        NotificationManagerCompat.from(context).notify(alertId(session.id), b.build())
    }

    fun showExpired(context: Context, session: ParkingSession) {
        if (!canNotify(context)) return
        val offerPay = !session.reachedMaxStay()
        val text = if (offerPay) {
            "${session.plateDisplay} · ${session.cityName}, ${session.zoneName}. Da li želite da platite novu kartu?"
        } else {
            "${session.plateDisplay} · ${session.cityName}, ${session.zoneName}. Iskorišćeno je maksimalno vreme u zoni — pomerite vozilo."
        }
        val b = NotificationCompat.Builder(context, CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_parking)
            .setContentTitle("Parking je istekao")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openAppIntent(context, session.id))
            .setAutoCancel(true)
        if (offerPay) {
            b.addAction(0, "Plati ponovo (${session.durationMin} min)", extendAction(context, session))
            b.addAction(0, "Ne", dismissAction(context, session))
        }
        NotificationManagerCompat.from(context).notify(alertId(session.id), b.build())
    }

    fun showOngoing(context: Context, session: ParkingSession) {
        if (!canNotify(context)) return
        val n = NotificationCompat.Builder(context, CH_STATUS)
            .setSmallIcon(R.drawable.ic_stat_parking)
            .setContentTitle("${session.plateDisplay} · ${session.zoneName}")
            .setContentText("${session.cityName} · važi do ${time(session.expiresAt)}")
            .setWhen(session.expiresAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent(context, session.id))
            .build()
        NotificationManagerCompat.from(context).notify(statusId(session.id), n)
    }

    fun showSmsFailed(context: Context, session: ParkingSession) {
        if (!canNotify(context)) return
        val n = NotificationCompat.Builder(context, CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_parking)
            .setContentTitle("SMS nije poslat")
            .setContentText("Plaćanje za ${session.plateDisplay} (${session.zoneName}, ${session.sms}) nije uspelo. Otvorite aplikaciju i pokušajte ponovo.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppIntent(context, session.id))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(alertId(session.id), n)
    }

    fun cancelAlert(context: Context, sessionId: String) =
        NotificationManagerCompat.from(context).cancel(alertId(sessionId))

    fun cancelOngoing(context: Context, sessionId: String) =
        NotificationManagerCompat.from(context).cancel(statusId(sessionId))

    fun cancelForSession(context: Context, sessionId: String) {
        cancelAlert(context, sessionId)
        cancelOngoing(context, sessionId)
    }
}
