package com.safeguard.app.ui.ocr

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeguard.app.R
import com.safeguard.app.data.local.location.LocationTracker
import com.safeguard.app.domain.alert.sender.SmsSender
import com.safeguard.app.domain.ocr.PlateOcrScanner
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CabPlateUiState(
    val isScanning: Boolean = false,
    val detectedPlate: String? = null,
    val isSendingSms: Boolean = false,
    val smsSentSuccess: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class CabPlateOcrViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ocrScanner: PlateOcrScanner,
    private val contactRepository: ContactRepository,
    private val settingsRepository: SettingsRepository,
    private val smsSender: SmsSender,
    private val locationTracker: LocationTracker
) : ViewModel() {

    private val _uiState = MutableStateFlow(CabPlateUiState())
    val uiState: StateFlow<CabPlateUiState> = _uiState.asStateFlow()

    fun onImageCaptured(bitmap: Bitmap) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isScanning = true, errorMessage = null)
            val plate = ocrScanner.scanLicensePlate(bitmap)
            if (plate != null) {
                _uiState.value = _uiState.value.copy(
                    isScanning = false,
                    detectedPlate = plate
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    isScanning = false,
                    errorMessage = "No license plate recognized. Please align the number plate inside the frame."
                )
            }
        }
    }

    fun sharePlateViaSms() {
        val plate = _uiState.value.detectedPlate ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSendingSms = true)

            val contacts = contactRepository.getAllContacts()
            val settings = settingsRepository.settingsFlow.first()
            val location = locationTracker.getHighAccuracyLocation(5000L)
            val mapsUrl = location?.toMapsUrl() ?: "https://maps.google.com"

            val message = "SafeGuard Alert: I am boarding a vehicle with license plate: $plate. Live location: $mapsUrl"

            var sentCount = 0
            contacts.forEach { contact ->
                try {
                    val res = smsSender.sendEmergencySms(
                        sessionId = 0L,
                        contact = contact,
                        messageText = message,
                        simSubId = settings.simSubId,
                        isTestMode = settings.testMode
                    )
                    if (res.status != com.safeguard.app.domain.model.DeliveryStatus.FAILED) {
                        sentCount++
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed sending plate SMS to ${contact.phone}: ${e.message}")
                }
            }

            _uiState.value = _uiState.value.copy(
                isSendingSms = false,
                smsSentSuccess = sentCount > 0
            )
        }
    }

    fun resetDetection() {
        _uiState.value = CabPlateUiState()
    }

    companion object {
        private const val TAG = "CabPlateOcrViewModel"
    }
}
