package com.airoadtrip.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.airoadtrip.domain.preferences.PreferencesManager
import com.airoadtrip.ui.screens.*
import com.airoadtrip.ui.viewmodel.DiscoverViewModel

sealed class Screen(val route: String) {
    object Onboarding : Screen("onboarding")
    object Discover : Screen("discover")
    object POIDetail : Screen("poi_detail/{poiId}") {
        fun createRoute(poiId: String) = "poi_detail/$poiId"
    }
    object TourDetails : Screen("tour_details/{tourId}") {
        fun createRoute(tourId: String) = "tour_details/$tourId"
    }
    object TourIntroduction : Screen("tour_introduction")
    object Tour : Screen("tour")
    object Profile : Screen("profile")
    object Settings : Screen("settings")
    object TourHistory : Screen("tour_history")
    object AIServiceDiagnostics : Screen("ai_service_diagnostics")
}

@Composable
fun AppNavigation(
    preferencesManager: PreferencesManager
) {
    val navController = rememberNavController()
    val preferences by preferencesManager.userPreferencesFlow.collectAsState(
        initial = PreferencesManager.UserPreferences()
    )

    // Determine start destination based on onboarding status
    val startDestination = if (preferences.hasCompletedOnboarding) {
        Screen.Discover.route
    } else {
        Screen.Onboarding.route
    }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Screen.Onboarding.route) {
            OnboardingScreen(
                onComplete = {
                    navController.navigate(Screen.Discover.route) {
                        popUpTo(Screen.Onboarding.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Discover.route) {
            // Get shared ViewModel scoped to navigation graph
            val discoverViewModel: DiscoverViewModel = hiltViewModel()

            DiscoverScreen(
                onPOIClick = { poiId ->
                    navController.navigate(Screen.POIDetail.createRoute(poiId))
                },
                onStartTour = {
                    // Navigate to introduction screen instead of directly to tour
                    navController.navigate(Screen.TourIntroduction.route)
                },
                onNavigateToTourDetails = { tourId ->
                    navController.navigate(Screen.TourDetails.createRoute(tourId))
                },
                onProfileClick = {
                    navController.navigate(Screen.Profile.route)
                }
            )
        }

        composable(
            route = Screen.POIDetail.route,
            arguments = listOf(
                navArgument("poiId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val poiId = backStackEntry.arguments?.getString("poiId") ?: return@composable

            // Get the DiscoverViewModel from the parent entry so POIs can be added to selection
            val parentEntry = remember(navController) {
                navController.getBackStackEntry(Screen.Discover.route)
            }
            val discoverViewModel: DiscoverViewModel = hiltViewModel(parentEntry)

            POIDetailScreen(
                poiId = poiId,
                onBack = { navController.popBackStack() },
                discoverViewModel = discoverViewModel
            )
        }

        composable(
            route = Screen.TourDetails.route,
            arguments = listOf(
                navArgument("tourId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val tourId = backStackEntry.arguments?.getString("tourId") ?: return@composable

            // Get the DiscoverViewModel from the parent entry to start tours
            val parentEntry = remember(navController) {
                navController.getBackStackEntry(Screen.Discover.route)
            }
            val discoverViewModel: DiscoverViewModel = hiltViewModel(parentEntry)

            TourDetailsScreen(
                tourId = tourId,
                onNavigateBack = { navController.popBackStack() },
                onStartTour = {
                    // Load the tour and start it
                    // The tour should already be in the repository
                    // We need to set it as tourToStart and navigate to introduction
                    discoverViewModel.loadAndStartTour(tourId)
                    navController.navigate(Screen.TourIntroduction.route)
                }
            )
        }

        composable(Screen.TourIntroduction.route) {
            // Get the same ViewModel instance from the parent entry
            val parentEntry = remember(navController) {
                navController.getBackStackEntry(Screen.Discover.route)
            }
            val discoverViewModel: DiscoverViewModel = hiltViewModel(parentEntry)
            val uiState by discoverViewModel.uiState.collectAsState()

            // Ensure we have a tour to start
            val tourToStart = uiState.tourToStart
            val currentLocation = uiState.currentLocation

            if (tourToStart == null || currentLocation == null) {
                // Navigate back if no tour to start or no location
                LaunchedEffect(Unit) {
                    navController.popBackStack()
                }
                return@composable
            }

            TourIntroductionScreen(
                tour = tourToStart,
                currentLocation = currentLocation,
                onComplete = {
                    // Set tour as active before navigating
                    discoverViewModel.setActiveTourAndNavigate(tourToStart)

                    // Clear the tour to start from DiscoverViewModel
                    discoverViewModel.clearTourToStart()

                    // Navigate to actual tour screen
                    navController.navigate(Screen.Tour.route) {
                        popUpTo(Screen.TourIntroduction.route) { inclusive = true }
                    }
                },
                onCancel = {
                    // Clear the tour to start from DiscoverViewModel
                    discoverViewModel.clearTourToStart()

                    navController.popBackStack()
                }
            )
        }

        composable(Screen.Tour.route) {
            TourScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Profile.route) {
            ProfileScreen(
                onBack = { navController.popBackStack() },
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route)
                },
                onNavigateToTourHistory = {
                    navController.navigate(Screen.TourHistory.route)
                }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToDiagnostics = {
                    navController.navigate(Screen.AIServiceDiagnostics.route)
                }
            )
        }

        composable(Screen.AIServiceDiagnostics.route) {
            AIServiceDiagnosticsScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.TourHistory.route) {
            // Get the DiscoverViewModel from the parent entry to start tours
            val discoverEntry = remember(navController) {
                navController.getBackStackEntry(Screen.Discover.route)
            }
            val discoverViewModel: DiscoverViewModel = hiltViewModel(discoverEntry)

            TourHistoryScreen(
                onNavigateBack = { navController.popBackStack() },
                onReplayTour = { tour ->
                    // Start the tour through DiscoverViewModel
                    discoverViewModel.startTour(tour)
                    // Navigate directly to tour introduction without popping
                    navController.navigate(Screen.TourIntroduction.route)
                }
            )
        }
    }
}
