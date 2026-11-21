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
import com.safeguard.app.ui.home.HomeScreen
import com.safeguard.app.ui.home.HomeViewModel
import com.safeguard.app.ui.onboarding.OnboardingScreen
import com.safeguard.app.ui.onboarding.OnboardingViewModel
import com.safeguard.app.ui.onboarding.screens.BrandGuideScreen
import com.safeguard.app.ui.onboarding.screens.PermissionWizardScreen
import com.safeguard.app.ui.onboarding.screens.TriggerSelfTestScreen
import com.safeguard.app.ui.settings.SettingsScreen
import com.safeguard.app.ui.settings.SettingsViewModel

object Destinations {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val BRAND_GUIDE = "brand_guide"
    const val SELF_TEST = "self_test"
    const val PERMISSION_WIZARD = "permission_wizard"
}

@Composable
fun SafeGuardNavGraph(
    isOnboardingCompleted: Boolean,
    permissionManager: PermissionManager,
    navController: NavHostController = rememberNavController()
) {
    val startDestination = if (isOnboardingCompleted) Destinations.HOME else Destinations.ONBOARDING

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
                onNavigateToFixPermissions = { navController.navigate(Destinations.PERMISSION_WIZARD) }
            )
        }

        composable(Destinations.SETTINGS) {
            val viewModel: SettingsViewModel = hiltViewModel()
            SettingsScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToBrandGuide = { navController.navigate(Destinations.BRAND_GUIDE) },
                onNavigateToSelfTest = { navController.navigate(Destinations.SELF_TEST) }
            )
        }

        composable(Destinations.BRAND_GUIDE) {
            BrandGuideScreen()
        }

        composable(Destinations.SELF_TEST) {
            TriggerSelfTestScreen(
                onTestPassed = { /* feedback acknowledged */ }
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
