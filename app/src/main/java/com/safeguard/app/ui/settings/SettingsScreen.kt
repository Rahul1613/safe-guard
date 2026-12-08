package com.safeguard.app.ui.settings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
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
    val isCrashDetectionActive by viewModel.isCrashDetectionActive.collectAsState()
    val medicalProfile by viewModel.medicalProfile.collectAsState()
    var showMedicalDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var showTelegramTokenDialog by remember { mutableStateOf(false) }
    var tokenInput by remember { mutableStateOf("") }
    var showTelegramChatIdDialog by remember { mutableStateOf(false) }
    var chatIdInput by remember { mutableStateOf("") }
    var isTestingTelegram by remember { mutableStateOf(false) }
    var showDriveUploadUrlDialog by remember { mutableStateOf(false) }
    var driveUploadUrlInput by remember { mutableStateOf("") }
    var showDriveFolderUrlDialog by remember { mutableStateOf(false) }
    var driveFolderUrlInput by remember { mutableStateOf("") }
    var isTestingDrive by remember { mutableStateOf(false) }
    var showAppLockDialog by remember { mutableStateOf(false) }
    var appLockPinInput by remember { mutableStateOf("") }
    var appLockError by remember { mutableStateOf<String?>(null) }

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
                onClick = {
                    if (viewModel.isAppLockActive()) {
                        appLockPinInput = ""
                        appLockError = null
                        showAppLockDialog = true
                    } else {
                        onNavigateToContacts()
                    }
                }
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

            Spacer(modifier = Modifier.height(10.dp))

            // Vehicle Crash & Fall Detection Switch
            SettingsSwitchItem(
                title = "Accident & Fall Detection",
                subtitle = "Monitor G-force collisions & hard falls (30s auto-SOS countdown)",
                icon = Icons.Default.Sensors,
                checked = isCrashDetectionActive,
                onCheckedChange = { viewModel.toggleCrashDetection(it) }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Emergency Medical ID (ICE)
            SettingsNavigationItem(
                title = "Emergency Medical ID (ICE)",
                subtitle = "Blood Group: ${medicalProfile.bloodGroup.ifBlank { "Not set" }} • Allergies: ${medicalProfile.allergies.ifBlank { "None" }}",
                icon = Icons.Default.WarningAmber,
                onClick = { showMedicalDialog = true }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Dual-SIM Selector for SMS Alerts
            var hasPhoneStatePerm by remember {
                mutableStateOf(
                    androidx.core.content.ContextCompat.checkSelfPermission(
                        context, android.Manifest.permission.READ_PHONE_STATE
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                )
            }
            val phoneStateLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
            ) { granted ->
                hasPhoneStatePerm = granted
            }
            val activeSims = remember(hasPhoneStatePerm) {
                if (hasPhoneStatePerm) {
                    runCatching {
                        val subMgr = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? android.telephony.SubscriptionManager
                        subMgr?.activeSubscriptionInfoList ?: emptyList()
                    }.getOrDefault(emptyList())
                } else emptyList()
            }
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "SIM Card for Emergency SMS",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (!hasPhoneStatePerm) {
                        Text(
                            text = "Allow Phone permission to detect SIM 1 / SIM 2 and pick your active recharged SIM.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { phoneStateLauncher.launch(android.Manifest.permission.READ_PHONE_STATE) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Detect SIM Cards")
                        }
                    } else {
                        val simOptions = buildList {
                            add(-1 to "Auto (Default SMS SIM)")
                            activeSims.forEach { info ->
                                val slotLabel = "SIM ${info.simSlotIndex + 1}: ${info.carrierName}"
                                add(info.subscriptionId to slotLabel)
                            }
                        }
                        simOptions.forEach { (subId, label) ->
                            val selected = settings.simSubId == subId
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.updateSimSubId(subId) }
                                    .padding(vertical = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) RedPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) {
                                    Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = RedPrimary)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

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
                Spacer(modifier = Modifier.height(8.dp))
                SettingsNavigationItem(
                    title = "Telegram Chat ID",
                    subtitle = if (settings.telegramChatId.isNotBlank()) "Configured (${settings.telegramChatId})" else "Tap to enter your numeric Telegram Chat ID",
                    icon = Icons.AutoMirrored.Filled.Message,
                    onClick = {
                        chatIdInput = settings.telegramChatId
                        showTelegramChatIdDialog = true
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        isTestingTelegram = true
                        viewModel.sendTestTelegramMessage { success, msg ->
                            isTestingTelegram = false
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isTestingTelegram
                ) {
                    Text(if (isTestingTelegram) "Sending Test Alert..." else "Send Test Telegram Alert")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Google Drive Backup Switch
            SettingsSwitchItem(
                title = "Google Drive Evidence Backup",
                subtitle = "Automatically upload emergency audio clips and photos to your Google Drive folder",
                icon = Icons.AutoMirrored.Filled.Message,
                checked = settings.googleDriveEnabled,
                onCheckedChange = { viewModel.toggleGoogleDrive(it) }
            )

            if (settings.googleDriveEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                SettingsNavigationItem(
                    title = "Google Drive Webhook / Upload URL",
                    subtitle = if (settings.googleDriveUploadUrl.isNotBlank()) "Configured (${settings.googleDriveUploadUrl.take(20)}...)" else "Tap to enter Google Apps Script Web App URL",
                    icon = Icons.Default.Lock,
                    onClick = {
                        driveUploadUrlInput = settings.googleDriveUploadUrl
                        showDriveUploadUrlDialog = true
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingsNavigationItem(
                    title = "Google Drive Folder Share Link",
                    subtitle = if (settings.googleDriveFolderUrl.isNotBlank()) "Configured (${settings.googleDriveFolderUrl.take(25)}...)" else "Tap to enter shareable folder link (attached to SMS & WhatsApp)",
                    icon = Icons.AutoMirrored.Filled.Message,
                    onClick = {
                        driveFolderUrlInput = settings.googleDriveFolderUrl
                        showDriveFolderUrlDialog = true
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        isTestingDrive = true
                        viewModel.sendTestGoogleDriveUpload { _, msg ->
                            isTestingDrive = false
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isTestingDrive
                ) {
                    Text(if (isTestingDrive) "Testing Upload..." else "Test Google Drive Upload")
                }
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

            Spacer(modifier = Modifier.height(16.dp))

            // Section: Language Selection
            SettingsSectionHeader(stringResource(R.string.settings_language_title))

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Choose App Display Language",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    val languages = listOf(
                        Triple("en", stringResource(R.string.settings_language_en), "English"),
                        Triple("mr", stringResource(R.string.settings_language_mr), "मराठी"),
                        Triple("hi", stringResource(R.string.settings_language_hi), "हिन्दी")
                    )

                    languages.forEach { (code, label, nativeName) ->
                        val isSelected = settings.language == code || (settings.language.isBlank() && code == "en")
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.updateLanguage(code)
                                    val locale = java.util.Locale(code)
                                    java.util.Locale.setDefault(locale)
                                    val config = context.resources.configuration
                                    config.setLocale(locale)
                                    context.resources.updateConfiguration(config, context.resources.displayMetrics)
                                }
                                .padding(vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = nativeName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) RedPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = RedPrimary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Privacy & Data Security Dashboard Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = RedPrimary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Privacy & Data Governance",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "• Local Storage: Offline Room DB, PBKDF2 salt-hashed PIN, Keystore AES-256-GCM evidence.\n" +
                                "• Evidence Retention: 7-day auto-purge policy permanently deletes old recordings.\n" +
                                "• Cloud Transmission: No telemetry. External uploads only occur to user-configured Google Drive or Telegram webhooks.\n" +
                                "• Emergency Disclaimer: SafeGuard is a personal defense tool. SOS alerts are routed directly via cellular SMS and voice calls. Never rely solely on internet channels in life-critical situations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // User Trust & Banking Safety Guarantee Card
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = androidx.compose.ui.graphics.Color(0xFF22C55E)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Banking & Privacy Guarantee",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = androidx.compose.ui.graphics.Color(0xFF22C55E)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "• 100% Isolated From GPay / PhonePe / Bank Apps: SafeGuard has zero permission to view your screen content or typed keystrokes. Your UPI PINs and banking passwords can never be intercepted.\n\n" +
                               "• Zero Mic / Camera Eavesdropping: Microphone and camera are completely dormant during normal daily use and activate ONLY when an active emergency SOS is confirmed.\n\n" +
                               "• No Advertising or Data Selling: SafeGuard contains zero trackers, zero ads, and transmits zero personal data to any external marketing network.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            val cleared = viewModel.clearAllEvidence()
                            Toast.makeText(context, "Wiped $cleared stored evidence files and all logs.", Toast.LENGTH_SHORT).show()
                        },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Wipe All Local Evidence Now")
                    }
                }
            }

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

    if (showTelegramChatIdDialog) {
        AlertDialog(
            onDismissRequest = { showTelegramChatIdDialog = false },
            title = { Text("Telegram Chat ID") },
            text = {
                Column {
                    Text(
                        text = "Enter your personal or group Telegram Chat ID (e.g. from @userinfobot).\n\nIMPORTANT: You must open your bot in Telegram and tap /start so it has permission to message you.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = chatIdInput,
                        onValueChange = { chatIdInput = it },
                        label = { Text("Chat ID") },
                        placeholder = { Text("e.g. 123456789") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateTelegramChatId(chatIdInput)
                        showTelegramChatIdDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTelegramChatIdDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDriveUploadUrlDialog) {
        AlertDialog(
            onDismissRequest = { showDriveUploadUrlDialog = false },
            title = { Text("Google Drive Webhook URL") },
            text = {
                Column {
                    Text(
                        text = "Enter your Google Apps Script Web App URL.\n\nThis script automatically uploads captured audio recordings and photos directly into your designated Google Drive folder.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = driveUploadUrlInput,
                        onValueChange = { driveUploadUrlInput = it },
                        label = { Text("Web App Script URL") },
                        placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateGoogleDriveUploadUrl(driveUploadUrlInput)
                        showDriveUploadUrlDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDriveUploadUrlDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDriveFolderUrlDialog) {
        AlertDialog(
            onDismissRequest = { showDriveFolderUrlDialog = false },
            title = { Text("Google Drive Folder Share Link") },
            text = {
                Column {
                    Text(
                        text = "Enter the shareable link of your Google Drive folder (e.g. shared with family members).\n\nThis link will be automatically attached to your emergency SMS and WhatsApp alert so family can view evidence with one tap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = driveFolderUrlInput,
                        onValueChange = { driveFolderUrlInput = it },
                        label = { Text("Folder Link") },
                        placeholder = { Text("https://drive.google.com/drive/folders/...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateGoogleDriveFolderUrl(driveFolderUrlInput)
                        showDriveFolderUrlDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDriveFolderUrlDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAppLockDialog) {
        AlertDialog(
            onDismissRequest = { showAppLockDialog = false },
            title = { Text("App Lock Verification", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Enter your security PIN to modify emergency contacts or settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = appLockPinInput,
                        onValueChange = {
                            if (it.length <= 6 && it.all { ch -> ch.isDigit() }) {
                                appLockPinInput = it
                            }
                        },
                        label = { Text("Security PIN") },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    appLockError?.let {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (viewModel.verifyAppLockPin(appLockPinInput)) {
                            showAppLockDialog = false
                            onNavigateToContacts()
                        } else {
                            appLockError = "Incorrect PIN"
                        }
                    }
                ) {
                    Text("Unlock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAppLockDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showMedicalDialog) {
        var nameInput by remember(medicalProfile) { mutableStateOf(medicalProfile.fullName) }
        var bloodInput by remember(medicalProfile) { mutableStateOf(medicalProfile.bloodGroup) }
        var allergiesInput by remember(medicalProfile) { mutableStateOf(medicalProfile.allergies) }
        var conditionsInput by remember(medicalProfile) { mutableStateOf(medicalProfile.medicalConditions) }
        var doctorInput by remember(medicalProfile) { mutableStateOf(medicalProfile.primaryDoctorPhone) }

        AlertDialog(
            onDismissRequest = { showMedicalDialog = false },
            title = { Text("Emergency Medical ID (ICE)", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = bloodInput,
                        onValueChange = { bloodInput = it },
                        label = { Text("Blood Group (e.g. O+, B+)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = allergiesInput,
                        onValueChange = { allergiesInput = it },
                        label = { Text("Allergies") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = conditionsInput,
                        onValueChange = { conditionsInput = it },
                        label = { Text("Medical Conditions") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = doctorInput,
                        onValueChange = { doctorInput = it },
                        label = { Text("Primary Doctor Phone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveMedicalProfile(
                            medicalProfile.copy(
                                fullName = nameInput.trim(),
                                bloodGroup = bloodInput.trim(),
                                allergies = allergiesInput.trim(),
                                medicalConditions = conditionsInput.trim(),
                                primaryDoctorPhone = doctorInput.trim()
                            )
                        )
                        showMedicalDialog = false
                        Toast.makeText(context, "Medical ICE Profile saved.", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMedicalDialog = false }) {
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
