package com.safeguard.app.ui.onboarding.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NoAccounts
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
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
import com.safeguard.app.ui.theme.RedContainer
import com.safeguard.app.ui.theme.RedPrimary
import com.safeguard.app.ui.theme.SafeGreen
import com.safeguard.app.ui.theme.SafeGreenLight

/**
 * First-install-only Privacy & Zero Data Collection screen.
 * Shown once before the tutorial and setup steps.
 */
@Composable
fun WelcomeScreen(modifier: Modifier = Modifier) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(24.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(RedContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = RedPrimary,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Welcome to SafeGuard",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Your personal, offline-first safety companion. Before we begin, here is our clear privacy promise — shown only on first install.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(20.dp))

        PrivacyPromiseCard(
            icon = Icons.Default.NoAccounts,
            title = "No Ads. No Data Selling. No Advertising Tracking.",
            description = "SafeGuard does NOT show ads, run analytics, or sell your personal data. We never collect contacts, messages, or background location for marketing or third parties.",
            bgColor = SafeGreenLight,
            iconColor = SafeGreen
        )

        Spacer(modifier = Modifier.height(12.dp))

        PrivacyPromiseCard(
            icon = Icons.Default.Lock,
            title = "Encrypted Local Storage On Your Phone",
            description = "Your emergency contacts, Safety & Duress PINs, medical profile, and captured photos/audio stay encrypted locally on your device — you can wipe them anytime in Settings.",
            bgColor = Color(0xFFE3F2FD),
            iconColor = Color(0xFF1565C0)
        )

        Spacer(modifier = Modifier.height(12.dp))

        PrivacyPromiseCard(
            icon = Icons.Default.PhoneAndroid,
            title = "Emergency-Only Live Tracking & SIM SMS",
            description = "Emergency SMS is sent directly via your SIM. Only when an active SOS or Safe Walk runs (if Live Tracking is ON), your live GPS location, battery %, and display name are sent via Firebase solely for your shared emergency link.",
            bgColor = Color(0xFFFFF3E0),
            iconColor = Color(0xFFE65100)
        )

        Spacer(modifier = Modifier.height(12.dp))

        PrivacyPromiseCard(
            icon = Icons.Default.VerifiedUser,
            title = "Full Control & Instant Wipe",
            description = "You choose which permissions to allow (SMS, Location, Camera, Microphone, Accessibility for hardware triggers) and you can permanently wipe all local evidence anytime in Settings.",
            bgColor = RedContainer.copy(alpha = 0.6f),
            iconColor = RedPrimary
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Tap Next to see a quick, one-time walkthrough of how every SafeGuard feature works.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PrivacyPromiseCard(
    icon: ImageVector,
    title: String,
    description: String,
    bgColor: Color,
    iconColor: Color
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier
                    .size(26.dp)
                    .padding(top = 2.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
