package com.safeguard.app.ui.onboarding.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.safeguard.app.R
import com.safeguard.app.data.local.security.PermissionManager
import com.safeguard.app.ui.theme.RedContainer
import com.safeguard.app.ui.theme.RedPrimary
import com.safeguard.app.ui.theme.SafeGreen
import com.safeguard.app.ui.theme.SafeGreenLight

@Composable
fun PermissionWizardScreen(
    permissionManager: PermissionManager,
    onAllRequiredGranted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Reactive states checked on resume
    var isSmsGranted by remember { mutableStateOf(permissionManager.isSmsPermissionGranted()) }
    var isCallGranted by remember { mutableStateOf(permissionManager.isCallPermissionGranted()) }
    var isFgLocationGranted by remember { mutableStateOf(permissionManager.isFineLocationGranted()) }
    var isBgLocationGranted by remember { mutableStateOf(permissionManager.isBackgroundLocationGranted()) }
    var isNotificationGranted by remember { mutableStateOf(permissionManager.isNotificationPermissionGranted()) }
    var isMicGranted by remember { mutableStateOf(permissionManager.isMicrophoneGranted()) }
    var isCameraGranted by remember { mutableStateOf(permissionManager.isCameraGranted()) }
    var isOverlayGranted by remember { mutableStateOf(permissionManager.isOverlayPermissionGranted()) }
    var isBatteryOptIgnored by remember { mutableStateOf(permissionManager.isIgnoringBatteryOptimizations()) }
    var isAccessibilityEnabled by remember { mutableStateOf(permissionManager.isAccessibilityServiceEnabled()) }
    var showAccessibilityDisclosureDialog by remember { mutableStateOf(false) }
    var showSmsDisclosureDialog by remember { mutableStateOf(false) }

    fun refreshStates() {
        isSmsGranted = permissionManager.isSmsPermissionGranted()
        isCallGranted = permissionManager.isCallPermissionGranted()
        isFgLocationGranted = permissionManager.isFineLocationGranted()
        isBgLocationGranted = permissionManager.isBackgroundLocationGranted()
        isNotificationGranted = permissionManager.isNotificationPermissionGranted()
        isMicGranted = permissionManager.isMicrophoneGranted()
        isCameraGranted = permissionManager.isCameraGranted()
        isOverlayGranted = permissionManager.isOverlayPermissionGranted()
        isBatteryOptIgnored = permissionManager.isIgnoringBatteryOptimizations()
        isAccessibilityEnabled = permissionManager.isAccessibilityServiceEnabled()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshStates()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Permission launch handlers
    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshStates() }
    val callLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshStates() }
    val fgLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refreshStates() }
    val bgLocationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshStates() }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshStates() }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshStates() }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshStates() }

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(20.dp)
    ) {
        Text(
            text = stringResource(R.string.perm_wizard_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.perm_wizard_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        // 1. SMS
        PermissionItemCard(
            title = stringResource(R.string.perm_sms_title),
            description = stringResource(R.string.perm_sms_desc),
            icon = Icons.Default.Sms,
            isGranted = isSmsGranted,
            onRequest = {
                if (isSmsGranted) {
                    smsLauncher.launch(Manifest.permission.SEND_SMS)
                } else {
                    showSmsDisclosureDialog = true
                }
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 2. Phone Calls
        PermissionItemCard(
            title = stringResource(R.string.perm_calls_title),
            description = stringResource(R.string.perm_calls_desc),
            icon = Icons.Default.Call,
            isGranted = isCallGranted,
            onRequest = { callLauncher.launch(Manifest.permission.CALL_PHONE) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 3. Foreground Location
        PermissionItemCard(
            title = stringResource(R.string.perm_location_fg_title),
            description = stringResource(R.string.perm_location_fg_desc),
            icon = Icons.Default.LocationOn,
            isGranted = isFgLocationGranted,
            onRequest = {
                fgLocationLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        )

        // 4. Background Location (Only if foreground is granted, per Android 10+ rules)
        if (isFgLocationGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Spacer(modifier = Modifier.height(10.dp))
            PermissionItemCard(
                title = stringResource(R.string.perm_location_bg_title),
                description = stringResource(R.string.perm_location_bg_desc),
                icon = Icons.Default.LocationOn,
                isGranted = isBgLocationGranted,
                onRequest = {
                    bgLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 5. Notifications (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PermissionItemCard(
                title = stringResource(R.string.perm_notifications_title),
                description = stringResource(R.string.perm_notifications_desc),
                icon = Icons.Default.Notifications,
                isGranted = isNotificationGranted,
                onRequest = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        // 6. Microphone
        PermissionItemCard(
            title = stringResource(R.string.perm_mic_title),
            description = stringResource(R.string.perm_mic_desc),
            icon = Icons.Default.Mic,
            isGranted = isMicGranted,
            onRequest = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 7. Camera
        PermissionItemCard(
            title = stringResource(R.string.perm_camera_title),
            description = stringResource(R.string.perm_camera_desc),
            icon = Icons.Default.CameraAlt,
            isGranted = isCameraGranted,
            onRequest = { cameraLauncher.launch(Manifest.permission.CAMERA) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 8. Accessibility Service (Primary Trigger)
        PermissionItemCard(
            title = stringResource(R.string.perm_accessibility_title),
            description = stringResource(R.string.perm_accessibility_desc),
            icon = Icons.Default.Accessibility,
            isGranted = isAccessibilityEnabled,
            actionLabel = stringResource(R.string.btn_open_settings),
            onRequest = {
                if (isAccessibilityEnabled) {
                    context.startActivity(permissionManager.createAccessibilitySettingsIntent())
                } else {
                    showAccessibilityDisclosureDialog = true
                }
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 9. Ignore Battery Optimization
        PermissionItemCard(
            title = stringResource(R.string.perm_battery_title),
            description = stringResource(R.string.perm_battery_desc),
            icon = Icons.Default.BatteryAlert,
            isGranted = isBatteryOptIgnored,
            actionLabel = stringResource(R.string.btn_open_settings),
            onRequest = { context.startActivity(permissionManager.createBatteryOptimizationIntent()) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // 10. Display Over Other Apps (Fake Call)
        PermissionItemCard(
            title = stringResource(R.string.perm_overlay_title),
            description = stringResource(R.string.perm_overlay_desc),
            icon = Icons.Default.Visibility,
            isGranted = isOverlayGranted,
            actionLabel = stringResource(R.string.btn_open_settings),
            onRequest = { context.startActivity(permissionManager.createOverlaySettingsIntent()) }
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onAllRequiredGranted,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(stringResource(R.string.btn_continue))
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showAccessibilityDisclosureDialog) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDisclosureDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.disclosure_accessibility_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.disclosure_accessibility_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.disclosure_accessibility_privacy_guarantee),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAccessibilityDisclosureDialog = false
                        context.startActivity(permissionManager.createAccessibilitySettingsIntent())
                    }
                ) {
                    Text(stringResource(R.string.btn_agree_and_open_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityDisclosureDialog = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }

    if (showSmsDisclosureDialog) {
        AlertDialog(
            onDismissRequest = { showSmsDisclosureDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.disclosure_sms_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.disclosure_sms_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.disclosure_sms_privacy_guarantee),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSmsDisclosureDialog = false
                        smsLauncher.launch(Manifest.permission.SEND_SMS)
                    }
                ) {
                    Text(stringResource(R.string.btn_agree_and_grant))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSmsDisclosureDialog = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }
}

@Composable
private fun PermissionItemCard(
    title: String,
    description: String,
    icon: ImageVector,
    isGranted: Boolean,
    actionLabel: String = stringResource(R.string.btn_grant),
    onRequest: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isGranted) SafeGreenLight else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            if (isGranted) SafeGreen.copy(alpha = 0.15f) else RedContainer,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isGranted) SafeGreen else RedPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                if (isGranted) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = SafeGreen,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!isGranted) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onRequest,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
