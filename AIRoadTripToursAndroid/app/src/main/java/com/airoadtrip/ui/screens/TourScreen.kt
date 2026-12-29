package com.airoadtrip.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airoadtrip.domain.model.PlaybackState
import com.airoadtrip.ui.viewmodel.TourViewModel
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourScreen(
    onBack: () -> Unit,
    viewModel: TourViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showStopDialog by remember { mutableStateOf(false) }

    // Show stop confirmation dialog
    if (showStopDialog) {
        StopTourDialog(
            onConfirm = {
                viewModel.stopTour()
                onBack()
            },
            onDismiss = { showStopDialog = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(uiState.tourName ?: "Active Tour") },
                navigationIcon = {
                    IconButton(onClick = { showStopDialog = true }) {
                        Icon(Icons.Default.Close, contentDescription = "Stop Tour")
                    }
                },
                actions = {
                    // Tour info
                    Text(
                        text = "${uiState.currentSessionIndex + 1}/${uiState.sessions.size}",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(end = 16.dp)
                    )
                }
            )
        },
        bottomBar = {
            if (uiState.isTourActive) {
                TourControlsBottomBar(
                    uiState = uiState,
                    onPause = { viewModel.pauseTour() },
                    onResume = { viewModel.resumeTour() },
                    onSkip = { viewModel.skipNarration() },
                    onWantsMore = { viewModel.setUserWantsMore(it) }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Map
            Box(modifier = Modifier.weight(1f)) {
                TourMapView(
                    currentLocation = uiState.currentLocation,
                    sessions = uiState.sessions,
                    currentSessionIndex = uiState.currentSessionIndex
                )

                // Route deviation warning overlay
                uiState.routeAdherenceStatus?.let { status ->
                    when (status) {
                        is com.airoadtrip.data.manager.RouteAdherenceStatus.SignificantDeviation -> {
                            Card(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Off Route",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Text(
                                            text = String.format("%.2f miles from route", status.distanceFromRoute),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        if (status.shouldRecalculate) {
                                            TextButton(
                                                onClick = { viewModel.recalculateRoute() },
                                                modifier = Modifier.padding(top = 4.dp)
                                            ) {
                                                Text("Recalculate Route")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        is com.airoadtrip.data.manager.RouteAdherenceStatus.MinorDeviation -> {
                            // Show less intrusive warning for minor deviations
                            Card(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Slightly off route",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                        else -> { /* On route or unknown - no warning */ }
                    }
                }

                // Location error overlay
                if (uiState.locationError != null) {
                    Card(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Text(
                            text = uiState.locationError!!,
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Session info card
            uiState.currentSession?.let { session ->
                SessionInfoCard(
                    session = session,
                    speed = uiState.formattedSpeed(),
                    etaToNextPOI = uiState.etaToNextPOI,
                    trafficDelayMinutes = uiState.trafficDelayMinutes,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Tour complete
            if (uiState.isTourComplete) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Tour complete!",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${uiState.tourProgress.narratedPois} of ${uiState.tourProgress.totalPois} stops narrated. Saved to your tour history.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(
                            onClick = {
                                viewModel.stopTour()
                                onBack()
                            },
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            Text("Finish")
                        }
                    }
                }
            }

            // Narration card
            uiState.currentNarration?.let { narration ->
                NarrationCard(
                    narration = narration,
                    isPlaying = uiState.isPlaying,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun TourMapView(
    currentLocation: com.airoadtrip.core.models.Location?,
    sessions: List<com.airoadtrip.domain.model.NarrationSession>,
    currentSessionIndex: Int
) {
    val cameraPositionState = rememberCameraPositionState {
        currentLocation?.let {
            position = CameraPosition.fromLatLngZoom(
                LatLng(it.latitude, it.longitude),
                14f
            )
        }
    }

    // Update camera when location changes
    LaunchedEffect(currentLocation) {
        currentLocation?.let {
            cameraPositionState.position = CameraPosition.fromLatLngZoom(
                LatLng(it.latitude, it.longitude),
                14f
            )
        }
    }

    GoogleMap(
        modifier = Modifier.fillMaxSize(),
        cameraPositionState = cameraPositionState,
        properties = MapProperties(
            isMyLocationEnabled = currentLocation != null
        ),
        uiSettings = MapUiSettings(
            myLocationButtonEnabled = true,
            zoomControlsEnabled = false,
            compassEnabled = true
        )
    ) {
        // Add markers for each POI
        sessions.forEachIndexed { index, session ->
            val poiLocation = LatLng(
                session.poi.location.latitude,
                session.poi.location.longitude
            )

            // Determine marker color based on status
            val markerColor = when {
                index < currentSessionIndex -> BitmapDescriptorFactory.HUE_GREEN // Visited
                index == currentSessionIndex -> BitmapDescriptorFactory.HUE_BLUE // Current
                else -> BitmapDescriptorFactory.HUE_RED // Upcoming
            }

            Marker(
                state = MarkerState(position = poiLocation),
                title = session.poi.name,
                snippet = session.poi.category.displayName,
                icon = BitmapDescriptorFactory.defaultMarker(markerColor)
            )

            // Add proximity circle for current POI (500m radius)
            if (index == currentSessionIndex) {
                Circle(
                    center = poiLocation,
                    radius = 500.0, // 500 meters - teaser zone
                    fillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    strokeColor = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2f
                )

                // Inner circle for detailed narration (150m)
                Circle(
                    center = poiLocation,
                    radius = 150.0,
                    fillColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f),
                    strokeColor = MaterialTheme.colorScheme.secondary,
                    strokeWidth = 2f
                )
            }
        }

        // Draw route polyline if available
        // TODO: Add polyline rendering when route geometry is available
    }
}

@Composable
private fun SessionInfoCard(
    session: com.airoadtrip.domain.model.NarrationSession,
    speed: String,
    etaToNextPOI: Long?,
    trafficDelayMinutes: Int,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.padding(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = session.poi.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Distance",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = String.format("%.1f mi", session.distanceToPOI),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }

                Column {
                    Text(
                        text = "ETA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = etaToNextPOI?.let { formatETA(it) } ?: "-- min",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }

                Column {
                    Text(
                        text = "Speed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = speed,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }

            // Show traffic delay if present
            if (trafficDelayMinutes > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Traffic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "+$trafficDelayMinutes min delay due to traffic",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

/**
 * Formats ETA in seconds to human-readable string.
 */
private fun formatETA(etaSeconds: Long): String {
    val minutes = etaSeconds / 60
    return when {
        minutes < 1 -> "< 1 min"
        minutes < 60 -> "$minutes min"
        else -> {
            val hours = minutes / 60
            val remainingMinutes = minutes % 60
            "${hours}h ${remainingMinutes}m"
        }
    }
}

@Composable
private fun NarrationCard(
    narration: com.airoadtrip.domain.model.Narration,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Now Playing",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = narration.text,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun TourControlsBottomBar(
    uiState: com.airoadtrip.ui.viewmodel.TourUiState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkip: () -> Unit,
    onWantsMore: (Boolean) -> Unit
) {
    Surface(
        tonalElevation = 3.dp,
        shadowElevation = 8.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Progress indicator
            LinearProgressIndicator(
                progress = uiState.progressPercentage / 100f,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Pause/Resume button
                FilledIconButton(
                    onClick = { if (uiState.isPaused) onResume() else onPause() },
                    shape = CircleShape,
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = if (uiState.isPaused) "Resume" else "Pause"
                    )
                }

                // Skip button
                OutlinedIconButton(
                    onClick = onSkip,
                    shape = CircleShape,
                    modifier = Modifier.size(48.dp),
                    enabled = uiState.currentNarration != null
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Skip"
                    )
                }

                // Want more buttons while a teaser is playing (detail plays automatically
                // as the POI gets closer unless declined)
                if (uiState.currentNarration?.isTeaser == true) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onWantsMore(false) }) {
                            Text("No Thanks")
                        }
                        Button(onClick = { onWantsMore(true) }) {
                            Text("Tell Me More")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StopTourDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stop Tour?") },
        text = { Text("Stop the current tour? It will be saved to your tour history as not completed.") },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Stop Tour")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Continue Tour")
            }
        }
    )
}
