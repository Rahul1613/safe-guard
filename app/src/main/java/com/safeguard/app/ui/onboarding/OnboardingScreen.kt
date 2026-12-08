package com.safeguard.app.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.safeguard.app.R
import com.safeguard.app.data.local.security.PermissionManager
import com.safeguard.app.ui.onboarding.screens.AppTutorialScreen
import com.safeguard.app.ui.onboarding.screens.BrandGuideScreen
import com.safeguard.app.ui.onboarding.screens.ContactsScreen
import com.safeguard.app.ui.onboarding.screens.PermissionWizardScreen
import com.safeguard.app.ui.onboarding.screens.PinSetupScreen
import com.safeguard.app.ui.onboarding.screens.PresetMessagesScreen
import com.safeguard.app.ui.onboarding.screens.TriggerSelfTestScreen
import com.safeguard.app.ui.onboarding.screens.WelcomeScreen
import com.safeguard.app.ui.theme.RedContainer
import com.safeguard.app.ui.theme.RedPrimary

@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    permissionManager: PermissionManager,
    onOnboardingFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val contacts by viewModel.contacts.collectAsState()
    val totalSteps = 8

    androidx.compose.runtime.LaunchedEffect(uiState.isCompleted) {
        if (uiState.isCompleted) {
            onOnboardingFinished()
        }
    }

    Scaffold(
        topBar = {
            OnboardingTopBar(
                currentStep = uiState.currentStep,
                totalSteps = totalSteps,
                onBackClicked = { viewModel.previousStep() }
            )
        },
        bottomBar = {
            OnboardingBottomBar(
                currentStep = uiState.currentStep,
                totalSteps = totalSteps,
                onNextClicked = { viewModel.nextStep() }
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Error banner if any
            uiState.errorMessage?.let { error ->
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(containerColor = RedContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = RedPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = RedPrimary
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = uiState.currentStep,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "onboarding_step_anim",
                modifier = Modifier.weight(1f)
            ) { step ->
                when (step) {
                    0 -> WelcomeScreen()
                    1 -> AppTutorialScreen()
                    2 -> ContactsScreen(
                        contacts = contacts,
                        onAddContact = { name, phone, telegramId ->
                            viewModel.addContact(name, phone, telegramId)
                        },
                        onDeleteContact = { contact ->
                            viewModel.deleteContact(contact)
                        },
                        onEditContact = { contact ->
                            viewModel.updateContact(contact)
                        },
                        onVerifyContact = { contact, verified ->
                            viewModel.setContactVerified(contact, verified)
                        },
                        onSendTestSms = { contact ->
                            viewModel.sendVerificationTestAlert(contact) { success ->
                                android.widget.Toast.makeText(
                                    context,
                                    if (success) "Test SMS sent to ${contact.name}" else "Failed to send test SMS (check SMS permission/SIM)",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                    3 -> PresetMessagesScreen(
                        presetL1 = uiState.presetL1,
                        presetL2 = uiState.presetL2,
                        onPresetL1Change = { viewModel.updatePresetL1(it) },
                        onPresetL2Change = { viewModel.updatePresetL2(it) }
                    )
                    4 -> PinSetupScreen(
                        realPin = uiState.realPin,
                        realPinConfirm = uiState.realPinConfirm,
                        duressPin = uiState.duressPin,
                        duressPinConfirm = uiState.duressPinConfirm,
                        onRealPinChange = { viewModel.updateRealPin(it) },
                        onRealPinConfirmChange = { viewModel.updateRealPinConfirm(it) },
                        onDuressPinChange = { viewModel.updateDuressPin(it) },
                        onDuressPinConfirmChange = { viewModel.updateDuressPinConfirm(it) }
                    )
                    5 -> PermissionWizardScreen(
                        permissionManager = permissionManager,
                        onAllRequiredGranted = { viewModel.nextStep() }
                    )
                    6 -> BrandGuideScreen()
                    7 -> TriggerSelfTestScreen(
                        onTestPassed = { viewModel.clearError() }
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingTopBar(
    currentStep: Int,
    totalSteps: Int,
    onBackClicked: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (currentStep > 0) {
                IconButton(onClick = onBackClicked) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.btn_back)
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }

            Spacer(modifier = Modifier.weight(1f))

            // Step Progress Dots
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(totalSteps) { index ->
                    Box(
                        modifier = Modifier
                            .size(if (index == currentStep) 24.dp else 8.dp, 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == currentStep) {
                                    MaterialTheme.colorScheme.primary
                                } else if (index < currentStep) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.width(48.dp))
        }
    }
}

@Composable
private fun OnboardingBottomBar(
    currentStep: Int,
    totalSteps: Int,
    onNextClicked: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Button(
                onClick = onNextClicked,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text(
                    text = if (currentStep == totalSteps - 1) {
                        stringResource(R.string.btn_finish)
                    } else {
                        stringResource(R.string.btn_next)
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = if (currentStep == totalSteps - 1) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null
                )
            }
        }
    }
}
