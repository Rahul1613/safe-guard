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

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float = 0f,
    val speed: Float = 0f,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toMapsUrl(): String = "https://maps.google.com/?q=$latitude,$longitude"
}

@Singleton
class LocationTracker @Inject constructor(
    @ApplicationContext private val context: Context
) {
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
        return withTimeoutOrNull(timeoutMs) {
            try {
                // 1. Try high accuracy current fix via FusedLocationProvider
                val cts = CancellationTokenSource()
                val currentLoc = fusedClient.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    cts.token
                ).await()

                if (currentLoc != null) {
                    return@withTimeoutOrNull currentLoc.toGeoPoint()
                }

                // 2. Fallback to fused last known location
                val lastFused = fusedClient.lastLocation.await()
                if (lastFused != null && isRecent(lastFused)) {
                    return@withTimeoutOrNull lastFused.toGeoPoint()
                }

                // 3. Fallback to Android LocationManager GPS or Network
                val gpsLoc = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                if (gpsLoc != null && isRecent(gpsLoc)) {
                    return@withTimeoutOrNull gpsLoc.toGeoPoint()
                }

                val netLoc = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                if (netLoc != null) {
                    return@withTimeoutOrNull netLoc.toGeoPoint()
                }

                null
            } catch (e: Exception) {
                Log.w(TAG, "Error acquiring high accuracy location: ${e.message}")
                null
            }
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
                    trySend(loc.toGeoPoint())
                }
            }
        }

        fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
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
