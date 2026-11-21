package com.safeguard.app.domain.repository

import com.safeguard.app.domain.model.NearbyPlace
import com.safeguard.app.domain.model.PlaceCategory
import kotlinx.coroutines.flow.Flow

interface NearbyRepository {
    fun getCachedPlacesFlow(): Flow<List<NearbyPlace>>
    suspend fun getNearbyPlaces(
        userLat: Double,
        userLon: Double,
        forceRefresh: Boolean = false,
        filterCategory: PlaceCategory = PlaceCategory.ALL
    ): List<NearbyPlace>
}
