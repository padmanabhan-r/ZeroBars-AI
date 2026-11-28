package site.hammerlimbo.zerobars.core.geo

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import site.hammerlimbo.zerobars.core.trip.LatLon

/** A GPS fix: where, how sure, which way, when. */
data class Fix(val at: LatLon, val accuracyM: Float, val bearing: Float?, val atMillis: Long)

/**
 * Foreground location only. Updates run while a screen that needs them is visible ([start]/[stop]); GPS works with
 * no signal and in airplane mode. The position never leaves the phone except inside an SOS the person sends.
 */
class LocationSource(private val context: Context) {
    private val client = LocationServices.getFusedLocationProviderClient(context)
    private val _fix = MutableStateFlow<Fix?>(null)
    val fix: StateFlow<Fix?> = _fix
    private var users = 0

    fun granted(): Boolean = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private val callback = object : LocationCallback() {
        override fun onLocationResult(r: LocationResult) {
            r.lastLocation?.let { l ->
                _fix.value = Fix(LatLon(l.latitude, l.longitude), l.accuracy, if (l.hasBearing()) l.bearing else null, l.time)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (!granted()) return
        if (users++ > 0) return
        client.lastLocation.addOnSuccessListener { l ->
            if (l != null && _fix.value == null) _fix.value = Fix(LatLon(l.latitude, l.longitude), l.accuracy, null, l.time)
        }
        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3_000).setMinUpdateIntervalMillis(1_000).build()
        client.requestLocationUpdates(req, callback, Looper.getMainLooper())
    }

    fun stop() {
        if (users == 0) return
        if (--users == 0) client.removeLocationUpdates(callback)
    }

    /** For JVM screen renders and tests only. */
    fun inject(f: Fix) { _fix.value = f }

    /** A fix younger than [maxAgeMs], or null. */
    fun recent(maxAgeMs: Long = 10 * 60_000L): Fix? = _fix.value?.takeIf { System.currentTimeMillis() - it.atMillis < maxAgeMs }

    /** A recent fix, or GPS started and up to [timeoutMs] waited for one (GPS works with no signal). Null without permission. */
    suspend fun await(timeoutMs: Long = 8_000, maxAgeMs: Long = 10 * 60_000L): Fix? {
        recent(maxAgeMs)?.let { return it }
        if (!granted()) return null
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { start() }
        return try {
            kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
                var f = recent(maxAgeMs)
                while (f == null) { kotlinx.coroutines.delay(300); f = recent(maxAgeMs) }
                f
            }
        } finally { kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable + kotlinx.coroutines.Dispatchers.Main) { stop() } }
    }
}
