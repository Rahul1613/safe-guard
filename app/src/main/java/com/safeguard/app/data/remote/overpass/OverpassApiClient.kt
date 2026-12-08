package com.safeguard.app.data.remote.overpass

import android.location.Location
import android.util.Log
import com.safeguard.app.domain.model.NearbyPlace
import com.safeguard.app.domain.model.PlaceCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OverpassApiClient @Inject constructor() {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedPlaces: List<NearbyPlace> = emptyList()
    @Volatile
    private var lastCacheTimestamp: Long = 0L

    fun getCachedPlaces(): List<NearbyPlace> = cachedPlaces
    fun getLastCacheTimestamp(): Long = lastCacheTimestamp

    suspend fun fetchNearbyServices(
        userLat: Double,
        userLon: Double,
        radiusMeters: Int = 5000
    ): List<NearbyPlace> = withContext(Dispatchers.IO) {
        val query = """
            [out:json][timeout:15];
            (
              node["amenity"="police"](around:$radiusMeters,$userLat,$userLon);
              node["amenity"="hospital"](around:$radiusMeters,$userLat,$userLon);
              node["amenity"="pharmacy"](around:$radiusMeters,$userLat,$userLon);
            );
            out body 40;
        """.trimIndent()

        val request = Request.Builder()
            .url(OVERPASS_URL)
            .post(query.toRequestBody("text/plain".toMediaType()))
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "Overpass query returned HTTP ${response.code}")
                    return@withContext cachedPlaces
                }

                val body = response.body?.string() ?: return@withContext cachedPlaces
                val places = parseOverpassResponse(body, userLat, userLon)
                if (places.isNotEmpty()) {
                    cachedPlaces = places
                    lastCacheTimestamp = System.currentTimeMillis()
                    Log.i(TAG, "Updated nearby safe havens cache with ${places.size} places")
                }
                places
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error executing Overpass API query: ${e.message}, falling back to cache", e)
            cachedPlaces
        }
    }

    fun parseOverpassResponse(jsonStr: String, userLat: Double, userLon: Double): List<NearbyPlace> {
        val places = mutableListOf<NearbyPlace>()
        return try {
            val root = JSONObject(jsonStr)
            val elements = root.optJSONArray("elements") ?: return emptyList()

            for (i in 0 until elements.length()) {
                val elem = elements.getJSONObject(i)
                val id = elem.optString("id", i.toString())
                val lat = elem.optDouble("lat", 0.0)
                val lon = elem.optDouble("lon", 0.0)
                val tags = elem.optJSONObject("tags") ?: continue

                val amenity = tags.optString("amenity", "")
                val category = when (amenity) {
                    "police" -> PlaceCategory.POLICE
                    "hospital" -> PlaceCategory.HOSPITAL
                    "pharmacy" -> PlaceCategory.PHARMACY
                    else -> continue
                }

                val name = tags.optString("name", "").ifBlank {
                    when (category) {
                        PlaceCategory.POLICE -> "Police Station"
                        PlaceCategory.HOSPITAL -> "Hospital / Clinic"
                        PlaceCategory.PHARMACY -> "Pharmacy"
                        else -> "Emergency Service"
                    }
                }

                val phone = tags.optString("phone", "").ifBlank {
                    tags.optString("contact:phone", "").ifBlank { null }
                }

                val street = tags.optString("addr:street", "")
                val city = tags.optString("addr:city", "")
                val address = if (street.isNotBlank() || city.isNotBlank()) {
                    listOf(street, city).filter { it.isNotBlank() }.joinToString(", ")
                } else null

                val results = FloatArray(1)
                Location.distanceBetween(userLat, userLon, lat, lon, results)
                val distance = results[0]

                places.add(
                    NearbyPlace(
                        id = id,
                        name = name,
                        type = category,
                        latitude = lat,
                        longitude = lon,
                        address = address,
                        phone = phone,
                        distanceMeters = distance
                    )
                )
            }
            places.sortedBy { it.distanceMeters }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse Overpass JSON: ${e.message}")
            places
        }
    }

    companion object {
        private const val TAG = "OverpassApiClient"
        private const val OVERPASS_URL = "https://overpass-api.de/api/interpreter"
    }
}
