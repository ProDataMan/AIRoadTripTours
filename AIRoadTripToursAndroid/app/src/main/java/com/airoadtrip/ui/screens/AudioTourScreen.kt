package com.airoadtrip.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airoadtrip.domain.model.AudioNarrationSession
import com.airoadtrip.domain.model.PlaybackState
import com.airoadtrip.ui.viewmodels.AudioTourViewModel
import kotlin.math.roundToInt

/**
 * Audio Tour Screen - Displays audio tour playback controls and session management.
 *
 * Features:
 * - Current session display with progress
 * - Playback controls (play/pause, stop, skip)
 * - Session list with completion status
 * - Playback speed control
 * - Empty state when no tour is active
 */
@Composable
fun AudioTourScreen(
    tourId: String? = null,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: AudioTourViewModel = hiltViewModel()
) {
    LaunchedEffect(tourId) {
        tourId?.let { viewModel.loadTour(it) }
    }

    val tourState by viewModel.tourState.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val currentSession by viewModel.currentSession.collectAsStateWithLifecycle()
    val completionPercentage by viewModel.completionPercentage.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val isPaused by viewModel.isPaused.collectAsStateWithLifecycle()
    val isTourReady by viewModel.isTourReady.collectAsStateWithLifecycle()
    val hasNextSession by viewModel.hasNextSession.collectAsStateWithLifecycle()
    val hasPreviousSession by viewModel.hasPreviousSession.collectAsStateWithLifecycle()
    val playbackSpeed by viewModel.playbackSpeed.collectAsStateWithLifecycle()
    val showSpeedDialog by viewModel.showSpeedDialog.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            AudioTourTopBar(
                onBack = onBack,
                onSpeedClick = { viewModel.showSpeedDialog() }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (isTourReady) {
                AudioTourContent(
                    tourState = tourState,
                    currentSession = currentSession,
                    completionPercentage = completionPercentage,
                    isPlaying = isPlaying,
                    isPaused = isPaused,
                    hasNextSession = hasNextSession,
                    hasPreviousSession = hasPreviousSession,
                    playbackSpeed = playbackSpeed,
                    onPlayPause = { viewModel.togglePlayPause() },
                    onStop = { viewModel.stop() },
                    onSkipNext = { viewModel.skipToNext() },
                    onSkipPrevious = { viewModel.skipToPrevious() },
                    onSessionClick = { index -> viewModel.jumpToSession(index) }
                )
            } else {
                EmptyTourState(
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Error snackbar
            error?.let { errorMessage ->
                Snackbar(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                    action = {
                        TextButton(onClick = { viewModel.clearError() }) {
                            Text("Dismiss")
                        }
                    }
                ) {
                    Text(errorMessage)
                }
            }

            // Loading overlay
            if (isLoading) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }

    // Speed control dialog
    if (showSpeedDialog) {
        PlaybackSpeedDialog(
            currentSpeed = playbackSpeed,
            onSpeedSelected = { speed ->
                viewModel.setPlaybackSpeed(speed)
                viewModel.hideSpeedDialog()
            },
            onDismiss = { viewModel.hideSpeedDialog() }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudioTourTopBar(
    onBack: () -> Unit,
    onSpeedClick: () -> Unit
) {
    TopAppBar(
        title = { Text("Audio Tour") },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
        },
        actions = {
            IconButton(onClick = onSpeedClick) {
                Icon(
                    imageVector = Icons.Default.Speed,
                    contentDescription = "Playback Speed"
                )
            }
        }
    )
}

@Composable
private fun AudioTourContent(
    tourState: com.airoadtrip.domain.model.AudioTourState,
    currentSession: AudioNarrationSession?,
    completionPercentage: Int,
    isPlaying: Boolean,
    isPaused: Boolean,
    hasNextSession: Boolean,
    hasPreviousSession: Boolean,
    playbackSpeed: Float,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSessionClick: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Current session card
        CurrentSessionCard(
            session = currentSession,
            currentIndex = tourState.currentSessionIndex,
            totalSessions = tourState.sessions.size,
            completionPercentage = completionPercentage,
            playbackState = tourState.playbackState,
            modifier = Modifier.fillMaxWidth()
        )

        // Playback controls
        PlaybackControls(
            isPlaying = isPlaying,
            isPaused = isPaused,
            hasNextSession = hasNextSession,
            hasPreviousSession = hasPreviousSession,
            playbackSpeed = playbackSpeed,
            onPlayPause = onPlayPause,
            onStop = onStop,
            onSkipNext = onSkipNext,
            onSkipPrevious = onSkipPrevious,
            modifier = Modifier.fillMaxWidth()
        )

        // Session list
        SessionList(
            sessions = tourState.sessions,
            currentSessionIndex = tourState.currentSessionIndex,
            onSessionClick = onSessionClick,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CurrentSessionCard(
    session: AudioNarrationSession?,
    currentIndex: Int,
    totalSessions: Int,
    completionPercentage: Int,
    playbackState: PlaybackState,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Session counter
            Text(
                text = "Stop ${currentIndex + 1} of $totalSessions",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            // Session title
            session?.let {
                Text(
                    text = it.title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // POI name
                Text(
                    text = it.poiName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Progress bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(
                    progress = completionPercentage / 100f,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$completionPercentage%",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Text(
                        text = playbackState.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = when (playbackState) {
                            PlaybackState.PLAYING -> MaterialTheme.colorScheme.primary
                            PlaybackState.PAUSED -> MaterialTheme.colorScheme.secondary
                            PlaybackState.ERROR -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            // Duration info
            session?.let {
                if (it.durationSeconds > 0) {
                    val minutes = it.durationSeconds / 60
                    val seconds = it.durationSeconds % 60
                    Text(
                        text = "Duration: ${minutes}m ${seconds}s",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybackControls(
    isPlaying: Boolean,
    isPaused: Boolean,
    hasNextSession: Boolean,
    hasPreviousSession: Boolean,
    playbackSpeed: Float,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Skip Previous
            IconButton(
                onClick = onSkipPrevious,
                enabled = hasPreviousSession
            ) {
                Icon(
                    imageVector = Icons.Default.SkipPrevious,
                    contentDescription = "Skip Previous",
                    modifier = Modifier.size(32.dp)
                )
            }

            // Stop
            IconButton(
                onClick = onStop,
                enabled = isPlaying || isPaused
            ) {
                Icon(
                    imageVector = Icons.Default.Stop,
                    contentDescription = "Stop",
                    modifier = Modifier.size(32.dp)
                )
            }

            // Play/Pause (larger, emphasized)
            FilledIconButton(
                onClick = onPlayPause,
                modifier = Modifier.size(64.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(40.dp)
                )
            }

            // Skip Next
            IconButton(
                onClick = onSkipNext,
                enabled = hasNextSession
            ) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Skip Next",
                    modifier = Modifier.size(32.dp)
                )
            }

            // Speed indicator
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "${playbackSpeed}x",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun SessionList(
    sessions: List<AudioNarrationSession>,
    currentSessionIndex: Int,
    onSessionClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    LaunchedEffect(currentSessionIndex) {
        listState.animateScrollToItem(currentSessionIndex)
    }

    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Tour Sessions",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(sessions) { index, session ->
                    SessionListItem(
                        session = session,
                        index = index,
                        isCurrentSession = index == currentSessionIndex,
                        onClick = { onSessionClick(index) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionListItem(
    session: AudioNarrationSession,
    index: Int,
    isCurrentSession: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrentSession) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = if (isCurrentSession) {
            CardDefaults.outlinedCardBorder().copy(
                width = 2.dp,
                brush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary)
            )
        } else {
            CardDefaults.outlinedCardBorder()
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Session number
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (session.hasBeenPlayed) {
                    MaterialTheme.colorScheme.primary
                } else if (isCurrentSession) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (session.hasBeenPlayed || isCurrentSession) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            // Session info
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = session.poiName,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (session.durationSeconds > 0) {
                    val minutes = session.durationSeconds / 60
                    val seconds = session.durationSeconds % 60
                    Text(
                        text = "${minutes}m ${seconds}s",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Location info if nearby
                if (session.isNearby) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "Nearby",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        session.distanceMeters?.let { distance ->
                            Text(
                                text = if (distance < 1000) {
                                    "${distance.roundToInt()}m away"
                                } else {
                                    "${"%.1f".format(distance / 1000)}km away"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Status icon
            if (session.hasBeenPlayed) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Completed",
                    tint = MaterialTheme.colorScheme.primary
                )
            } else if (isCurrentSession) {
                Icon(
                    imageVector = Icons.Default.PlayCircle,
                    contentDescription = "Playing",
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun EmptyTourState(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = Icons.Default.AudioFile,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        )

        Text(
            text = "No Tour Active",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Open a saved tour and tap Listen Now to hear every stop's narration without driving.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PlaybackSpeedDialog(
    currentSpeed: Float,
    onSpeedSelected: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val speedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Playback Speed") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                speedOptions.forEach { speed ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { onSpeedSelected(speed) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${speed}x",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                if (speed == currentSpeed) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
