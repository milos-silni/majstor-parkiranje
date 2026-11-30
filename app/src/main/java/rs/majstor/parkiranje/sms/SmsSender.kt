package rs.majstor.parkiranje.sms

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import rs.majstor.parkiranje.data.AppStore

object SmsSender {
    const val EXTRA_SESSION = "session"
    const val EXTRA_EXTENSION = "extension"

    fun hasPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED

    /** Šalje SMS direktno; rezultat stiže u [SmsSentReceiver]. Vraća false ako slanje nije ni pokrenuto. */
    fun sendDirect(context: Context, number: String, text: String, sessionId: String, isExtension: Boolean): Boolean {
        if (!hasPermission(context)) return false
        return try {
            val sm: SmsManager = if (Build.VERSION.SDK_INT >= 31) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION") SmsManager.getDefault()
            }
            val intent = Intent(context, SmsSentReceiver::class.java)
                .putExtra(EXTRA_SESSION, sessionId)
                .putExtra(EXTRA_EXTENSION, isExtension)
            val pi = PendingIntent.getBroadcast(
                context, (sessionId + isExtension + System.currentTimeMillis()).hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            sm.sendTextMessage(number, null, text, pi, null)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Otvara podrazumevanu SMS aplikaciju sa popunjenim brojem i tekstom. */
    fun openSmsApp(context: Context, number: String, text: String): Boolean = try {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number"))
            .putExtra("sms_body", text)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (e: Exception) {
        false
    }
}

class SmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AppStore.init(context)
        val sessionId = intent.getStringExtra(SmsSender.EXTRA_SESSION) ?: return
        val isExtension = intent.getBooleanExtra(SmsSender.EXTRA_EXTENSION, false)
        ParkingManager.onSmsSent(context, sessionId, isExtension, resultCode == Activity.RESULT_OK)
    }
}
