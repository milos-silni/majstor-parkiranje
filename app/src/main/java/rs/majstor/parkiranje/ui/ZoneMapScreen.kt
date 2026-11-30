@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package rs.majstor.parkiranje.ui

import android.graphics.Color as AColor
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import rs.majstor.parkiranje.data.AppStore
import rs.majstor.parkiranje.data.Cities
import rs.majstor.parkiranje.data.Zone
import rs.majstor.parkiranje.data.ZoneMaps

/** Mapa zona izabranog grada: obojene zone (dodir = izbor zone), vaša lokacija i mesta gde ste ranije platili. */
@Composable
fun ZoneMapScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val vm: HomeViewModel = viewModel()
    val city = Cities.byId(vm.cityId)
    val shapes = remember(city?.id) { city?.let { ZoneMaps.forCity(context, it) } ?: emptyList() }
    val spots = remember(city?.id) { AppStore.spots.value.filter { it.cityId == city?.id } }
    val user = vm.userLatLng

    fun pick(zone: Zone) {
        vm.zoneId = zone.id
        onBack()
    }

    val mapView = remember {
        Configuration.getInstance().apply {
            userAgentValue = context.packageName
            load(context, context.getSharedPreferences("osmdroid", 0))
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            isTilesScaledToDpi = true
            minZoomLevel = 6.0
            maxZoomLevel = 19.5
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { mapView.onResume() }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { mapView.onPause() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mapa zona" + (city?.let { " · ${it.name}" } ?: "")) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Nazad") } },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            AndroidView(
                factory = {
                    mapView.apply {
                        overlays.clear()
                        if (city != null) {
                            // Manje stroge zone ispod, strože iznad (dodir pogađa gornju).
                            val order = city.zones.map { it.id }
                            shapes.sortedByDescending { order.indexOf(it.zone.id) }.forEach { shape ->
                                val c = shape.zone.color.toInt()
                                shape.polygons.forEach { rings ->
                                    overlays.add(
                                        Polygon(this).apply {
                                            points = rings[0].map { GeoPoint(it[1], it[0]) }
                                            holes = rings.drop(1).map { r -> r.map { GeoPoint(it[1], it[0]) } }
                                            fillPaint.color = AColor.argb(if (shape.isOfficial) 80 else 55, AColor.red(c), AColor.green(c), AColor.blue(c))
                                            outlinePaint.color = c
                                            outlinePaint.strokeWidth = if (shape.isOfficial) 4f else 3f
                                            title = shape.zone.name
                                            setOnClickListener { _, _, _ -> pick(shape.zone); true }
                                        },
                                    )
                                }
                            }
                            // Ranije plaćena mesta: mali krugovi u boji zone.
                            spots.forEach { spot ->
                                val zone = city.zones.find { it.id == spot.zoneId } ?: return@forEach
                                overlays.add(
                                    dot(this, GeoPoint(spot.lat, spot.lng), zone.color.toInt(), 13).apply {
                                        setOnMarkerClickListener { _, _ -> pick(zone); true }
                                    },
                                )
                            }
                        }
                        if (user != null) {
                            overlays.add(
                                dot(this, GeoPoint(user.first, user.second), AColor.rgb(25, 118, 210), 10).apply {
                                    setOnMarkerClickListener { _, _ -> true }
                                },
                            )
                        }
                        overlays.add(CopyrightOverlay(context))
                        val inCity = user != null && city != null &&
                            rs.majstor.parkiranje.location.LocationHelper.distanceKm(user.first, user.second, city.lat, city.lng) <= city.radiusKm
                        val center = when {
                            inCity -> GeoPoint(user!!.first, user.second)
                            city != null -> GeoPoint(city.lat, city.lng)
                            user != null -> GeoPoint(user.first, user.second)
                            else -> GeoPoint(44.0, 20.9)
                        }
                        controller.setZoom(if (city != null) 16.0 else 7.0)
                        controller.setCenter(center)
                    }
                },
                modifier = Modifier.fillMaxSize(),
                onRelease = { it.onDetach() },
            )

            Card(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp).widthIn(max = 640.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                elevation = CardDefaults.cardElevation(6.dp),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val info = when {
                        city == null -> "Prvo izaberite grad."
                        shapes.isEmpty() -> "Za ${city.name} još nema mape zona. Krugovi označavaju mesta gde ste ranije platili — sledeći put na istom mestu zona se predlaže sama."
                        shapes.all { it.isOfficial } -> "Dodirnite zonu na mapi da je izaberete."
                        else -> "Granice su približne (izvedene iz spiska ulica operatera i OpenStreetMap mape). " +
                            "Dodirnite zonu da je izaberete i uvek proverite tablu."
                    }
                    Text(info, style = MaterialTheme.typography.bodyMedium)
                    if (city != null) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            city.zones.filter { !it.isDayTicket }.forEach { z ->
                                FilterChip(
                                    selected = (vm.zoneId ?: vm.detectedZone?.takeIf { it.cityId == city.id }?.zoneId
                                        ?: AppStore.lastZoneByCity.value[city.id]) == z.id,
                                    onClick = { pick(z) },
                                    leadingIcon = { Box(Modifier.size(12.dp).background(Color(z.color), CircleShape)) },
                                    label = { Text("${z.name} · ${z.sms}") },
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).background(Color(0xFF1976D2), CircleShape))
                        Spacer(Modifier.width(6.dp))
                        Text("Vi ste ovde", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

/** Tačka fiksne veličine (u dp) bez obzira na zum. */
private fun dot(map: MapView, at: GeoPoint, color: Int, radiusDp: Int): Marker {
    val px = (radiusDp * map.resources.displayMetrics.density).toInt()
    val d = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
        setStroke((px / 4).coerceAtLeast(3), AColor.WHITE)
        setSize(px * 2, px * 2)
    }
    return Marker(map).apply {
        position = at
        icon = d
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        setInfoWindow(null)
    }
}
