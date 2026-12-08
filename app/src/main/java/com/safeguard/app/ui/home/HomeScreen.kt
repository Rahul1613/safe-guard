package com.safeguard.app.ui.home

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.PhoneMissed
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.safeguard.app.R
import com.safeguard.app.domain.alert.DeviceStatusReport
import com.safeguard.app.domain.saferoute.SafeRouteSession
import com.safeguard.app.ui.theme.EmergencyOrange
import com.safeguard.app.ui.theme.RedContainer
import com.safeguard.app.ui.theme.RedPrimary
import com.safeguard.app.ui.theme.SafeGreen
import com.safeguard.app.ui.theme.SafeGreenLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToSettings: () -> Unit,
    onNavigateToFixPermissions: () -> Unit,
    onNavigateToCountdown: () -> Unit,
    onNavigateToAlertLogs: () -> Unit,
    onNavigateToLevel2Emergency: () -> Unit = {},
    onNavigateToSafeWalk: () -> Unit = {},
    onNavigateToNearbyHelp: () -> Unit = {},
    onNavigateToCabPlateOcr: () -> Unit = {},
    onNavigateToSelfTest: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsState()
    val safeRouteSession by viewModel.safeRouteSession.collectAsState()
    val scrollState = rememberScrollState()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshProtectionStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.lastTriggerFired) {
        uiState.lastTriggerFired?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            viewModel.clearTriggerFeedback()
            if (message.contains("LEVEL_2")) {
                onNavigateToLevel2Emergency()
            } else if (message.contains("LEVEL_1")) {
                onNavigateToCountdown()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = RedPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.home_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToAlertLogs) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Alert Logs"
                        )
                    }
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.settings_title)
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
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Self-Check Warning Banner (if protection has issues)
            AnimatedVisibility(visible = !uiState.isProtectionActive) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = RedContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = RedPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.self_check_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = RedPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.self_check_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onNavigateToFixPermissions,
                            colors = ButtonDefaults.buttonColors(containerColor = RedPrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.self_check_action))
                        }
                    }
                }
            }

            // Active Safe Route Journey Banner
            if (safeRouteSession.isActive) {
                ActiveSafeRouteCard(
                    session = safeRouteSession,
                    onConfirmArrival = { viewModel.confirmSafeRouteArrival() },
                    onCancel = { viewModel.cancelSafeRoute() }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Protection & Device Status Monitor Card
            ProtectionStatusCard(
                isActive = uiState.isProtectionActive,
                report = uiState.selfCheckStatus?.deviceReport,
                onCardClicked = onNavigateToFixPermissions,
                onRunDiagnostics = onNavigateToSelfTest
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Main SOS Panic Button
            SosButton(
                onTap = { viewModel.onSosTapped() },
                onHold = { viewModel.onSosHeld() }
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Quick Tiles (Fake Call, Safe Walk, Check-in, Nearby Help)
            Text(
                text = "Quick Safety Tools",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickTile(
                        title = stringResource(R.string.tile_fake_call),
                        icon = Icons.AutoMirrored.Filled.PhoneMissed,
                        iconBg = Color(0xFFE3F2FD),
                        iconColor = Color(0xFF1976D2),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.showFakeCallDialog(true)
                        }
                    )

                    QuickTile(
                        title = stringResource(R.string.tile_safe_walk),
                        icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                        iconBg = Color(0xFFFFF3E0),
                        iconColor = EmergencyOrange,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onNavigateToSafeWalk()
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickTile(
                        title = "Safe Route",
                        icon = Icons.Default.Navigation,
                        iconBg = Color(0xFFE0F2F1),
                        iconColor = Color(0xFF00796B),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.showSafeRouteDialog(true)
                        }
                    )

                    QuickTile(
                        title = stringResource(R.string.tile_checkin),
                        icon = Icons.Default.Alarm,
                        iconBg = Color(0xFFEDE7F6),
                        iconColor = Color(0xFF673AB7),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.showCheckInDialog(true)
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickTile(
                        title = stringResource(R.string.tile_nearby),
                        icon = Icons.Default.LocationOn,
                        iconBg = SafeGreenLight,
                        iconColor = SafeGreen,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToNearbyHelp
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Cab / Auto Safety OCR Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToCabPlateOcr() }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(Color(0xFFFFF8E1), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DirectionsCar,
                            contentDescription = null,
                            tint = Color(0xFFF57F17),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.cab_banner_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.cab_banner_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Helplines Section
            Text(
                text = stringResource(R.string.helpline_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HelplineItem(
                    label = stringResource(R.string.helpline_112),
                    number = "112",
                    onDial = { dialNumber(context, "112") }
                )
                HelplineItem(
                    label = stringResource(R.string.helpline_1091),
                    number = "1091",
                    onDial = { dialNumber(context, "1091") }
                )
                HelplineItem(
                    label = stringResource(R.string.helpline_100),
                    number = "100",
                    onDial = { dialNumber(context, "100") }
                )
                HelplineItem(
                    label = stringResource(R.string.helpline_181),
                    number = "181",
                    onDial = { dialNumber(context, "181") }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (uiState.isFakeCallDialogVisible) {
        FakeCallSchedulerDialog(
            onDismiss = { viewModel.showFakeCallDialog(false) },
            onConfirm = { delaySeconds, name, phone ->
                viewModel.triggerFakeCall(delaySeconds, name, phone)
            }
        )
    }

    if (uiState.isCheckInDialogVisible) {
        CheckInSchedulerDialog(
            onDismiss = { viewModel.showCheckInDialog(false) },
            onConfirm = { minutes ->
                viewModel.scheduleCheckIn(minutes)
                Toast.makeText(context, context.getString(R.string.checkin_scheduled_toast, minutes), Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (uiState.isSafeRouteDialogVisible) {
        SafeRouteSharingDialog(
            onDismiss = { viewModel.showSafeRouteDialog(false) },
            onConfirm = { destination, eta ->
                viewModel.startSafeRoute(destination, eta)
                Toast.makeText(context, "Safe route journey started to $destination", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
private fun ProtectionStatusCard(
    isActive: Boolean,
    report: DeviceStatusReport?,
    onCardClicked: () -> Unit,
    onRunDiagnostics: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) SafeGreenLight else RedContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCardClicked() },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            if (isActive) SafeGreen else RedPrimary,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Default.CheckCircle else Icons.Default.Error,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isActive) {
                                stringResource(R.string.status_protected_title)
                            } else {
                                stringResource(R.string.status_unprotected_title)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isActive) Color(0xFF1B5E20) else RedPrimary
                        )

                        report?.let {
                            Text(
                                text = "${it.readinessPercentage}% Ready",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (it.readinessPercentage >= 80) SafeGreen else RedPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isActive) {
                            stringResource(R.string.status_protected_desc)
                        } else {
                            stringResource(R.string.status_unprotected_desc)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Readiness progress bar
            report?.let { r ->
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { r.readinessPercentage / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(Color.White.copy(alpha = 0.5f), RoundedCornerShape(3.dp)),
                    color = if (r.readinessPercentage >= 80) SafeGreen else RedPrimary
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Diagnostic indicators chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusPill(
                        label = if (r.isGpsAvailable) "GPS OK" else "GPS Off",
                        isOk = r.isGpsAvailable
                    )
                    StatusPill(
                        label = if (r.isSmsCapable) "SMS OK" else "SMS Error",
                        isOk = r.isSmsCapable
                    )
                    StatusPill(
                        label = r.simStateDescription,
                        isOk = r.isSimReady
                    )
                    StatusPill(
                        label = if (r.isBatteryOptimizationIgnored) "Battery OK" else "Batt Restr",
                        isOk = r.isBatteryOptimizationIgnored
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val lastTestText = if (r.lastTestTimestamp > 0L) {
                        val fmt = java.text.SimpleDateFormat("MMM dd, hh:mm a", java.util.Locale.getDefault())
                        "Last test: ${fmt.format(java.util.Date(r.lastTestTimestamp))}"
                    } else {
                        "Not tested yet"
                    }

                    Text(
                        text = lastTestText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    TextButton(onClick = onRunDiagnostics) {
                        Text("Diagnostics & Test Mode", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(label: String, isOk: Boolean) {
    Box(
        modifier = Modifier
            .background(
                if (isOk) SafeGreen.copy(alpha = 0.15f) else RedPrimary.copy(alpha = 0.15f),
                RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = if (isOk) Color(0xFF1B5E20) else RedPrimary
        )
    }
}

@Composable
private fun ActiveSafeRouteCard(
    session: SafeRouteSession,
    onConfirmArrival: () -> Unit,
    onCancel: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE0F2F1)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(Color(0xFF00796B), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Navigation,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Safe Route Active",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF004D40)
                    )
                    Text(
                        text = "En route to: ${session.destination} (${session.remainingMinutes}m remaining)",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF004D40).copy(alpha = 0.8f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onConfirmArrival,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00796B)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Confirm Arrival", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}

@Composable
private fun SafeRouteSharingDialog(
    onDismiss: () -> Unit,
    onConfirm: (destination: String, etaMinutes: Int) -> Unit
) {
    var destination by remember { mutableStateOf("") }
    var selectedEta by remember { mutableIntStateOf(30) }

    val etaOptions = listOf(
        15 to "15 mins",
        30 to "30 mins",
        45 to "45 mins",
        60 to "1 hour"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Safe Route Sharing", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Share your journey destination and ETA with emergency contacts. They will receive live tracking coordinates and safe arrival confirmation.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text("Destination (e.g., Home, Office, Hostel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Estimated Travel Time",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    etaOptions.forEach { (minutes, label) ->
                        FilterChip(
                            selected = selectedEta == minutes,
                            onClick = { selectedEta = minutes },
                            label = { Text(label, fontSize = 12.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (destination.isNotBlank()) {
                        onConfirm(destination.trim(), selectedEta)
                    }
                }
            ) {
                Text("Start Journey")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun QuickTile(
    title: String,
    icon: ImageVector,
    iconBg: Color,
    iconColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(iconBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun HelplineItem(
    label: String,
    number: String,
    onDial: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onDial() }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.PhoneInTalk,
                contentDescription = null,
                tint = RedPrimary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.Call,
                contentDescription = "Call $number",
                tint = SafeGreen,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun dialNumber(context: android.content.Context, number: String) {
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

@Composable
private fun FakeCallSchedulerDialog(
    onDismiss: () -> Unit,
    onConfirm: (delaySeconds: Int, name: String, phone: String) -> Unit
) {
    var selectedDelay by remember { mutableIntStateOf(0) }
    var callerName by remember { mutableStateOf("Dad") }
    var callerPhone by remember { mutableStateOf("+91 98765 43210") }

    val delays = listOf(
        0 to stringResource(R.string.fake_call_now),
        15 to stringResource(R.string.fake_call_15s),
        30 to stringResource(R.string.fake_call_30s),
        60 to stringResource(R.string.fake_call_1m),
        300 to stringResource(R.string.fake_call_5m)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.fake_call_schedule_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = callerName,
                    onValueChange = { callerName = it },
                    label = { Text("Caller Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = callerPhone,
                    onValueChange = { callerPhone = it },
                    label = { Text("Caller Phone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "When should it ring?",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    delays.forEach { (seconds, label) ->
                        FilterChip(
                            selected = selectedDelay == seconds,
                            onClick = { selectedDelay = seconds },
                            label = { Text(label) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selectedDelay, callerName.ifBlank { "Dad" }, callerPhone.ifBlank { "+91 98765 43210" }) }) {
                Text("Schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun CheckInSchedulerDialog(
    onDismiss: () -> Unit,
    onConfirm: (minutes: Int) -> Unit
) {
    var selectedMinutes by remember { mutableIntStateOf(15) }

    val options = listOf(
        15 to "15 minutes",
        30 to "30 minutes",
        60 to "1 hour",
        120 to "2 hours"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.checkin_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.checkin_escalation_warning),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                options.forEach { (minutes, label) ->
                    FilterChip(
                        selected = selectedMinutes == minutes,
                        onClick = { selectedMinutes = minutes },
                        label = { Text(label) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selectedMinutes) }) {
                Text("Start Timer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
