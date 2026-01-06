package com.airoadtrip.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.airoadtrip.ui.screens.DiscoverScreen
import com.airoadtrip.ui.screens.OnboardingScreen
import com.airoadtrip.ui.screens.POIDetailScreen
import com.airoadtrip.ui.screens.ProfileScreen
import com.airoadtrip.ui.screens.TourScreen

sealed class Screen(val route: String) {
    object Onboarding : Screen("onboarding")
    object Discover : Screen("discover")
    object POIDetail : Screen("poi_detail/{poiId}") {
        fun createRoute(poiId: String) = "poi_detail/$poiId"
    }
    object Tour : Screen("tour")
    object Profile : Screen("profile")
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Screen.Onboarding.route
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
            DiscoverScreen(
                onPOIClick = { poiId ->
                    navController.navigate(Screen.POIDetail.createRoute(poiId))
                },
                onStartTour = {
                    navController.navigate(Screen.Tour.route)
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
            POIDetailScreen(
                poiId = poiId,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Tour.route) {
            TourScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.Profile.route) {
            ProfileScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
