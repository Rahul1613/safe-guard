package com.safeguard.app.ui.nearby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeguard.app.data.local.location.GeoPoint
import com.safeguard.app.data.local.location.LocationTracker
import com.safeguard.app.domain.model.NearbyPlace
import com.safeguard.app.domain.model.PlaceCategory
import com.safeguard.app.domain.repository.NearbyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NearbyHelpUiState(
    val userLocation: GeoPoint? = null,
    val places: List<NearbyPlace> = emptyList(),
    val selectedCategory: PlaceCategory = PlaceCategory.ALL,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class NearbyHelpViewModel @Inject constructor(
    private val nearbyRepository: NearbyRepository,
    private val locationTracker: LocationTracker
) : ViewModel() {

    private val _uiState = MutableStateFlow(NearbyHelpUiState())
    val uiState: StateFlow<NearbyHelpUiState> = _uiState.asStateFlow()

    init {
        loadNearbyHelp(forceRefresh = false)
    }

    fun loadNearbyHelp(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)

            val loc = locationTracker.getHighAccuracyLocation(6000L)
            if (loc == null) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Unable to acquire current GPS location. Please ensure location is enabled."
                )
                return@launch
            }

            _uiState.value = _uiState.value.copy(userLocation = loc)

            val places = nearbyRepository.getNearbyPlaces(
                userLat = loc.latitude,
                userLon = loc.longitude,
                forceRefresh = forceRefresh,
                filterCategory = _uiState.value.selectedCategory
            )

            _uiState.value = _uiState.value.copy(
                places = places,
                isLoading = false
            )
        }
    }

    fun onCategorySelected(category: PlaceCategory) {
        _uiState.value = _uiState.value.copy(selectedCategory = category)
        val userLoc = _uiState.value.userLocation
        if (userLoc != null) {
            viewModelScope.launch {
                val places = nearbyRepository.getNearbyPlaces(
                    userLat = userLoc.latitude,
                    userLon = userLoc.longitude,
                    forceRefresh = false,
                    filterCategory = category
                )
                _uiState.value = _uiState.value.copy(places = places)
            }
        }
    }
}
