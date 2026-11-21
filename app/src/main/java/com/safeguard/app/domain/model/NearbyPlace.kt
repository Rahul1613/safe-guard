package com.safeguard.app.domain.model

enum class PlaceCategory {
    ALL,
    POLICE,
    HOSPITAL,
    PHARMACY
}

data class NearbyPlace(
    val id: String,
    val name: String,
    val type: PlaceCategory,
    val latitude: Double,
    val longitude: Double,
    val address: String? = null,
    val phone: String? = null,
    val distanceMeters: Float = 0f
) {
    fun getFormattedDistance(): String {
        return if (distanceMeters >= 1000f) {
            String.format("%.1f km", distanceMeters / 1000f)
        } else {
            "${distanceMeters.toInt()} m"
        }
    }
}
