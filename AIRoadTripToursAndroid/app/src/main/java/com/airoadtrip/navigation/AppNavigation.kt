package com.airoadtrip.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.airoadtrip.domain.preferences.PreferencesManager
import com.airoadtrip.ui.screens.*
import com.airoadtrip.ui.viewmodel.DiscoverViewModel
import kotlinx.coroutines.launch

sealed class Screen(val route: String) {
    object Onboarding : Screen("onboarding")
    object Discover : Screen("discover")
    object NavigationDestination : Screen("navigation_destination")
    object POIDetail : Screen("poi_detail/{poiId}") {
        fun createRoute(poiId: String) = "poi_detail/$poiId"
    }
    object TourDetails : Screen("tour_details/{tourId}") {
        fun createRoute(tourId: String) = "tour_details/$tourId"
    }
    object TourIntroduction : Screen("tour_introduction")
    object Tour : Screen("tour")
    object AudioTour : Screen("audio_tour/{tourId}") {
        fun createRoute(tourId: String) = "audio_tour/$tourId"
    }
    object VehicleManager : Screen("vehicles")
    object OfflineDownloads : Screen("offline_downloads")
    object Profile : Screen("profile")
    object Settings : Screen("settings")
    object TourHistory : Screen("tour_history")
    object AIServiceDiagnostics : Screen("ai_service_diagnostics")
    object EditInterests : Screen("edit_interests")
    object AdminAnalytics : Screen("admin_analytics")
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
                },
                onNavigateToRouteTour = {
                    navController.navigate(Screen.NavigationDestination.route)
                }
            )
        }

        composable(Screen.NavigationDestination.route) {
            // Get the DiscoverViewModel from the parent entry to create tours
            val parentEntry = remember(navController) {
                navController.getBackStackEntry(Screen.Discover.route)
            }
            val discoverViewModel: DiscoverViewModel = hiltViewModel(parentEntry)
            val discoverUiState by discoverViewModel.uiState.collectAsState()

            NavigationDestinationScreen(
                onNavigateBack = { navController.popBackStack() },
                onTourCreated = { pois ->
                    // Add POIs to selection - toggle each one to select them
                    pois.forEach { poi ->
                        if (!discoverUiState.isPOISelected(poi)) {
                            discoverViewModel.togglePOISelection(poi)
                        }
                    }
                    // Navigate to tour introduction
                    navController.navigate(Screen.TourIntroduction.route) {
                        popUpTo(Screen.NavigationDestination.route) { inclusive = true }
                    }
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
                },
                onListenNow = {
                    navController.navigate(Screen.AudioTour.createRoute(tourId))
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

        composable(
            route = Screen.AudioTour.route,
            arguments = listOf(
                navArgument("tourId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            AudioTourScreen(
                tourId = backStackEntry.arguments?.getString("tourId"),
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.VehicleManager.route) {
            VehicleManagerScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.OfflineDownloads.route) {
            val viewModel: com.airoadtrip.ui.viewmodels.OfflineDownloadsViewModel = hiltViewModel()
            val tours by viewModel.tours.collectAsState()
            val isNetworkAvailable by viewModel.isNetworkAvailable.collectAsState()

            OfflineDownloadsScreen(
                activeDownloads = viewModel.activeDownloads,
                availableTours = tours,
                isNetworkAvailable = isNetworkAvailable,
                onDownloadTour = { tour -> viewModel.download(tour) },
                onCancelDownload = { tourId -> viewModel.cancel(tourId) },
                onDeletePackage = { tourId -> viewModel.delete(tourId) },
                onNavigateBack = { navController.popBackStack() }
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
                },
                onNavigateToEditInterests = {
                    navController.navigate(Screen.EditInterests.route)
                },
                onNavigateToAdminAnalytics = {
                    navController.navigate(Screen.AdminAnalytics.route)
                },
                onNavigateToVehicles = {
                    navController.navigate(Screen.VehicleManager.route)
                },
                onNavigateToOfflineDownloads = {
                    navController.navigate(Screen.OfflineDownloads.route)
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

        composable(Screen.EditInterests.route) {
            EditInterestsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.AdminAnalytics.route) {
            val viewModel: com.airoadtrip.ui.viewmodel.AdminViewModel = hiltViewModel()
            val narrations by viewModel.allNarrations.collectAsState()
            val totalCost by viewModel.totalCost.collectAsState()
            val averageCost by viewModel.averageCost.collectAsState()
            val costByModel by viewModel.costByModel.collectAsState()
            val mostExpensive by viewModel.mostExpensiveNarrations.collectAsState()
            val isLoading by viewModel.isLoading.collectAsState()

            // Places API costs
            val totalPlacesCost by viewModel.totalPlacesCost.collectAsState()
            val placesSearchCost by viewModel.placesSearchCost.collectAsState()
            val placesDetailsCost by viewModel.placesDetailsCost.collectAsState()
            val placesPhotosCost by viewModel.placesPhotosCost.collectAsState()

            // Navigation costs
            val totalNavigationCost by viewModel.totalNavigationCost.collectAsState()
            val directionsCost by viewModel.directionsCost.collectAsState()
            val distanceMatrixCost by viewModel.distanceMatrixCost.collectAsState()
            val geocodingCost by viewModel.geocodingCost.collectAsState()
            val mapLoadsCost by viewModel.mapLoadsCost.collectAsState()

            // Grand total
            val grandTotalCost by viewModel.grandTotalCost.collectAsState()

            // Date range
            val startDate by viewModel.startDate.collectAsState()
            val endDate by viewModel.endDate.collectAsState()

            // Cost monitoring
            val costAlerts by viewModel.costAlerts.collectAsState()

            // Ledger breakdowns
            val usageReport by viewModel.usageReport.collectAsState()

            // File sharing
            val context = androidx.compose.ui.platform.LocalContext.current
            val scope = rememberCoroutineScope()

            AdminCostAnalyticsScreen(
                narrations = narrations,
                totalCost = totalCost,
                averageCost = averageCost,
                costByModel = costByModel,
                mostExpensiveNarrations = mostExpensive,
                isLoading = isLoading,
                totalPlacesCost = totalPlacesCost,
                placesSearchCost = placesSearchCost,
                placesDetailsCost = placesDetailsCost,
                placesPhotosCost = placesPhotosCost,
                totalNavigationCost = totalNavigationCost,
                directionsCost = directionsCost,
                distanceMatrixCost = distanceMatrixCost,
                geocodingCost = geocodingCost,
                mapLoadsCost = mapLoadsCost,
                grandTotalCost = grandTotalCost,
                startDate = startDate,
                endDate = endDate,
                costAlerts = costAlerts,
                onDateRangeSelected = { start, end -> viewModel.setDateRange(start, end) },
                onClearDateRange = { viewModel.clearDateRange() },
                onDismissAlert = { alertId -> viewModel.dismissAlert(alertId) },
                onExportReport = {
                    scope.launch {
                        val outputDir = context.getExternalFilesDir(null) ?: context.filesDir
                        val exportedFile = viewModel.exportCostReport(outputDir)
                        exportedFile?.let { file ->
                            // Share the CSV file using Android Intent
                            val uri = androidx.core.content.FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file
                            )
                            val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(android.content.Intent.createChooser(shareIntent, "Export Cost Report"))
                        }
                    }
                },
                usageReport = usageReport,
                onNavigateBack = { navController.popBackStack() },
                onRefresh = { viewModel.loadAllAnalytics() }
            )
        }
    }
}
