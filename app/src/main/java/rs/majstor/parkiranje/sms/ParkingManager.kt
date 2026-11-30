package rs.majstor.parkiranje.sms

import android.content.Context
import rs.majstor.parkiranje.data.AppStore
import rs.majstor.parkiranje.data.City
import rs.majstor.parkiranje.data.ParkingSession
import rs.majstor.parkiranje.data.Plate
import rs.majstor.parkiranje.data.SessionStatus
import rs.majstor.parkiranje.data.Zone
import rs.majstor.parkiranje.reminder.Notifications
import rs.majstor.parkiranje.reminder.ReminderScheduler

enum class PayResult { SENDING, OPENED_SMS_APP, NEEDS_PERMISSION, FAILED }

/** Poslovna logika plaćanja i produžavanja parkinga. */
object ParkingManager {

    fun pay(context: Context, plate: Plate, city: City, zone: Zone): PayResult {
        val settings = AppStore.settings.value
        val text = plate.smsText(settings.stripDiacritics)
        val now = System.currentTimeMillis()
        AppStore.rememberZone(city.id, zone.id)

        // Ako za istu tablicu već postoji aktivna karta u istoj zoni, ovo je zapravo produženje.
        AppStore.sessions.value.firstOrNull {
            it.plateText == text && it.zoneId == zone.id && it.cityId == city.id &&
                it.status == SessionStatus.ACTIVE && it.expiresAt > now && !it.dayTicket
        }?.let { return extend(context, it.id, fromUi = true) }

        val session = ParkingSession(
            id = AppStore.newId(),
            plateText = text,
            plateDisplay = plate.display,
            cityId = city.id,
            cityName = city.name,
            zoneId = zone.id,
            zoneName = zone.name,
            sms = zone.sms,
            durationMin = if (zone.isDayTicket) ((zone.expiryFrom(now) - now) / 60_000L).toInt() else zone.durationMin,
            maxStayMin = zone.maxStayMin,
            firstStartedAt = now,
            expiresAt = zone.expiryFrom(now),
            status = SessionStatus.SENDING,
            dayTicket = zone.isDayTicket,
        )

        if (!settings.sendDirect) {
            if (!SmsSender.openSmsApp(context, zone.sms, text)) return PayResult.FAILED
            activate(context, session.copy(status = SessionStatus.ACTIVE))
            return PayResult.OPENED_SMS_APP
        }
        if (!SmsSender.hasPermission(context)) return PayResult.NEEDS_PERMISSION
        AppStore.upsertSession(session)
        if (!SmsSender.sendDirect(context, zone.sms, text, session.id, isExtension = false)) {
            AppStore.removeSession(session.id)
            return PayResult.FAILED
        }
        return PayResult.SENDING
    }

    /**
     * Produžava kartu slanjem novog SMS-a na isti broj.
     * @param fromUi true kada je pozvano iz aktivnosti (može se otvoriti SMS aplikacija).
     */
    fun extend(context: Context, sessionId: String, fromUi: Boolean): PayResult {
        val stored = AppStore.session(sessionId) ?: return PayResult.FAILED
        // Neuspela karta se ponovo plaća kao nova (počinje od sada).
        val session = if (stored.status == SessionStatus.FAILED) stored.copy(expiresAt = System.currentTimeMillis()) else stored
        val settings = AppStore.settings.value
        if (!session.canExtend()) return PayResult.FAILED

        if (!settings.sendDirect) {
            if (!fromUi || !SmsSender.openSmsApp(context, session.sms, session.plateText)) return PayResult.FAILED
            applyExtension(context, session)
            return PayResult.OPENED_SMS_APP
        }
        if (!SmsSender.hasPermission(context)) return PayResult.NEEDS_PERMISSION
        AppStore.upsertSession(session.copy(pendingExtension = true))
        if (!SmsSender.sendDirect(context, session.sms, session.plateText, session.id, isExtension = true)) {
            AppStore.upsertSession(session.copy(pendingExtension = false))
            Notifications.showSmsFailed(context, session)
            return PayResult.FAILED
        }
        return PayResult.SENDING
    }

    fun stop(context: Context, sessionId: String) {
        ReminderScheduler.cancel(context, sessionId)
        Notifications.cancelForSession(context, sessionId)
        AppStore.removeSession(sessionId)
    }

    fun onSmsSent(context: Context, sessionId: String, isExtension: Boolean, ok: Boolean) {
        val session = AppStore.session(sessionId) ?: return
        val now = System.currentTimeMillis()
        if (isExtension) {
            if (ok) {
                applyExtension(context, session)
            } else {
                AppStore.upsertSession(session.copy(pendingExtension = false))
                Notifications.showSmsFailed(context, session)
            }
        } else {
            if (ok) {
                activate(
                    context,
                    session.copy(
                        status = SessionStatus.ACTIVE,
                        firstStartedAt = now,
                        expiresAt = if (session.dayTicket) session.expiresAt else now + session.durationMin * 60_000L,
                    ),
                )
            } else {
                AppStore.upsertSession(session.copy(status = SessionStatus.FAILED))
                Notifications.showSmsFailed(context, session)
            }
        }
    }

    private fun applyExtension(context: Context, session: ParkingSession) {
        val expired = session.expiresAt <= System.currentTimeMillis()
        val updated = session.copy(
            status = SessionStatus.ACTIVE,
            firstStartedAt = if (expired) System.currentTimeMillis() else session.firstStartedAt,
            expiresAt = session.extendedExpiry(),
            extensions = if (expired) 0 else session.extensions + 1,
            pendingExtension = false,
        )
        activate(context, updated)
    }

    private fun activate(context: Context, session: ParkingSession) {
        AppStore.upsertSession(session)
        Notifications.cancelAlert(context, session.id)
        ReminderScheduler.schedule(context, session)
        Notifications.showOngoing(context, session)
    }
}
