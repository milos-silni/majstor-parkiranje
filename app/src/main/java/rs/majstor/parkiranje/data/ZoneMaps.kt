package rs.majstor.parkiranje.data

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Jedan prsten poligona: niz tačaka [lng, lat]. */
typealias Ring = List<DoubleArray>

/** Poligon: prvi prsten je spoljašnja granica, ostali su rupe. */
typealias PolygonRings = List<Ring>

data class ZoneShape(
    val zone: Zone,
    val polygons: List<PolygonRings>,
    /** "official", "derived-from-streets" ili "approximate". */
    val accuracy: String,
    val source: String?,
) {
    val isOfficial: Boolean get() = accuracy == "official"

    fun contains(lat: Double, lng: Double): Boolean = polygons.any { ZoneGeometry.inPolygon(lat, lng, it) }
}

object ZoneGeometry {
    /** Ray casting; x = lng, y = lat. */
    fun inRing(lat: Double, lng: Double, ring: Ring): Boolean {
        var inside = false
        var j = ring.size - 1
        for (i in ring.indices) {
            val xi = ring[i][0]; val yi = ring[i][1]
            val xj = ring[j][0]; val yj = ring[j][1]
            if ((yi > lat) != (yj > lat) && lng < (xj - xi) * (lat - yi) / (yj - yi) + xi) inside = !inside
            j = i
        }
        return inside
    }

    fun inPolygon(lat: Double, lng: Double, polygon: PolygonRings): Boolean =
        polygon.isNotEmpty() && inRing(lat, lng, polygon[0]) && polygon.drop(1).none { inRing(lat, lng, it) }

    /** Najmanja udaljenost (m) tačke do ivice poligona (ekvirektangularna projekcija, dovoljno za < 1 km). */
    fun distanceToEdgeM(lat: Double, lng: Double, polygon: PolygonRings): Double {
        val kx = 111_320.0 * kotlin.math.cos(Math.toRadians(lat))
        val ky = 110_540.0
        val px = lng * kx
        val py = lat * ky
        var best = Double.MAX_VALUE
        for (ring in polygon) for (i in 0 until ring.size - 1) {
            val ax = ring[i][0] * kx; val ay = ring[i][1] * ky
            val dx = ring[i + 1][0] * kx - ax; val dy = ring[i + 1][1] * ky - ay
            val len = dx * dx + dy * dy
            val t = if (len == 0.0) 0.0 else (((px - ax) * dx + (py - ay) * dy) / len).coerceIn(0.0, 1.0)
            val d = kotlin.math.hypot(px - ax - t * dx, py - ay - t * dy)
            if (d < best) best = d
        }
        return best
    }
}

/** Rezultat pretrage zone: [distanceM] = 0 ako je tačka unutar zone. */
data class ZoneMatch(val shape: ZoneShape, val distanceM: Double) {
    val inside: Boolean get() = distanceM == 0.0
}

/** Mape zona iz assets/zones/<cityId>.geojson (svojstva: sms, name, accuracy, source). */
object ZoneMaps {
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = mutableMapOf<String, List<ZoneShape>>()

    fun forCity(context: Context, city: City): List<ZoneShape> = synchronized(cache) {
        cache.getOrPut(city.id) {
            runCatching {
                val text = context.assets.open("zones/${city.id}.geojson").bufferedReader().use { it.readText() }
                parse(text, city)
            }.getOrDefault(emptyList())
        }
    }

    fun hasMap(context: Context, city: City) = forCity(context, city).isNotEmpty()

    /**
     * Zona na datoj tački. Ako se zone preklapaju, bira se strožija (ranije u listi zona grada).
     * Ako tačka nije ni u jednoj zoni (npr. unutar bloka, jer su zone izvedene kao pojas oko ulica),
     * vraća najbližu zonu do [maxMeters].
     */
    fun zoneAt(context: Context, city: City, lat: Double, lng: Double, maxMeters: Double = 50.0): ZoneMatch? =
        match(forCity(context, city), city, lat, lng, maxMeters)

    fun match(shapes: List<ZoneShape>, city: City, lat: Double, lng: Double, maxMeters: Double = 50.0): ZoneMatch? {
        val order = { s: ZoneShape -> city.zones.indexOfFirst { it.id == s.zone.id } }
        shapes.filter { it.contains(lat, lng) }.minByOrNull(order)?.let { return ZoneMatch(it, 0.0) }
        return shapes.map { s -> ZoneMatch(s, s.polygons.minOf { ZoneGeometry.distanceToEdgeM(lat, lng, it) }) }
            .filter { it.distanceM <= maxMeters }
            .minByOrNull { it.distanceM }
    }

    fun parse(text: String, city: City): List<ZoneShape> {
        val root = json.parseToJsonElement(text).jsonObject
        val features = root["features"]?.jsonArray ?: return emptyList()
        return features.mapNotNull { f ->
            val obj = f.jsonObject
            val props = obj["properties"]?.jsonObject ?: return@mapNotNull null
            val sms = props.str("sms") ?: return@mapNotNull null
            val zone = city.zones.firstOrNull { it.sms == sms && !it.isDayTicket }
                ?: city.zones.firstOrNull { it.sms == sms }
                ?: return@mapNotNull null
            val geometry = obj["geometry"]?.jsonObject ?: return@mapNotNull null
            val coords = geometry["coordinates"]?.jsonArray ?: return@mapNotNull null
            val polygons = when (geometry.str("type")) {
                "Polygon" -> listOf(polygon(coords))
                "MultiPolygon" -> coords.map { polygon(it.jsonArray) }
                else -> return@mapNotNull null
            }
            ZoneShape(zone, polygons, props.str("accuracy") ?: "approximate", props.str("source"))
        }
    }

    private fun polygon(rings: JsonArray): PolygonRings =
        rings.map { ring -> ring.jsonArray.map { p -> p.jsonArray.let { doubleArrayOf(it[0].jsonPrimitive.double, it[1].jsonPrimitive.double) } } }

    private fun JsonObject.str(key: String) = this[key]?.jsonPrimitive?.contentOrNull
}
