package com.safeguard.app.ui.onboarding.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CarCrash
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.PhoneCallback
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.safeguard.app.ui.theme.EmergencyOrange
import com.safeguard.app.ui.theme.RedContainer
import com.safeguard.app.ui.theme.RedPrimary
import com.safeguard.app.ui.theme.SafeGreen
import com.safeguard.app.ui.theme.SafeGreenLight

/**
 * One-time interactive guide explaining what to configure and how to use every SafeGuard feature.
 * Intentionally excludes live SOS / 112 triggering to prevent false emergency or police calls.
 */
@Composable
fun AppTutorialScreen(modifier: Modifier = Modifier) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "How SafeGuard Works",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Text(
            text = "A quick one-time guide showing what to enter during setup and how to use each safety tool.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Important safety notice: NO live SOS / 112 demo
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = RedContainer.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = RedPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "No False Emergency / Police Calls",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = RedPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "The live SOS / 112 button is NOT demonstrated here to avoid accidental calls to police. Use Emergency Test Mode or Send Test Alert in Settings whenever you want to practice safely.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        SectionHeader("1. What You Will Enter Next")

        TutorialCard(
            icon = Icons.Default.Contacts,
            title = "Trusted Emergency Contacts",
            description = "Add family or close friends (e.g. mother, sister, friend) with their 10-digit phone numbers so alerts reach them immediately.",
            tint = RedPrimary
        )

        TutorialCard(
            icon = Icons.Default.SimCard,
            title = "Dual-SIM Selection & Auto Failover",
            description = "After setup, open Settings -> SIM Card for Emergency SMS -> Detect SIM Cards and select the SIM that has an active SMS recharge. If one SIM fails, SafeGuard automatically retries on your second SIM.",
            tint = Color(0xFF1565C0)
        )

        TutorialCard(
            icon = Icons.Default.Key,
            title = "Safety PIN & Duress (Silent) PIN",
            description = "Set two 4-6 digit PINs: your Real PIN cancels an active alert, while your Duress PIN looks cancelled on screen if someone forces you, but secretly keeps live GPS tracking and recording running.",
            tint = SafeGreen
        )

        TutorialCard(
            icon = Icons.Default.MedicalServices,
            title = "Medical Profile & Custom Messages",
            description = "Save your blood group, allergies, and medical notes in Settings so first responders can view them on the Level 2 Emergency screen.",
            tint = EmergencyOrange
        )

        SectionHeader("2. How to Use Every Safety Feature")

        TutorialCard(
            icon = Icons.Default.VolumeUp,
            title = "Hardware Volume / Power Trigger",
            description = "Once Accessibility permission is enabled, press your volume/power button pattern even when the phone screen is off or locked to start protection silently.",
            tint = RedPrimary
        )

        TutorialCard(
            icon = Icons.Default.Bluetooth,
            title = "Bluetooth & Pull-Pin / Headset Trigger",
            description = "Pair a Bluetooth panic button, smart keychain (pull-pin style), or wired headset. Pressing the media/panic button triggers protection even from inside a pocket or bag.",
            tint = Color(0xFF1565C0)
        )

        TutorialCard(
            icon = Icons.Default.DirectionsWalk,
            title = "Safe Walk & Check-In Timer",
            description = "Start Safe Walk or a Check-In timer before travelling alone. If you do not mark yourself safe before the timer ends or deviate from your route, your contacts are notified.",
            tint = SafeGreen
        )

        TutorialCard(
            icon = Icons.Default.CarCrash,
            title = "Crash & Fall Detection (Gyro + Accelerometer)",
            description = "Turn this on in Settings while driving or riding. If a severe collision or hard fall is detected, a 30-second 'Are you OK?' popup appears so you can cancel false alarms.",
            tint = EmergencyOrange
        )

        TutorialCard(
            icon = Icons.Default.QrCodeScanner,
            title = "Cab / Auto Number Plate OCR Scanner",
            description = "Point your camera at a cab or auto-rickshaw number plate before boarding to scan and log the vehicle number quickly.",
            tint = Color(0xFF6A1B9A)
        )

        TutorialCard(
            icon = Icons.Default.PhoneCallback,
            title = "Fake Call Escape",
            description = "Schedule or launch a realistic incoming fake call with ringtone and voice audio to safely step away from uncomfortable situations.",
            tint = Color(0xFF00838F)
        )

        TutorialCard(
            icon = Icons.Default.LocalHospital,
            title = "Nearby Help Finder",
            description = "Find nearby Police Stations, Hospitals, Pharmacies, and Fire Stations around your GPS location — with offline caching if signal drops.",
            tint = RedPrimary
        )

        TutorialCard(
            icon = Icons.Default.CameraAlt,
            title = "Encrypted Photo, Audio & Siren / Strobe",
            description = "During emergencies, SafeGuard captures encrypted photos and ambient audio locally on your device and can sound a loud siren with flashlight strobe.",
            tint = Color(0xFF455A64)
        )

        TutorialCard(
            icon = Icons.Default.Science,
            title = "Emergency Test Mode & Send Test Alert",
            description = "Use Emergency Test Mode or Settings -> Send Test Alert to verify SMS, SIM selection, and triggers safely without starting a real emergency or calling 112.",
            tint = SafeGreen,
            containerColor = SafeGreenLight.copy(alpha = 0.65f)
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun SectionHeader(text: String) {
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun TutorialCard(
    icon: ImageVector,
    title: String,
    description: String,
    tint: Color,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .size(24.dp)
                    .padding(top = 2.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
