package com.safeguard.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.safeguard.app.data.local.security.PermissionManager
import com.safeguard.app.domain.repository.SettingsRepository
import com.safeguard.app.domain.sensor.CrashAndFallDetectionEngine
import com.safeguard.app.ui.navigation.SafeGuardNavGraph
import com.safeguard.app.ui.theme.RedPrimary
import com.safeguard.app.ui.theme.SafeGreen
import com.safeguard.app.ui.theme.SafeGuardTheme
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    settingsRepository: SettingsRepository
) : ViewModel() {
    val isOnboardingCompleted: StateFlow<Boolean?> = settingsRepository.settingsFlow
        .map { it.isOnboardingCompleted }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    @Inject
    lateinit var permissionManager: PermissionManager

    @Inject
    lateinit var crashDetectionEngine: CrashAndFallDetectionEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialRoute = intent?.getStringExtra("navigate_to")
        setContent {
            SafeGuardTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val onboardingStatus by mainViewModel.isOnboardingCompleted.collectAsState()
                    val crashEvent by crashDetectionEngine.activeCrashEvent.collectAsState()
                    if (onboardingStatus != null) {
                        SafeGuardNavGraph(
                            isOnboardingCompleted = onboardingStatus == true,
                            permissionManager = permissionManager,
                            initialRoute = initialRoute
                        )
                    }
                    crashEvent?.let { event ->
                        val title = if (event.type == CrashAndFallDetectionEngine.CrashType.VEHICLE_COLLISION) {
                            "Vehicle Collision Detected!"
                        } else {
                            "Hard Fall Detected!"
                        }
                        AlertDialog(
                            onDismissRequest = {},
                            title = { Text(title, fontWeight = FontWeight.Bold, color = RedPrimary) },
                            text = {
                                Text(
                                    "Impact: ${"%.1f".format(event.peakGForce)}G. " +
                                        "Sending Level 2 Emergency SOS in ${event.secondsRemaining}s unless you cancel."
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = { crashDetectionEngine.cancelCrashAlert() },
                                    colors = ButtonDefaults.buttonColors(containerColor = SafeGreen)
                                ) {
                                    Text("I'm OK (Cancel)")
                                }
                            },
                            dismissButton = {
                                OutlinedButton(onClick = { crashDetectionEngine.escalateNow() }) {
                                    Text("Send SOS Now", color = RedPrimary)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
