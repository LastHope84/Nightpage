package com.example.nightpage

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.nightpage.astro.Observer
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs

/** The bundled short list of Italian cities both screens start from. */
val CITIES = listOf(
    Observer("Rome", 41.9028, 12.4964),
    Observer("Milan", 45.4642, 9.1900),
    Observer("Naples", 40.8518, 14.2681),
    Observer("Turin", 45.0703, 7.6869),
    Observer("Palermo", 38.1157, 13.3615)
)

/**
 * The selected observing place, remembered between launches. Positions are
 * stored as text so a saved latitude or longitude keeps its decimals.
 */
object LocationStore {
    private const val PREFS = "nightpage_prefs"
    private const val KEY_NAME = "location_name"
    private const val KEY_LAT = "location_lat"
    private const val KEY_LON = "location_lon"

    fun load(context: Context): Observer? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val name = prefs.getString(KEY_NAME, null) ?: return null
        val lat = prefs.getString(KEY_LAT, null)?.toDoubleOrNull() ?: return null
        val lon = prefs.getString(KEY_LON, null)?.toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return Observer(name, lat, lon)
    }

    fun save(context: Context, observer: Observer) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_NAME, observer.name)
            .putString(KEY_LAT, observer.latitudeDeg.toString())
            .putString(KEY_LON, observer.longitudeDeg.toString())
            .apply()
    }
}

/** Parses the manual-coordinates dialog's fields. A comma decimal is accepted. */
object Coordinates {
    fun parse(name: String, latitude: String, longitude: String): Observer? {
        val lat = latitude.trim().replace(',', '.').toDoubleOrNull() ?: return null
        val lon = longitude.trim().replace(',', '.').toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        val label = name.trim().ifBlank { "Custom" }
        return Observer(label, lat, lon)
    }

    /** Readable degrees: "41.90° N, 12.50° E". */
    fun format(latitudeDeg: Double, longitudeDeg: Double): String {
        val northSouth = if (latitudeDeg >= 0) "N" else "S"
        val eastWest = if (longitudeDeg >= 0) "E" else "W"
        return String.format(
            Locale.ENGLISH, "%.2f° %s, %.2f° %s",
            abs(latitudeDeg), northSouth, abs(longitudeDeg), eastWest
        )
    }
}

/**
 * An optional exact position from the phone. Nothing here runs at launch: it
 * is called only after the reader taps "Use my location" and grants the
 * permission. A failure or refusal leaves the manual choices untouched.
 */
object LocationFinder {
    fun hasPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun current(context: Context): Location? = suspendCancellableCoroutine { continuation ->
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (manager == null || !hasPermission(context)) {
            continuation.resume(null)
            return@suspendCancellableCoroutine
        }

        val lastKnown = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { provider ->
            runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }

        val fresh = lastKnown != null && System.currentTimeMillis() - lastKnown.time < 10 * 60_000L
        if (fresh) {
            continuation.resume(lastKnown)
            return@suspendCancellableCoroutine
        }

        val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
        if (provider == null) {
            continuation.resume(lastKnown)
            return@suspendCancellableCoroutine
        }

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                runCatching { manager.removeUpdates(this) }
                if (continuation.isActive) continuation.resume(location)
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

            override fun onProviderEnabled(provider: String) {}

            override fun onProviderDisabled(provider: String) {}
        }

        val requested = runCatching {
            manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
        }
        if (requested.isFailure) {
            continuation.resume(lastKnown)
            return@suspendCancellableCoroutine
        }
        continuation.invokeOnCancellation {
            runCatching { manager.removeUpdates(listener) }
        }
    }
}
