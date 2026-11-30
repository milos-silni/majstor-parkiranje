@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package rs.majstor.parkiranje.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import rs.majstor.parkiranje.data.AppStore
import rs.majstor.parkiranje.data.SessionStatus
import rs.majstor.parkiranje.reminder.ReminderScheduler

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by AppStore.settings.collectAsStateWithLifecycle()
    var exactOk by remember { mutableStateOf(ReminderScheduler.canScheduleExact(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { exactOk = ReminderScheduler.canScheduleExact(context) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Podešavanja") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Nazad") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section("Podsetnik pre isteka")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 20, 30).forEach { m ->
                    FilterChip(
                        selected = settings.reminderLeadMin == m,
                        onClick = {
                            AppStore.updateSettings { it.copy(reminderLeadMin = m) }
                            AppStore.sessions.value.filter { it.status == SessionStatus.ACTIVE }
                                .forEach { ReminderScheduler.schedule(context, it) }
                        },
                        label = { Text("$m min") },
                    )
                }
            }
            if (Build.VERSION.SDK_INT >= 31) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (exactOk) "Tačni alarmi su dozvoljeni." else "Tačni alarmi nisu dozvoljeni — podsetnik može da kasni.",
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                    )
                    if (!exactOk) OutlinedButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                    }) { Text("Dozvoli") }
                }
            }
            HorizontalDivider()

            Section("Način slanja SMS-a")
            Choice("Direktno iz aplikacije", "Brže; omogućava produženje jednim dodirom iz obaveštenja.", settings.sendDirect) {
                AppStore.updateSettings { it.copy(sendDirect = true) }
            }
            Choice("Preko SMS aplikacije", "Aplikacija samo pripremi poruku, vi pritisnete Pošalji.", !settings.sendDirect) {
                AppStore.updateSettings { it.copy(sendDirect = false) }
            }
            HorizontalDivider()

            Section("Tekst poruke")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Zameni Č, Ć, Š, Ž, Đ")
                    Text("npr. ČA123ŠŽ → CA123SZ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = settings.stripDiacritics, onCheckedChange = { v -> AppStore.updateSettings { it.copy(stripDiacritics = v) } })
            }
            HorizontalDivider()

            Section("Zapamćena mesta")
            val spots by AppStore.spots.collectAsStateWithLifecycle()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Mesta gde ste platili: ${spots.size}. Koriste se samo na telefonu, za predlog zone.",
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(onClick = { AppStore.clearSpots() }, enabled = spots.isNotEmpty()) { Text("Obriši") }
            }
            HorizontalDivider()

            Text(
                "Brojevi i zone su informativni i mogu se promeniti. Uvek proverite broj na tabli zone. " +
                    "Aplikacija ne naplaćuje ništa — cenu SMS karte naplaćuje vaš mobilni operater. " +
                    "Lokacija se koristi samo na uređaju, za predlog grada i zone. Mapa koristi OpenStreetMap pločice.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Section(title: String) = Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

@Composable
private fun Choice(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(selected, onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Column {
            Text(title)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
