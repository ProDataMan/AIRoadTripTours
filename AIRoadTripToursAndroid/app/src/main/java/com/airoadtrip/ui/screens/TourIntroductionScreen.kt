package com.airoadtrip.ui.screens

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.domain.model.POIIntroNarration
import com.airoadtrip.ui.components.ErrorState
import com.airoadtrip.ui.components.LoadingState
import com.airoadtrip.ui.viewmodel.TourIntroductionViewModel
import com.airoadtrip.util.NavigationUtils
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tour Introduction Screen.
 *
 * Displays an animated preview of the tour with:
 * - Map showing all POIs
 * - Camera animations zooming into each POI
 * - Yellow circle highlight on active POI
 * - Narration for each location
 */
@Composable
fun TourIntroductionScreen(
    tour: com.airoadtrip.core.models.Tour,
    currentLocation: Location,
    onComplete: () -> Unit,
    onCancel: () -> Unit,
    viewModel: TourIntroductionViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    // Initialize introduction on first composition
    LaunchedEffect(tour) {
        viewModel.initializeIntroduction(tour)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            uiState.isLoading -> {
                LoadingState(message = "Generating AI narrations for ${tour.pois.size} stops...\nThis may take a moment.")
            }

            uiState.error != null -> {
                ErrorState(
                    error = uiState.error!!,
                    onRetry = { viewModel.initializeIntroduction(tour) }
                )
            }

            uiState.introduction != null -> {
                TourIntroductionContent(
                    pois = tour.pois,
                    currentLocation = currentLocation,
                    currentStep = uiState.currentStep,
                    activeNarration = uiState.activeNarration,
                    closingNarration = uiState.introduction!!.closingNarration,
                    aiFailureCount = uiState.introduction!!.aiFailureCount,
                    totalNarrations = tour.pois.size + 1,
                    onComplete = onComplete,
                    onCancel = onCancel,
                    onStepComplete = { viewModel.nextStep() }
                )
            }
        }
    }
}

/**
 * Main content with map and animations.
 */
@Composable
private fun TourIntroductionContent(
    pois: List<POI>,
    currentLocation: Location,
    currentStep: Int,
    activeNarration: POIIntroNarration?,
    closingNarration: String?,
    aiFailureCount: Int,
    totalNarrations: Int,
    onComplete: () -> Unit,
    onCancel: () -> Unit,
    onStepComplete: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    // Track if introduction is complete and show navigation button
    var showNavigationButton by remember { mutableStateOf(false) }

    // Calculate initial camera position to fit all POIs
    val initialBounds = remember(pois, currentLocation) {
        calculateBoundsForPOIs(pois, currentLocation)
    }

    val cameraPositionState = rememberCameraPositionState {
        // Initialize camera centered on current location with reasonable zoom
        position = CameraPosition(
            LatLng(currentLocation.latitude, currentLocation.longitude),
            10f, 0f, 0f
        )
    }

    // Handle step transitions with camera animations
    // Audio completion handled by ViewModel which calls nextStep()
    LaunchedEffect(currentStep) {
        when {
            currentStep == 0 -> {
                // Welcome step - show all POIs
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngBounds(initialBounds, 100),
                    durationMs = 2000
                )
                // Audio playing, ViewModel will call nextStep when complete
            }

            currentStep <= pois.size -> {
                val poiIndex = currentStep - 1
                val poi = pois[poiIndex]
                val poiLatLng = LatLng(poi.location.latitude, poi.location.longitude)

                // If not the first POI, zoom out to overview first
                if (currentStep > 1) {
                    cameraPositionState.animate(
                        CameraUpdateFactory.newLatLngBounds(initialBounds, 100),
                        durationMs = 1000
                    )
                    delay(800) // Brief pause at overview to see all POIs
                }

                // Zoom into this POI
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngZoom(poiLatLng, 15f),
                    durationMs = 1500
                )

                // Audio will play now, ViewModel calls nextStep when complete
            }

            currentStep == pois.size + 1 -> {
                // Closing narration - zoom back to full view
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngBounds(initialBounds, 100),
                    durationMs = 2000
                )
                // Audio playing, ViewModel will call nextStep when complete
            }

            else -> {
                // All steps complete - show navigation button
                showNavigationButton = true
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Google Map
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            uiSettings = MapUiSettings(
                zoomControlsEnabled = false,
                compassEnabled = false,
                myLocationButtonEnabled = false
            )
        ) {
            // Current location marker
            Marker(
                state = MarkerState(
                    position = LatLng(currentLocation.latitude, currentLocation.longitude)
                ),
                title = "Your Location",
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
            )

            // POI markers
            pois.forEachIndexed { index, poi ->
                val isActive = (currentStep - 1) == index && currentStep > 0

                Marker(
                    state = MarkerState(
                        position = LatLng(poi.location.latitude, poi.location.longitude)
                    ),
                    title = poi.name,
                    snippet = "Stop ${index + 1}",
                    icon = if (isActive) {
                        BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_YELLOW)
                    } else {
                        BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)
                    }
                )

                // Yellow circle highlight for active POI
                if (isActive) {
                    Circle(
                        center = LatLng(poi.location.latitude, poi.location.longitude),
                        radius = 200.0, // meters
                        strokeColor = Color.Yellow,
                        strokeWidth = 8f,
                        fillColor = Color.Yellow.copy(alpha = 0.2f)
                    )
                }
            }
        }

        // Top overlay with step indicator and cancel button
        TopOverlay(
            currentStep = currentStep,
            totalSteps = pois.size + 2, // +1 for welcome, +1 for closing
            onCancel = onCancel
        )

        // AI service warning banner
        if (aiFailureCount > 0) {
            AIServiceWarningBanner(
                failureCount = aiFailureCount,
                totalNarrations = totalNarrations
            )
        }

        // Bottom overlay with narration text
        BottomNarrationOverlay(
            narrationText = when {
                currentStep == 0 -> "Welcome! Let me show you the highlights of this tour."
                currentStep == pois.size + 1 -> closingNarration ?: ""
                activeNarration != null -> activeNarration.narration
                else -> ""
            },
            poiName = when {
                currentStep == 0 -> null
                currentStep == pois.size + 1 -> "Ready to Start?"
                else -> activeNarration?.poi?.name
            },
            showNavigationButton = showNavigationButton,
            onNavigate = {
                // Navigate to first POI
                pois.firstOrNull()?.let { firstPOI ->
                    NavigationUtils.navigateToPOI(context, firstPOI)
                    onComplete()
                }
            }
        )
    }
}

/**
 * Top overlay with progress and cancel button.
 */
@Composable
private fun BoxScope.TopOverlay(
    currentStep: Int,
    totalSteps: Int,
    onCancel: () -> Unit
) {
    Row(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Progress indicator
        Column {
            Text(
                text = "Tour Preview",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Stop $currentStep of $totalSteps",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.8f)
            )
        }

        // Cancel button
        IconButton(onClick = onCancel) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Cancel",
                tint = Color.White
            )
        }
    }
}

/**
 * Bottom overlay with narration text.
 */
@Composable
private fun BoxScope.BottomNarrationOverlay(
    narrationText: String,
    poiName: String?,
    showNavigationButton: Boolean = false,
    onNavigate: () -> Unit = {}
) {
    Surface(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (poiName != null) {
                Text(
                    text = poiName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = narrationText,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Start,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Show navigation button when introduction is complete
            if (showNavigationButton) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onNavigate,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Navigation,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Navigate to First Stop")
                }
            }
        }
    }
}

/**
 * AI service warning banner shown when AI narrations fail.
 */
@Composable
private fun BoxScope.AIServiceWarningBanner(
    failureCount: Int,
    totalNarrations: Int
) {
    Surface(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .padding(top = 80.dp, start = 16.dp, end = 16.dp),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "⚠️ AI Service Unavailable",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "$failureCount of $totalNarrations narrations using fallback text",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

/**
 * Calculates map bounds to fit all POIs and current location.
 */
private fun calculateBoundsForPOIs(pois: List<POI>, currentLocation: Location): LatLngBounds {
    val builder = LatLngBounds.Builder()

    // Add current location
    builder.include(LatLng(currentLocation.latitude, currentLocation.longitude))

    // Add all POIs
    pois.forEach { poi ->
        builder.include(LatLng(poi.location.latitude, poi.location.longitude))
    }

    return builder.build()
}
