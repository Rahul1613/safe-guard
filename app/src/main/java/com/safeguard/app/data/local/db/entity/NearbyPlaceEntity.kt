package com.safeguard.app.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "nearby_places")
data class NearbyPlaceEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val type: String, // "police", "hospital", "pharmacy"
    val latitude: Double,
    val longitude: Double,
    val address: String? = null,
    val phone: String? = null,
    val distanceMeters: Float = 0f,
    val cachedAt: Long = System.currentTimeMillis()
)
