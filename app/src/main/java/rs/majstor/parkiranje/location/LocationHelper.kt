package rs.majstor.parkiranje.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import rs.majstor.parkiranje.data.City
import rs.majstor.parkiranje.data.cyrillicToSerbianLatin
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object LocationHelper {
    val permissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun hasPermission(context: Context) = permissions.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    /** Keširana lokacija starija od ovoga se ne prihvata (telefon je možda bio na drugom mestu). */
    const val MAX_AGE_MS = 5_000L
    /** Koliko najduže čekamo svežu lokaciju. */
    const val TIMEOUT_MS = 20_000L
    /** Rezervna poslednja poznata lokacija se prihvata samo ako je mlađa od ovoga. */
    const val FALLBACK_MAX_AGE_MS = 2 * 60_000L

    /** Starost lokacije u ms. */
    fun ageMs(loc: Location): Long = (SystemClock.elapsedRealtimeNanos() - loc.elapsedRealtimeNanos) / 1_000_000

    /**
     * Sveža trenutna lokacija (najviše [MAX_AGE_MS] stara, čeka do [TIMEOUT_MS]).
     * Ako ne stigne, koristi poslednju poznatu samo ako nije starija od [FALLBACK_MAX_AGE_MS].
     * Callback se poziva tačno jednom, na glavnoj niti.
     */
    @SuppressLint("MissingPermission")
    fun currentLocation(context: Context, onResult: (Location?) -> Unit) {
        if (!hasPermission(context)) return onResult(null)
        val client = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        val main = Handler(Looper.getMainLooper())
        var done = false
        fun finish(loc: Location?) {
            if (done) return
            done = true
            cts.cancel()
            onResult(loc)
        }
        fun fallback() {
            client.lastLocation
                .addOnSuccessListener { last -> finish(last?.takeIf { ageMs(it) <= FALLBACK_MAX_AGE_MS }) }
                .addOnFailureListener { finish(null) }
        }
        val request = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
            .setMaxUpdateAgeMillis(MAX_AGE_MS)
            .setDurationMillis(TIMEOUT_MS)
            .build()
        client.getCurrentLocation(request, cts.token)
            .addOnSuccessListener { loc -> if (loc != null) finish(loc) else fallback() }
            .addOnFailureListener { fallback() }
        // Sigurnosni tajmer za slučaj da servis nikad ne odgovori.
        main.postDelayed({ if (!done) fallback() }, TIMEOUT_MS + 3_000L)
    }

    fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2) * sin(dLng / 2)
        return r * 2 * atan2(sqrt(a), sqrt(1 - a))
    }

    fun nearestCity(lat: Double, lng: Double, cities: List<City>): Pair<City, Double>? =
        cities.map { it to distanceKm(lat, lng, it.lat, it.lng) }.minByOrNull { it.second }

    /** Lokacija je dovoljno sveža i precizna za izbor zone (zone su uske, ~20 m oko ulice). */
    fun goodForZone(loc: Location): Boolean =
        ageMs(loc) <= 15_000L && loc.hasAccuracy() && loc.accuracy <= rs.majstor.parkiranje.data.ZoneSuggester.MAX_ACCURACY_M

    /**
     * Prati lokaciju dok ne stigne dovoljno dobra za zonu ([goodForZone]) ili istekne [timeoutMs].
     * Vraća funkciju za prekid praćenja. Callback se poziva najviše jednom, na glavnoj niti.
     */
    @SuppressLint("MissingPermission")
    fun awaitPreciseFix(context: Context, timeoutMs: Long = 25_000L, onFix: (Location) -> Unit): () -> Unit {
        if (!hasPermission(context)) return {}
        val client = LocationServices.getFusedLocationProviderClient(context)
        val main = Handler(Looper.getMainLooper())
        var stopped = false
        lateinit var callback: LocationCallback
        val stop = {
            if (!stopped) {
                stopped = true
                client.removeLocationUpdates(callback)
            }
        }
        callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                if (!stopped && goodForZone(loc)) {
                    stop()
                    onFix(loc)
                }
            }
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L)
            .setMinUpdateIntervalMillis(500L)
            .setDurationMillis(timeoutMs)
            .build()
        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        main.postDelayed({ stop() }, timeoutMs + 1_000L)
        return stop
    }

    /** Ulica / deo grada za prikaz (pomaže da korisnik proveri zonu na tabli). */
    fun describe(context: Context, location: Location, onResult: (String?) -> Unit) {
        if (!Geocoder.isPresent()) return onResult(null)
        val geocoder = Geocoder(context, Locale.forLanguageTag("sr-Latn-RS"))
        fun format(a: android.location.Address?): String? = a?.let {
            listOfNotNull(it.thoroughfare?.let { t -> listOfNotNull(t, it.subThoroughfare).joinToString(" ") }, it.subLocality ?: it.locality)
                .distinct().joinToString(", ").cyrillicToSerbianLatin().ifBlank { null }
        }
        val main = Handler(Looper.getMainLooper())
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                geocoder.getFromLocation(location.latitude, location.longitude, 1) { list ->
                    val r = format(list.firstOrNull())
                    main.post { onResult(r) }
                }
            } else {
                Thread {
                    val r = runCatching {
                        @Suppress("DEPRECATION")
                        format(geocoder.getFromLocation(location.latitude, location.longitude, 1)?.firstOrNull())
                    }.getOrNull()
                    main.post { onResult(r) }
                }.start()
            }
        } catch (e: Exception) {
            onResult(null)
        }
    }
}
