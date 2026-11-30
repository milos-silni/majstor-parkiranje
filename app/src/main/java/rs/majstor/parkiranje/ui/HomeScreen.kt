@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package rs.majstor.parkiranje.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import rs.majstor.parkiranje.data.AppStore
import rs.majstor.parkiranje.data.Cities
import rs.majstor.parkiranje.data.City
import rs.majstor.parkiranje.data.ParkSpot
import rs.majstor.parkiranje.data.ParkingSession
import rs.majstor.parkiranje.data.NoZoneReason
import rs.majstor.parkiranje.data.ZoneMaps
import rs.majstor.parkiranje.data.ZoneSource
import rs.majstor.parkiranje.data.ZoneSuggester
import rs.majstor.parkiranje.data.SessionStatus
import rs.majstor.parkiranje.data.Zone
import rs.majstor.parkiranje.location.LocationHelper
import rs.majstor.parkiranje.reminder.ReminderScheduler
import rs.majstor.parkiranje.sms.ParkingManager
import rs.majstor.parkiranje.sms.PayResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HomeViewModel : ViewModel() {
    var cityId by mutableStateOf(AppStore.lastCityId.value)
    var cityPickedManually by mutableStateOf(false)
    var zoneId by mutableStateOf<String?>(null)
    var detection by mutableStateOf<Detection>(Detection.Idle)
    var userLatLng by mutableStateOf<Pair<Double, Double>?>(null)
    var locatedAt = 0L
    var accuracyM: Float? = null
    var stopPreciseWatch: () -> Unit = {}

    override fun onCleared() = stopPreciseWatch()
    /** Zona predložena na osnovu lokacije (mapa zona ili zapamćeno mesto), za grad [detectedCityId]. */
    var detectedZone by mutableStateOf<DetectedZone?>(null)
    var started = false
}

data class DetectedZone(val cityId: String, val zoneId: String?, val source: ZoneSource?, val noZoneReason: NoZoneReason?, val accuracyM: Float?)

sealed interface Detection {
    data object Idle : Detection
    data object Locating : Detection
    data class Found(val cityId: String, val km: Double, val address: String?) : Detection
    data class OutOfRange(val nearestName: String, val km: Double) : Detection
    data class Failed(val reason: String) : Detection
}

private fun hhmm(ms: Long) = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

private fun remaining(ms: Long): String {
    if (ms <= 0) return "isteklo"
    val s = ms / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

@Composable
fun HomeScreen(onOpenPlates: () -> Unit, onOpenSettings: () -> Unit, onAddPlate: () -> Unit, onOpenMap: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    val plates by AppStore.plates.collectAsStateWithLifecycle()
    val activePlateId by AppStore.activePlateId.collectAsStateWithLifecycle()
    val sessions by AppStore.sessions.collectAsStateWithLifecycle()
    val settings by AppStore.settings.collectAsStateWithLifecycle()
    val lastZone by AppStore.lastZoneByCity.collectAsStateWithLifecycle()
    val activePlate = plates.find { it.id == activePlateId } ?: plates.firstOrNull()

    val vm: HomeViewModel = viewModel()
    var cityId by vm::cityId
    var cityPickedManually by vm::cityPickedManually
    var zoneId by vm::zoneId
    var detection by vm::detection
    var userLatLng by vm::userLatLng
    var showCityPicker by remember { mutableStateOf(false) }
    var confirmZone by remember { mutableStateOf<Zone?>(null) }
    var exactAlarmsOk by remember { mutableStateOf(ReminderScheduler.canScheduleExact(context)) }

    val city: City? = Cities.byId(cityId)
    val detectedZone = vm.detectedZone?.takeIf { d -> d.cityId == city?.id }
    val lastUsedZoneId = city?.let { c -> lastZone[c.id]?.takeIf { id -> c.zones.any { it.id == id } } }
    val suggestedZoneId = detectedZone?.zoneId?.takeIf { id -> city?.zones?.any { it.id == id } == true } ?: lastUsedZoneId
    val suggestionSource = when {
        detectedZone?.zoneId != null && detectedZone.zoneId == suggestedZoneId -> detectedZone.source
        suggestedZoneId != null -> ZoneSource.LAST_USED
        else -> null
    }
    val zone: Zone? = city?.zones?.find { it.id == zoneId } ?: city?.zones?.find { it.id == suggestedZoneId }

    val now by produceState(System.currentTimeMillis()) {
        while (true) { value = System.currentTimeMillis(); delay(1000) }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { exactAlarmsOk = ReminderScheduler.canScheduleExact(context) }

    fun handleLocation(loc: android.location.Location) {
        userLatLng = loc.latitude to loc.longitude
        vm.locatedAt = System.currentTimeMillis()
        vm.accuracyM = if (loc.hasAccuracy()) loc.accuracy else null
        val nearest = LocationHelper.nearestCity(loc.latitude, loc.longitude, Cities.all)
        if (nearest == null || nearest.second > nearest.first.radiusKm) {
            detection = Detection.OutOfRange(nearest?.first?.name ?: "-", nearest?.second ?: 0.0)
            return
        }
        val found = nearest.first
        if (!cityPickedManually) {
            if (cityId != found.id) zoneId = null
            cityId = found.id
        }
        // Predlog zone: zapamćeno mesto (do 60 m) > mapa zona > poslednja korišćena; nikad "prva na spisku".
        val sug = ZoneSuggester.suggest(
            city = found, lat = loc.latitude, lng = loc.longitude, accuracyM = vm.accuracyM,
            ageMs = LocationHelper.ageMs(loc), spots = AppStore.spots.value, shapes = ZoneMaps.forCity(context, found), lastZoneId = AppStore.lastZoneByCity.value[found.id],
        )
        vm.detectedZone = DetectedZone(
            found.id, sug.zoneId.takeIf { sug.source != ZoneSource.LAST_USED }, sug.source.takeIf { it != ZoneSource.LAST_USED },
            sug.noZoneReason, sug.accuracyM,
        )
        // Zona pronađena na osnovu lokacije poništava raniji ručni izbor u tom gradu.
        if (cityId == found.id && vm.detectedZone?.zoneId != null) zoneId = null
        detection = Detection.Found(found.id, nearest.second, null)
        LocationHelper.describe(context, loc) { address ->
            val d = detection
            if (address != null && d is Detection.Found && d.cityId == found.id) detection = d.copy(address = address)
        }

        // Zastarela ili neprecizna lokacija: grad je poznat, a zonu biramo kad stigne precizna.
        if (!LocationHelper.goodForZone(loc)) {
            vm.stopPreciseWatch()
            vm.stopPreciseWatch = LocationHelper.awaitPreciseFix(context) { better -> handleLocation(better) }
        }
    }

    fun detect() {
        vm.stopPreciseWatch()
        detection = Detection.Locating
        LocationHelper.currentLocation(context) { loc ->
            if (loc == null) {
                detection = Detection.Failed("Lokacija nije dostupna")
                return@currentLocation
            }
            handleLocation(loc)
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.any { it }) detect() else detection = Detection.Failed("Dozvola za lokaciju nije data")
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun handleResult(result: PayResult, z: Zone?) {
        val msg = when (result) {
            PayResult.SENDING -> "Šaljem SMS na ${z?.sms ?: ""}…"
            PayResult.OPENED_SMS_APP -> "Pošaljite poruku u SMS aplikaciji. Podsetnik je zakazan."
            PayResult.NEEDS_PERMISSION -> null
            PayResult.FAILED -> "Slanje nije uspelo"
        }
        if (msg != null) scope.launch { snackbar.showSnackbar(msg) }
    }

    var pendingAfterPermission by remember { mutableStateOf<(() -> Unit)?>(null) }
    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pendingAfterPermission?.invoke()
        else scope.launch {
            snackbar.showSnackbar("Bez dozvole za SMS aplikacija otvara SMS aplikaciju")
        }
        pendingAfterPermission = null
    }

    fun pay(z: Zone) {
        val plate = activePlate ?: return
        val c = city ?: return
        // Zapamti mesto samo ako je lokacija sveža i u istom gradu.
        val here = userLatLng?.takeIf {
            System.currentTimeMillis() - vm.locatedAt < 15 * 60_000L && (detection as? Detection.Found)?.cityId == c.id
        }
        fun remember(r: PayResult) {
            if (here != null && (r == PayResult.SENDING || r == PayResult.OPENED_SMS_APP)) {
                AppStore.addSpot(ParkSpot(here.first, here.second, c.id, z.id, System.currentTimeMillis()))
            }
        }
        val result = ParkingManager.pay(context, plate, c, z)
        if (result == PayResult.NEEDS_PERMISSION) {
            pendingAfterPermission = {
                val r = ParkingManager.pay(context, plate, c, z)
                remember(r)
                handleResult(r, z)
            }
            smsLauncher.launch(Manifest.permission.SEND_SMS)
        } else {
            remember(result)
            handleResult(result, z)
        }
    }

    fun extend(s: ParkingSession) {
        val result = ParkingManager.extend(context, s.id, fromUi = true)
        if (result == PayResult.NEEDS_PERMISSION) {
            pendingAfterPermission = { handleResult(ParkingManager.extend(context, s.id, fromUi = true), null) }
            smsLauncher.launch(Manifest.permission.SEND_SMS)
        } else if (result == PayResult.FAILED && !s.canExtend()) {
            scope.launch { snackbar.showSnackbar("Dostignuto je maksimalno vreme u zoni — karta se ne može produžiti") }
        } else handleResult(result, null)
    }

    LaunchedEffect(Unit) {
        if (vm.started) return@LaunchedEffect
        vm.started = true
        if (Build.VERSION.SDK_INT >= 33) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        if (LocationHelper.hasPermission(context)) detect() else locationLauncher.launch(LocationHelper.permissions)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Parkiranje", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, "Podešavanja") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SerbianBlue, titleContentColor = Color.White, actionIconContentColor = Color.White,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surfaceContainer) {
                Button(
                    onClick = { zone?.let { confirmZone = it } },
                    enabled = activePlate != null && zone != null,
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).wrapContentWidth().widthIn(max = 608.dp).fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        when {
                            activePlate == null -> "Dodajte tablicu"
                            city == null -> "Izaberite grad"
                            zone == null -> "Izaberite zonu"
                            else -> "Plati · ${zone.name} · SMS ${zone.sms}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ---- Tablica ----
            Box(Modifier.fillMaxWidth().clickable { if (activePlate == null) onAddPlate() else onOpenPlates() }) {
                if (activePlate != null) {
                    LicensePlate(activePlate.area, activePlate.number, activePlate.letters, Modifier.fillMaxWidth())
                } else {
                    LicensePlate("", "", "", Modifier.fillMaxWidth(), faded = true)
                    Text(
                        "Dodirnite da unesete tablicu",
                        modifier = Modifier.align(Alignment.Center).background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(8.dp)).padding(8.dp),
                        style = MaterialTheme.typography.titleMedium,
                        color = SerbianBlue,
                    )
                }
            }
            if (plates.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    plates.forEach { p ->
                        FilterChip(
                            selected = p.id == activePlate?.id,
                            onClick = { AppStore.setActivePlate(p.id) },
                            label = { Text(p.label.ifBlank { p.display }) },
                        )
                    }
                }
            }

            if (!exactAlarmsOk && Build.VERSION.SDK_INT >= 31) {
                WarningCard("Dozvolite tačne alarme da bi podsetnik za istek stigao na vreme.", "Dozvoli") {
                    context.startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")),
                    )
                }
            }

            // ---- Aktivne karte ----
            sessions.sortedBy { it.expiresAt }.forEach { s ->
                SessionCard(s, now, onExtend = { extend(s) }, onStop = { ParkingManager.stop(context, s.id) })
            }

            // ---- Grad ----
            Card(
                onClick = { showCityPicker = true },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                elevation = CardDefaults.cardElevation(1.dp),
            ) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocationOn, null, tint = SerbianRed)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Grad", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(city?.name ?: "Izaberite grad", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        val d = detection
                        val sub = when (d) {
                            Detection.Idle -> null
                            Detection.Locating -> "Tražim lokaciju…"
                            is Detection.Found -> if (d.cityId == cityId) {
                                "Prema lokaciji" + (d.address?.let { " · $it" } ?: "")
                            } else "Lokacija: ${Cities.byId(d.cityId)?.name}"
                            is Detection.OutOfRange -> "Niste u gradu sa SMS parkingom (najbliži: ${d.nearestName}, ${d.km.toInt()} km)"
                            is Detection.Failed -> d.reason + " — izaberite ručno"
                        }
                        if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (detection == Detection.Locating) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    } else {
                        IconButton(onClick = {
                            cityPickedManually = false
                            if (LocationHelper.hasPermission(context)) detect() else locationLauncher.launch(LocationHelper.permissions)
                        }) { Icon(Icons.Filled.Refresh, "Osveži lokaciju") }
                    }
                    Icon(Icons.Filled.KeyboardArrowDown, null)
                }
            }

            // ---- Zone ----
            if (city != null) {
                if (!city.verified) {
                    WarningCard("Brojevi za ${city.name} nisu potvrđeni na zvaničnom izvoru. Proverite broj na tabli zone pre slanja.")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Zona", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        val why = when (detectedZone?.noZoneReason) {
                            NoZoneReason.IMPRECISE -> "Čekam precizniju lokaciju" + (detectedZone.accuracyM?.let { " (sada ±${it.toInt()} m)" } ?: "")
                            NoZoneReason.STALE -> "Čekam svežu lokaciju za izbor zone"
                            NoZoneReason.NOT_IN_ZONE -> "Na ovom mestu nije pronađena zona na mapi"
                            NoZoneReason.NO_MAP, null -> null
                        }
                        val reason = when (suggestionSource) {
                            ZoneSource.SPOT -> "Ovde ste ranije platili ovu zonu"
                            ZoneSource.MAP -> "Prema mapi zona"
                            ZoneSource.MAP_APPROX -> "Prema približnoj mapi zona — proverite tablu"
                            ZoneSource.LAST_USED -> listOfNotNull(why, "poslednja korišćena zona").joinToString(" · ")
                            null -> why?.let { "$it — izaberite zonu" } ?: "Izaberite zonu prema tabli"
                        }
                        if (zoneId == null) {
                            Text(reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    TextButton(onClick = onOpenMap) {
                        Icon(Icons.Filled.Place, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Mapa zona")
                    }
                }
                city.zones.forEach { z ->
                    ZoneCard(
                        zone = z,
                        selected = z.id == zone?.id,
                        suggested = z.id == suggestedZoneId && zoneId == null,
                        onClick = { zoneId = z.id },
                    )
                }
                Text(
                    "Proverite boju i broj zone na saobraćajnom znaku. Cenu naplaćuje vaš mobilni operater.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        }
    }

    if (showCityPicker) {
        CityPickerSheet(
            userLatLng = userLatLng,
            onDismiss = { showCityPicker = false },
            onPick = {
                cityId = it.id
                zoneId = null
                cityPickedManually = true
                showCityPicker = false
            },
        )
    }

    confirmZone?.let { z ->
        val plate = activePlate
        val c = city
        if (plate != null && c != null) {
            val existing = sessions.firstOrNull {
                it.zoneId == z.id && it.plateText == plate.smsText(settings.stripDiacritics) && it.status == SessionStatus.ACTIVE && it.expiresAt > now
            }
            AlertDialog(
                onDismissRequest = { confirmZone = null },
                title = { Text(if (existing != null) "Produžiti parking?" else "Plaćanje parkinga") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${c.name} · ${z.name}")
                        Text("Poruka: ${plate.smsText(settings.stripDiacritics)}", fontWeight = FontWeight.Bold)
                        Text("Broj: ${z.sms}", fontWeight = FontWeight.Bold)
                        Text(
                            (if (z.isDayTicket) "Važi do ${hhmm(z.expiryFrom(now))}" else "Trajanje: ${z.durationMin} min") +
                                (z.priceRsd?.let { " · oko $it din" } ?: ""),
                        )
                        if (existing != null) Text("Nova karta važi do ${hhmm(existing.extendedExpiry(now))}.")
                        if (!settings.sendDirect) Text("Otvoriće se SMS aplikacija — pritisnite Pošalji.", style = MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = {
                    Button(onClick = { confirmZone = null; pay(z) }) { Text("Pošalji SMS") }
                },
                dismissButton = { TextButton(onClick = { confirmZone = null }) { Text("Otkaži") } },
            )
        } else confirmZone = null
    }
}

@Composable
private fun WarningCard(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF4E5))) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Warning, null, tint = Color(0xFFE65100))
            Spacer(Modifier.width(10.dp))
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = Color(0xFF5D4037))
            if (action != null) TextButton(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
private fun ZoneCard(zone: Zone, selected: Boolean, suggested: Boolean, onClick: () -> Unit) {
    val color = Color(zone.color)
    Card(
        onClick = onClick,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f).compositeOver(MaterialTheme.colorScheme.surfaceContainer)
            } else MaterialTheme.colorScheme.surfaceContainer,
        ),
        elevation = CardDefaults.cardElevation(if (selected) 3.dp else 1.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
                Text("P", color = if (color.luminance() > 0.6f) Color.Black else Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(zone.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (suggested) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "predlog",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.background(SerbianBlue, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                val details = buildList {
                    add(
                        when {
                            zone.isDayTicket -> "dnevna karta"
                            zone.durationMin % 60 == 0 && zone.durationMin >= 60 -> "${zone.durationMin / 60} h"
                            else -> "${zone.durationMin} min"
                        },
                    )
                    zone.maxStayMin?.let { add("najviše ${if (it % 60 == 0) "${it / 60} h" else "$it min"}") }
                    zone.priceRsd?.let { add(if (zone.isDayTicket) "$it din" else "$it din/h") }
                }.joinToString(" · ")
                Text(details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOfNotNull(zone.hours, zone.note).forEach {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Text(zone.sms, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}

private fun Color.luminance(): Float = 0.299f * red + 0.587f * green + 0.114f * blue

@Composable
private fun SessionCard(s: ParkingSession, now: Long, onExtend: () -> Unit, onStop: () -> Unit) {
    val left = s.expiresAt - now
    val expired = left <= 0
    val container = when {
        s.status == SessionStatus.FAILED -> Color(0xFFFFEBEE)
        expired -> Color(0xFFFFF3E0)
        left < 10 * 60_000 -> Color(0xFFFFF8E1)
        else -> Color(0xFFE8F5E9)
    }
    Card(colors = CardDefaults.cardColors(containerColor = container)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                when {
                    s.status == SessionStatus.SENDING -> "Šalje se SMS…"
                    s.status == SessionStatus.FAILED -> "SMS nije poslat"
                    s.pendingExtension -> "Produžavam…"
                    expired -> "Karta je istekla"
                    else -> "Aktivan parking"
                },
                style = MaterialTheme.typography.labelLarge, color = Color(0xFF37474F),
            )
            Text("${s.plateDisplay} · ${s.cityName}, ${s.zoneName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Color(0xFF212121))
            if (s.status == SessionStatus.ACTIVE) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(remaining(left), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20).takeIf { !expired } ?: Color(0xFFBF360C))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "važi do ${hhmm(s.expiresAt)}" + if (s.extensions > 0) " · produženo ${s.extensions}×" else "",
                        style = MaterialTheme.typography.bodyMedium, color = Color(0xFF424242), modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (s.status != SessionStatus.SENDING && !s.pendingExtension) {
                    Button(onClick = onExtend, enabled = s.canExtend(now)) {
                        Text(if (expired || s.status == SessionStatus.FAILED || s.dayTicket) "Plati ponovo" else "Produži +${s.durationMin} min")
                    }
                }
                OutlinedButton(onClick = onStop) { Text(if (expired || s.status == SessionStatus.FAILED) "Ukloni" else "Završi") }
            }
            if (s.status == SessionStatus.ACTIVE && !s.canExtend(now) && !s.dayTicket) {
                Text("Maksimalno vreme u zoni je dostignuto.", style = MaterialTheme.typography.bodySmall, color = Color(0xFFBF360C))
            }
        }
    }
}
