package rs.majstor.parkiranje.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/** Jednostavno skladište stanja aplikacije (SharedPreferences + JSON) sa StateFlow-ovima za UI. */
object AppStore {
    private lateinit var prefs: SharedPreferences
    private val json = Json { ignoreUnknownKeys = true }

    private val _plates = MutableStateFlow<List<Plate>>(emptyList())
    val plates: StateFlow<List<Plate>> = _plates.asStateFlow()

    private val _activePlateId = MutableStateFlow<String?>(null)
    val activePlateId: StateFlow<String?> = _activePlateId.asStateFlow()

    private val _sessions = MutableStateFlow<List<ParkingSession>>(emptyList())
    val sessions: StateFlow<List<ParkingSession>> = _sessions.asStateFlow()

    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private val _lastZone = MutableStateFlow<Map<String, String>>(emptyMap())
    val lastZoneByCity: StateFlow<Map<String, String>> = _lastZone.asStateFlow()

    private val _spots = MutableStateFlow<List<ParkSpot>>(emptyList())
    val spots: StateFlow<List<ParkSpot>> = _spots.asStateFlow()

    private val _lastCityId = MutableStateFlow<String?>(null)
    val lastCityId: StateFlow<String?> = _lastCityId.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("store", Context.MODE_PRIVATE)
        _plates.value = read("plates") ?: emptyList()
        _activePlateId.value = prefs.getString("activePlate", null) ?: _plates.value.firstOrNull()?.id
        _sessions.value = read("sessions") ?: emptyList()
        _settings.value = read("settings") ?: Settings()
        _lastZone.value = read("lastZone") ?: emptyMap()
        _lastCityId.value = prefs.getString("lastCity", null)
        _spots.value = read("spots") ?: emptyList()
    }

    private inline fun <reified T> read(key: String): T? =
        prefs.getString(key, null)?.let { runCatching { json.decodeFromString<T>(it) }.getOrNull() }

    private inline fun <reified T> write(key: String, value: T) {
        prefs.edit().putString(key, json.encodeToString(value)).apply()
    }

    // ---- Tablice ----
    val activePlate: Plate? get() = _plates.value.find { it.id == _activePlateId.value } ?: _plates.value.firstOrNull()

    fun savePlate(plate: Plate) {
        _plates.update { list ->
            if (list.any { it.id == plate.id }) list.map { if (it.id == plate.id) plate else it } else list + plate
        }
        write("plates", _plates.value)
        setActivePlate(plate.id)
    }

    fun deletePlate(id: String) {
        _plates.update { it.filterNot { p -> p.id == id } }
        write("plates", _plates.value)
        if (_activePlateId.value == id) setActivePlate(_plates.value.firstOrNull()?.id)
    }

    fun setActivePlate(id: String?) {
        _activePlateId.value = id
        prefs.edit().putString("activePlate", id).apply()
    }

    fun newId(): String = UUID.randomUUID().toString()

    // ---- Parking sesije ----
    fun session(id: String): ParkingSession? = _sessions.value.find { it.id == id }

    fun upsertSession(session: ParkingSession) {
        _sessions.update { list ->
            if (list.any { it.id == session.id }) list.map { if (it.id == session.id) session else it } else list + session
        }
        write("sessions", _sessions.value)
    }

    fun removeSession(id: String) {
        _sessions.update { it.filterNot { s -> s.id == id } }
        write("sessions", _sessions.value)
    }

    /** Uklanja sesije koje su istekle pre više od sat vremena ili neuspele. */
    fun pruneSessions(now: Long = System.currentTimeMillis()) {
        val before = _sessions.value
        val after = before.filter { it.status != SessionStatus.FAILED && it.expiresAt > now - 60 * 60_000L }
        if (after.size != before.size) {
            _sessions.value = after
            write("sessions", after)
        }
    }

    // ---- Podešavanja / poslednji izbor ----
    fun updateSettings(transform: (Settings) -> Settings) {
        _settings.update(transform)
        write("settings", _settings.value)
    }

    fun rememberZone(cityId: String, zoneId: String) {
        _lastZone.update { it + (cityId to zoneId) }
        write("lastZone", _lastZone.value)
        _lastCityId.value = cityId
        prefs.edit().putString("lastCity", cityId).apply()
    }

    // ---- Zapamćena mesta ----
    /** Pamti mesto plaćanja; bliska mesta (< 30 m) se zamenjuju novim. Čuva najviše 300 mesta. */
    fun addSpot(spot: ParkSpot) {
        _spots.update { list ->
            (list.filterNot {
                it.cityId == spot.cityId &&
                    rs.majstor.parkiranje.location.LocationHelper.distanceKm(it.lat, it.lng, spot.lat, spot.lng) < 0.03
            } + spot).takeLast(300)
        }
        write("spots", _spots.value)
    }

    fun nearestSpot(cityId: String, lat: Double, lng: Double, maxMeters: Double): ParkSpot? =
        _spots.value.filter { it.cityId == cityId }
            .map { it to rs.majstor.parkiranje.location.LocationHelper.distanceKm(lat, lng, it.lat, it.lng) * 1000 }
            .filter { it.second <= maxMeters }
            .minByOrNull { it.second }?.first

    fun clearSpots() {
        _spots.value = emptyList()
        write("spots", _spots.value)
    }
}
