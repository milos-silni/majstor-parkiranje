package rs.majstor.parkiranje

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import rs.majstor.parkiranje.data.AppStore
import rs.majstor.parkiranje.reminder.Notifications
import rs.majstor.parkiranje.sms.ParkingManager
import rs.majstor.parkiranje.sms.PayResult
import rs.majstor.parkiranje.ui.HomeScreen
import rs.majstor.parkiranje.ui.ParkingTheme
import rs.majstor.parkiranje.ui.PlatesScreen
import rs.majstor.parkiranje.ui.SettingsScreen
import rs.majstor.parkiranje.ui.ZoneMapScreen

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_EXTEND = "rs.majstor.parkiranje.OPEN_EXTEND"
        const val EXTRA_SESSION = "session"
    }

    private val pendingExtend = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppStore.init(this)
        handleIntent(intent)
        setContent {
            ParkingTheme {
                var screen by rememberSaveable { mutableStateOf("home") }
                val extendId by pendingExtend
                LaunchedEffect(extendId) {
                    val id = extendId ?: return@LaunchedEffect
                    pendingExtend.value = null
                    Notifications.cancelAlert(this@MainActivity, id)
                    val r = ParkingManager.extend(this@MainActivity, id, fromUi = true)
                    if (r == PayResult.FAILED) Toast.makeText(this@MainActivity, "Produženje nije moguće", Toast.LENGTH_LONG).show()
                }
                BackHandler(enabled = screen != "home") { screen = "home" }
                when (screen) {
                    "plates" -> PlatesScreen(onBack = { screen = "home" }, startWithEditor = false)
                    "addPlate" -> PlatesScreen(onBack = { screen = "home" }, startWithEditor = true)
                    "settings" -> SettingsScreen(onBack = { screen = "home" })
                    "map" -> ZoneMapScreen(onBack = { screen = "home" })
                    else -> HomeScreen(
                        onOpenPlates = { screen = "plates" },
                        onOpenSettings = { screen = "settings" },
                        onAddPlate = { screen = "addPlate" },
                        onOpenMap = { screen = "map" },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == ACTION_EXTEND) {
            pendingExtend.value = intent.getStringExtra(EXTRA_SESSION)
            intent.action = null
        }
    }
}
