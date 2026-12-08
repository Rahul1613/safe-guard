package com.safeguard.app.data.local.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.util.Log
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

enum class LocationAccuracyLevel {
    ACCURATE,    // GPS fix, accuracy <= 25m, age < 2m
    APPROXIMATE, // Accuracy > 25m or Network provider, age < 5m
    STALE        // Older than 5m
}

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float = 0f,
    val speed: Float = 0f,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toMapsUrl(): String = "https://maps.google.com/?q=$latitude,$longitude"

    fun getAccuracyLevel(now: Long = System.currentTimeMillis()): LocationAccuracyLevel {
        val ageMs = now - timestamp
        return when {
            ageMs > 300_000L -> LocationAccuracyLevel.STALE
            accuracy in 0.1f..25.0f && ageMs <= 120_000L -> LocationAccuracyLevel.ACCURATE
            else -> LocationAccuracyLevel.APPROXIMATE
        }
    }

    fun getAgeDescription(now: Long = System.currentTimeMillis()): String {
        val ageSec = (now - timestamp) / 1000
        return when {
            ageSec < 60 -> "just now"
            ageSec < 3600 -> "${ageSec / 60}m ago"
            else -> "${ageSec / 3600}h ago"
        }
    }
}

@Singleton
class LocationTracker @Inject constructor(
    @ApplicationContext private val context: Context
) {
    @Volatile
    private var lastCachedLocation: GeoPoint? = null

    @Volatile
    var isEmergencyBatteryMode: Boolean = false

    fun getLastCachedLocation(): GeoPoint? = lastCachedLocation
    private val fusedClient: FusedLocationProviderClient by lazy {
        LocationServices.getFusedLocationProviderClient(context)
    }

    private val locationManager: LocationManager by lazy {
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    }

    /**
     * Obtains high-accuracy coordinates with an 8-second timeout, falling back
     * to last known location or network provider.
     */
    @SuppressLint("MissingPermission")
    suspend fun getHighAccuracyLocation(timeoutMs: Long = 8000L): GeoPoint? {
        val cts = CancellationTokenSource()
        return try {
            withTimeoutOrNull(timeoutMs) {
                try {
                    // 1. Try high accuracy current fix via FusedLocationProvider
                    val currentLoc = fusedClient.getCurrentLocation(
                        Priority.PRIORITY_HIGH_ACCURACY,
                        cts.token
                    ).await()

                    if (currentLoc != null) {
                        val pt = currentLoc.toGeoPoint()
                        lastCachedLocation = pt
                        return@withTimeoutOrNull pt
                    }

                    // 2. Fallback to fused last known location
                    val lastFused = fusedClient.lastLocation.await()
                    if (lastFused != null && isRecent(lastFused)) {
                        val pt = lastFused.toGeoPoint()
                        lastCachedLocation = pt
                        return@withTimeoutOrNull pt
                    }

                    // 3. Fallback to Android LocationManager GPS or Network
                    val gpsLoc = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    if (gpsLoc != null && isRecent(gpsLoc)) {
                        val pt = gpsLoc.toGeoPoint()
                        lastCachedLocation = pt
                        return@withTimeoutOrNull pt
                    }

                    val netLoc = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                    if (netLoc != null && isRecent(netLoc)) {
                        val pt = netLoc.toGeoPoint()
                        lastCachedLocation = pt
                        return@withTimeoutOrNull pt
                    }

                    null
                } catch (e: Exception) {
                    Log.w(TAG, "Error acquiring high accuracy location: ${e.message}")
                    null
                }
            }
        } finally {
            cts.cancel()
        }
    }

    /**
     * Flow of continuous periodic location updates (e.g. every 15 seconds during active alert).
     */
    @SuppressLint("MissingPermission")
    fun getLocationUpdates(intervalMs: Long = 15000L): Flow<GeoPoint> = callbackFlow {
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(intervalMs / 2)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { loc ->
                    val pt = loc.toGeoPoint()
                    lastCachedLocation = pt
                    trySend(pt)
                }
            }
        }

        try {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (e: SecurityException) {
            Log.e(TAG, "Location permission revoked during updates: ${e.message}")
            close(e)
            return@callbackFlow
        }
        awaitClose { fusedClient.removeLocationUpdates(callback) }
    }

    private fun isRecent(location: Location): Boolean {
        // Consider locations within last 15 minutes as fresh enough for emergency fallback
        return System.currentTimeMillis() - location.time < 15 * 60 * 1000L
    }

    private fun Location.toGeoPoint(): GeoPoint = GeoPoint(
        latitude = latitude,
        longitude = longitude,
        accuracy = accuracy,
        speed = speed,
        timestamp = time
    )

    companion object {
        private const val TAG = "LocationTracker"
    }
}
