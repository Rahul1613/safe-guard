package com.safeguard.app.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.safeguard.app.data.local.security.PermissionManager
import com.safeguard.app.ui.alert.AlertCountdownScreen
import com.safeguard.app.ui.alert.AlertLogScreen
import com.safeguard.app.ui.alert.AlertViewModel
import com.safeguard.app.ui.alert.Level2EmergencyScreen
import com.safeguard.app.ui.alert.Level2EmergencyViewModel
import com.safeguard.app.ui.home.HomeScreen
import com.safeguard.app.ui.home.HomeViewModel
import com.safeguard.app.ui.nearby.NearbyHelpScreen
import com.safeguard.app.ui.nearby.NearbyHelpViewModel
import com.safeguard.app.ui.ocr.CabPlateOcrScreen
import com.safeguard.app.ui.ocr.CabPlateOcrViewModel
import com.safeguard.app.ui.onboarding.OnboardingScreen
import com.safeguard.app.ui.onboarding.OnboardingViewModel
import com.safeguard.app.ui.onboarding.screens.BrandGuideScreen
import com.safeguard.app.ui.onboarding.screens.PermissionWizardScreen
import com.safeguard.app.ui.onboarding.screens.TriggerSelfTestScreen
import com.safeguard.app.ui.testmode.EmergencyTestModeScreen
import com.safeguard.app.ui.testmode.EmergencyTestModeViewModel
import com.safeguard.app.ui.safewalk.SafeWalkScreen
import com.safeguard.app.ui.safewalk.SafeWalkViewModel
import com.safeguard.app.ui.settings.ManageContactsScreen
import com.safeguard.app.ui.settings.SettingsScreen
import com.safeguard.app.ui.settings.SettingsViewModel

object Destinations {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val BRAND_GUIDE = "brand_guide"
    const val SELF_TEST = "self_test"
    const val PERMISSION_WIZARD = "permission_wizard"
    const val COUNTDOWN = "countdown"
    const val ALERT_LOGS = "alert_logs"
    const val LEVEL_2_EMERGENCY = "level_2_emergency"
    const val SAFE_WALK = "safe_walk"
    const val NEARBY_HELP = "nearby_help"
    const val CAB_PLATE_OCR = "cab_plate_ocr"
    const val MANAGE_CONTACTS = "manage_contacts"
}

@Composable
fun SafeGuardNavGraph(
    isOnboardingCompleted: Boolean,
    permissionManager: PermissionManager,
    initialRoute: String? = null,
    navController: NavHostController = rememberNavController()
) {
    val startDestination = if (isOnboardingCompleted) Destinations.HOME else Destinations.ONBOARDING

    androidx.compose.runtime.LaunchedEffect(initialRoute) {
        if (!initialRoute.isNullOrBlank() && initialRoute != startDestination) {
            navController.navigate(initialRoute) {
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = Modifier.fillMaxSize()
    ) {
        composable(Destinations.ONBOARDING) {
            val viewModel: OnboardingViewModel = hiltViewModel()
            OnboardingScreen(
                viewModel = viewModel,
                permissionManager = permissionManager,
                onOnboardingFinished = {
                    navController.navigate(Destinations.HOME) {
                        popUpTo(Destinations.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }

        composable(Destinations.HOME) {
            val viewModel: HomeViewModel = hiltViewModel()
            HomeScreen(
                viewModel = viewModel,
                onNavigateToSettings = { navController.navigate(Destinations.SETTINGS) },
                onNavigateToFixPermissions = { navController.navigate(Destinations.PERMISSION_WIZARD) },
                onNavigateToCountdown = { navController.navigate(Destinations.COUNTDOWN) },
                onNavigateToAlertLogs = { navController.navigate(Destinations.ALERT_LOGS) },
                onNavigateToLevel2Emergency = { navController.navigate(Destinations.LEVEL_2_EMERGENCY) },
                onNavigateToSafeWalk = { navController.navigate(Destinations.SAFE_WALK) },
                onNavigateToNearbyHelp = { navController.navigate(Destinations.NEARBY_HELP) },
                onNavigateToCabPlateOcr = { navController.navigate(Destinations.CAB_PLATE_OCR) },
                onNavigateToSelfTest = { navController.navigate(Destinations.SELF_TEST) }
            )
        }

        composable(Destinations.COUNTDOWN) {
            val viewModel: AlertViewModel = hiltViewModel()
            AlertCountdownScreen(
                viewModel = viewModel,
                onDismiss = {
                    navController.popBackStack()
                }
            )
        }

        composable(Destinations.LEVEL_2_EMERGENCY) {
            val viewModel: Level2EmergencyViewModel = hiltViewModel()
            Level2EmergencyScreen(
                viewModel = viewModel,
                onAlertCancelled = {
                    navController.navigate(Destinations.HOME) {
                        popUpTo(Destinations.HOME) { inclusive = true }
                    }
                }
            )
        }

        composable(Destinations.SAFE_WALK) {
            val viewModel: SafeWalkViewModel = hiltViewModel()
            SafeWalkScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onEscalatedToLevel2 = {
                    navController.navigate(Destinations.LEVEL_2_EMERGENCY) {
                        popUpTo(Destinations.HOME)
                    }
                }
            )
        }

        composable(Destinations.NEARBY_HELP) {
            val viewModel: NearbyHelpViewModel = hiltViewModel()
            NearbyHelpScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Destinations.CAB_PLATE_OCR) {
            val viewModel: CabPlateOcrViewModel = hiltViewModel()
            CabPlateOcrScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Destinations.ALERT_LOGS) {
            val viewModel: AlertViewModel = hiltViewModel()
            AlertLogScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Destinations.SETTINGS) {
            val viewModel: SettingsViewModel = hiltViewModel()
            SettingsScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToContacts = { navController.navigate(Destinations.MANAGE_CONTACTS) },
                onNavigateToBrandGuide = { navController.navigate(Destinations.BRAND_GUIDE) },
                onNavigateToSelfTest = { navController.navigate(Destinations.SELF_TEST) }
            )
        }

        composable(Destinations.MANAGE_CONTACTS) {
            val viewModel: SettingsViewModel = hiltViewModel()
            ManageContactsScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Destinations.BRAND_GUIDE) {
            BrandGuideScreen()
        }

        composable(Destinations.SELF_TEST) {
            val viewModel: EmergencyTestModeViewModel = hiltViewModel()
            EmergencyTestModeScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Destinations.PERMISSION_WIZARD) {
            PermissionWizardScreen(
                permissionManager = permissionManager,
                onAllRequiredGranted = { navController.popBackStack() }
            )
        }
    }
}
