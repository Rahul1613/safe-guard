package com.safeguard.app.ui.settings

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.safeguard.app.R
import com.safeguard.app.data.local.security.BrandHelper
import com.safeguard.app.domain.model.WhatsAppMode
import com.safeguard.app.ui.theme.RedPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToContacts: () -> Unit = {},
    onNavigateToBrandGuide: () -> Unit,
    onNavigateToSelfTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsState()
    val contactsCount by viewModel.contactsCount.collectAsState()
    val scrollState = rememberScrollState()
    var showTelegramTokenDialog by remember { mutableStateOf(false) }
    var tokenInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.btn_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(16.dp)
        ) {
            // Section: General
            SettingsSectionHeader(stringResource(R.string.settings_section_general))

            SettingsNavigationItem(
                title = stringResource(R.string.settings_contacts_title),
                subtitle = stringResource(R.string.settings_contacts_summary, contactsCount),
                icon = Icons.Default.People,
                onClick = onNavigateToContacts
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Section: Triggers & Timing
            SettingsSectionHeader(stringResource(R.string.settings_section_triggers))

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.settings_window_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.settings_window_summary, settings.windowMs / 1000f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Slider(
                        value = settings.windowMs / 1000f,
                        onValueChange = { seconds ->
                            viewModel.updateWindowMs((seconds * 1000).toLong())
                        },
                        valueRange = 1.0f..3.0f,
                        steps = 3
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Shake Trigger Switch
            SettingsSwitchItem(
                title = stringResource(R.string.settings_shake_title),
                subtitle = stringResource(R.string.settings_shake_summary),
                icon = Icons.Default.Vibration,
                checked = settings.shakeEnabled,
                onCheckedChange = { viewModel.toggleShake(it) }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Section: Channels & Telemetry
            SettingsSectionHeader(stringResource(R.string.settings_section_channels))

            // WhatsApp Mode Picker
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.settings_whatsapp_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.updateWhatsAppMode(WhatsAppMode.MANUAL) }
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_whatsapp_manual),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        if (settings.whatsappMode == WhatsAppMode.MANUAL) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = RedPrimary)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.updateWhatsAppMode(WhatsAppMode.AUTO) }
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_whatsapp_auto),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        if (settings.whatsappMode == WhatsAppMode.AUTO) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = RedPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.settings_whatsapp_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live Web Tracking
            SettingsSwitchItem(
                title = stringResource(R.string.settings_tracking_title),
                subtitle = stringResource(R.string.settings_tracking_summary),
                icon = Icons.Default.Timer,
                checked = settings.trackingEnabled,
                onCheckedChange = { viewModel.toggleTracking(it) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Telegram Bot Toggle
            SettingsSwitchItem(
                title = stringResource(R.string.settings_telegram_title),
                subtitle = stringResource(R.string.settings_telegram_summary),
                icon = Icons.AutoMirrored.Filled.Message,
                checked = settings.telegramEnabled,
                onCheckedChange = { viewModel.toggleTelegram(it) }
            )

            if (settings.telegramEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                SettingsNavigationItem(
                    title = "Telegram Bot Token",
                    subtitle = if (settings.telegramBotToken.isNotBlank()) "Configured (${settings.telegramBotToken.take(10)}...)" else "Tap to enter Telegram Bot Token from @BotFather",
                    icon = Icons.Default.Lock,
                    onClick = {
                        tokenInput = settings.telegramBotToken
                        showTelegramTokenDialog = true
                    }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Section: Diagnostics & Verification
            SettingsSectionHeader("Testing & Device Reliability")

            // Brand Battery Guide
            SettingsNavigationItem(
                title = stringResource(R.string.settings_battery_guide_title),
                subtitle = stringResource(R.string.settings_battery_guide_summary, BrandHelper.getBrandName()),
                icon = Icons.Default.BatteryChargingFull,
                onClick = onNavigateToBrandGuide
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Trigger Self-Test Runner
            SettingsNavigationItem(
                title = stringResource(R.string.settings_selftest_title),
                subtitle = stringResource(R.string.settings_selftest_summary),
                icon = Icons.Default.Sensors,
                onClick = onNavigateToSelfTest
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Test Mode Toggle
            SettingsSwitchItem(
                title = stringResource(R.string.settings_test_mode_title),
                subtitle = stringResource(R.string.settings_test_mode_summary),
                icon = Icons.Default.WarningAmber,
                checked = settings.testMode,
                onCheckedChange = { viewModel.toggleTestMode(it) }
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showTelegramTokenDialog) {
        AlertDialog(
            onDismissRequest = { showTelegramTokenDialog = false },
            title = { Text("Telegram Bot Token") },
            text = {
                Column {
                    Text(
                        text = "Enter your Telegram bot token from @BotFather. Emergency photos and audio clips will be sent directly to your saved contacts' Telegram IDs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("Bot Token") },
                        placeholder = { Text("123456789:ABCDefGhIJKlmNoPQRsTUVwxyZ") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateTelegramBotToken(tokenInput)
                        showTelegramTokenDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTelegramTokenDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
private fun SettingsSwitchItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun SettingsNavigationItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
