package rs.majstor.parkiranje.data

import rs.majstor.parkiranje.location.LocationHelper

enum class ZoneSource { SPOT, MAP, MAP_APPROX, LAST_USED }

/** Zašto zona nije predložena na osnovu lokacije. */
enum class NoZoneReason { IMPRECISE, STALE, NOT_IN_ZONE, NO_MAP }

data class ZoneSuggestion(
    val zoneId: String?,
    val source: ZoneSource?,
    val noZoneReason: NoZoneReason? = null,
    val accuracyM: Float? = null,
)

/**
 * Odlučuje koju zonu predložiti:
 * 1) mesto gde je korisnik ranije platio (do 60 m), 2) mapa zona (unutar ili do 50 m),
 * 3) poslednja korišćena zona u gradu. Nikad ne bira "prvu zonu na spisku" — bolje nikakav predlog nego pogrešan.
 * Lokacija nepreciznija od [MAX_ACCURACY_M] se ne koristi za zonu (zone su uske, ~20 m oko ulice).
 */
object ZoneSuggester {
    const val MAX_ACCURACY_M = 60f
    /** Starija lokacija može biti sa drugog mesta (npr. dok se vozi) — ne koristi se za zonu. */
    const val MAX_AGE_MS = 15_000L
    const val SPOT_RADIUS_M = 60.0
    const val MAP_FALLBACK_M = 50.0

    fun suggest(
        city: City,
        lat: Double?,
        lng: Double?,
        accuracyM: Float?,
        ageMs: Long = 0L,
        spots: List<ParkSpot>,
        shapes: List<ZoneShape>,
        lastZoneId: String?,
    ): ZoneSuggestion {
        val lastUsed = lastZoneId?.takeIf { id -> city.zones.any { it.id == id } }
        fun fallback(reason: NoZoneReason?) =
            ZoneSuggestion(lastUsed, lastUsed?.let { ZoneSource.LAST_USED }, reason, accuracyM)

        if (lat == null || lng == null) return fallback(null)
        if (ageMs > MAX_AGE_MS) return fallback(NoZoneReason.STALE)
        if (accuracyM == null || accuracyM > MAX_ACCURACY_M) return fallback(NoZoneReason.IMPRECISE)

        spots.filter { it.cityId == city.id && city.zones.any { z -> z.id == it.zoneId } }
            .map { it to LocationHelper.distanceKm(lat, lng, it.lat, it.lng) * 1000 }
            .filter { it.second <= SPOT_RADIUS_M }
            .minByOrNull { it.second }
            ?.let { return ZoneSuggestion(it.first.zoneId, ZoneSource.SPOT, accuracyM = accuracyM) }

        if (shapes.isEmpty()) return fallback(NoZoneReason.NO_MAP)
        val match = ZoneMaps.match(shapes, city, lat, lng, MAP_FALLBACK_M)
            ?: return fallback(NoZoneReason.NOT_IN_ZONE)
        val source = if (match.shape.isOfficial && match.inside) ZoneSource.MAP else ZoneSource.MAP_APPROX
        return ZoneSuggestion(match.shape.zone.id, source, accuracyM = accuracyM)
    }
}
