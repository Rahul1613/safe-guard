package com.safeguard.app.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.safeguard.app.data.local.db.entity.NearbyPlaceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NearbyPlaceDao {

    @Query("SELECT * FROM nearby_places ORDER BY distanceMeters ASC")
    fun getAllNearbyPlacesFlow(): Flow<List<NearbyPlaceEntity>>

    @Query("SELECT * FROM nearby_places ORDER BY distanceMeters ASC")
    suspend fun getAllNearbyPlaces(): List<NearbyPlaceEntity>

    @Query("SELECT * FROM nearby_places WHERE type = :type ORDER BY distanceMeters ASC")
    suspend fun getNearbyPlacesByType(type: String): List<NearbyPlaceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaces(places: List<NearbyPlaceEntity>)

    @Query("DELETE FROM nearby_places")
    suspend fun clearAll()
}
