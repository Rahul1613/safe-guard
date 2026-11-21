package com.safeguard.app.data.repository

import com.safeguard.app.data.local.db.dao.NearbyPlaceDao
import com.safeguard.app.data.local.db.entity.NearbyPlaceEntity
import com.safeguard.app.data.remote.overpass.OverpassApiClient
import com.safeguard.app.domain.model.NearbyPlace
import com.safeguard.app.domain.model.PlaceCategory
import com.safeguard.app.domain.repository.NearbyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NearbyRepositoryImpl @Inject constructor(
    private val nearbyPlaceDao: NearbyPlaceDao,
    private val overpassApiClient: OverpassApiClient
) : NearbyRepository {

    override fun getCachedPlacesFlow(): Flow<List<NearbyPlace>> {
        return nearbyPlaceDao.getAllNearbyPlacesFlow().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun getNearbyPlaces(
        userLat: Double,
        userLon: Double,
        forceRefresh: Boolean,
        filterCategory: PlaceCategory
    ): List<NearbyPlace> {
        val cached = nearbyPlaceDao.getAllNearbyPlaces()
        val cacheIsFresh = cached.isNotEmpty() && (System.currentTimeMillis() - cached.first().cachedAt < CACHE_VALIDITY_MS)

        val places = if (!forceRefresh && cacheIsFresh) {
            cached.map { it.toDomain() }
        } else {
            val freshPlaces = overpassApiClient.fetchNearbyServices(userLat, userLon)
            if (freshPlaces.isNotEmpty()) {
                val entities = freshPlaces.map { it.toEntity() }
                nearbyPlaceDao.clearAll()
                nearbyPlaceDao.insertPlaces(entities)
                freshPlaces
            } else {
                cached.map { it.toDomain() }
            }
        }

        return if (filterCategory == PlaceCategory.ALL) {
            places
        } else {
            places.filter { it.type == filterCategory }
        }
    }

    private fun NearbyPlaceEntity.toDomain(): NearbyPlace = NearbyPlace(
        id = id,
        name = name,
        type = when (type) {
            "police" -> PlaceCategory.POLICE
            "hospital" -> PlaceCategory.HOSPITAL
            "pharmacy" -> PlaceCategory.PHARMACY
            else -> PlaceCategory.ALL
        },
        latitude = latitude,
        longitude = longitude,
        address = address,
        phone = phone,
        distanceMeters = distanceMeters
    )

    private fun NearbyPlace.toEntity(): NearbyPlaceEntity = NearbyPlaceEntity(
        id = id,
        name = name,
        type = when (type) {
            PlaceCategory.POLICE -> "police"
            PlaceCategory.HOSPITAL -> "hospital"
            PlaceCategory.PHARMACY -> "pharmacy"
            PlaceCategory.ALL -> "all"
        },
        latitude = latitude,
        longitude = longitude,
        address = address,
        phone = phone,
        distanceMeters = distanceMeters,
        cachedAt = System.currentTimeMillis()
    )

    companion object {
        private const val CACHE_VALIDITY_MS = 3600_000L // 1 hour cache
    }
}
