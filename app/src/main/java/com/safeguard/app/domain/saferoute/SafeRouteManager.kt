package com.safeguard.app.domain.saferoute

import android.content.Context
import android.util.Log
import com.safeguard.app.data.local.location.LocationTracker
import com.safeguard.app.domain.alert.sender.SmsSender
import com.safeguard.app.domain.model.Contact
import com.safeguard.app.domain.repository.ContactRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class SafeRouteSession(
    val isActive: Boolean = false,
    val destination: String = "",
    val etaMinutes: Int = 0,
    val startTimeMs: Long = 0L,
    val estimatedArrivalMs: Long = 0L,
    val notifiedContactPhones: List<String> = emptyList(),
    val breadcrumbs: List<com.safeguard.app.data.local.location.GeoPoint> = emptyList()
) {
    val remainingMinutes: Int
        get() {
            if (!isActive) return 0
            val diff = (estimatedArrivalMs - System.currentTimeMillis()) / (60 * 1000)
            return diff.coerceAtLeast(0).toInt()
        }
}

@Singleton
class SafeRouteManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val locationTracker: LocationTracker,
    private val contactRepository: ContactRepository,
    private val smsSender: SmsSender
) {
    private val _routeSession = MutableStateFlow(SafeRouteSession())
    val routeSession: StateFlow<SafeRouteSession> = _routeSession.asStateFlow()

    suspend fun startJourney(
        destination: String,
        etaMinutes: Int,
        specificContact: Contact? = null
    ): Boolean {
        val contacts = if (specificContact != null) {
            listOf(specificContact)
        } else {
            contactRepository.getAllContacts()
        }

        if (contacts.isEmpty()) {
            Log.w(TAG, "No emergency contacts to share safe route with")
            return false
        }

        val location = locationTracker.getHighAccuracyLocation(4000L) ?: locationTracker.getLastCachedLocation()
        val locUrl = location?.toMapsUrl() ?: "https://maps.google.com"

        val message = "SafeGuard Safe Route: I have started my journey to $destination. Estimated travel time: $etaMinutes mins. Live location: $locUrl. I will confirm upon safe arrival."

        val notified = mutableListOf<String>()
        contacts.forEach { contact ->
            val sent = smsSender.sendDirectTestSms(contact.phone, message)
            if (sent) notified.add(contact.phone)
        }

        if (notified.isEmpty()) {
            Log.w(TAG, "Safe route failed to notify any emergency contacts")
            return false
        }

        val now = System.currentTimeMillis()
        val arrivalTime = now + (etaMinutes * 60 * 1000L)

        _routeSession.value = SafeRouteSession(
            isActive = true,
            destination = destination,
            etaMinutes = etaMinutes,
            startTimeMs = now,
            estimatedArrivalMs = arrivalTime,
            notifiedContactPhones = notified
        )

        Log.i(TAG, "Safe route journey started to $destination (ETA: $etaMinutes m)")
        return true
    }

    suspend fun confirmArrival(): Boolean {
        val current = _routeSession.value
        if (!current.isActive) return false

        val contacts = contactRepository.getAllContacts()
        val message = "SafeGuard Safe Route: I have safely arrived at ${current.destination}. Safe arrival confirmed."

        contacts.forEach { contact ->
            if (current.notifiedContactPhones.isEmpty() || current.notifiedContactPhones.contains(contact.phone)) {
                smsSender.sendDirectTestSms(contact.phone, message)
            }
        }

        _routeSession.value = SafeRouteSession()
        Log.i(TAG, "Safe route arrival confirmed at ${current.destination}")
        return true
    }

    fun cancelJourney() {
        _routeSession.value = SafeRouteSession()
    }

    fun recordBreadcrumb(point: com.safeguard.app.data.local.location.GeoPoint) {
        val current = _routeSession.value
        if (current.isActive) {
            _routeSession.value = current.copy(breadcrumbs = current.breadcrumbs + point)
        }
    }

    companion object {
        private const val TAG = "SafeRouteManager"
    }
}
