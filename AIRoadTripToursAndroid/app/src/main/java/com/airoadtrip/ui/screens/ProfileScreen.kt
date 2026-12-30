package com.airoadtrip.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.airoadtrip.ui.viewmodels.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToTourHistory: () -> Unit,
    onNavigateToEditInterests: () -> Unit,
    onNavigateToAdminAnalytics: () -> Unit = {},
    onNavigateToVehicles: () -> Unit = {},
    onNavigateToOfflineDownloads: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val preferences by viewModel.userPreferences.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                modifier = Modifier.size(80.dp),
                tint = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = preferences.userName ?: "Guest",
                style = MaterialTheme.typography.headlineMedium
            )

            // Token Balance Display
            userProfile?.let { profile ->
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    modifier = Modifier.padding(horizontal = 32.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Token Balance: ${profile.tokenBalance}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                        )
                    }
                }
            }

            if (preferences.userInterests.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = preferences.userInterests.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            ProfileMenuItem(
                icon = Icons.Default.Star,
                title = "Interests",
                subtitle = if (preferences.userInterests.isEmpty()) "Set your interests" else "${preferences.userInterests.size} selected",
                onClick = onNavigateToEditInterests
            )

            ProfileMenuItem(
                icon = Icons.Default.History,
                title = "My Tours",
                subtitle = "Saved tours and tours you've driven",
                onClick = onNavigateToTourHistory
            )

            ProfileMenuItem(
                icon = Icons.Default.ElectricCar,
                title = "My Vehicles",
                subtitle = "EV range and charging ports",
                onClick = onNavigateToVehicles
            )

            ProfileMenuItem(
                icon = Icons.Default.CloudDownload,
                title = "Offline Downloads",
                subtitle = "Prepare tours for areas without signal",
                onClick = onNavigateToOfflineDownloads
            )

            ProfileMenuItem(
                icon = Icons.Default.Settings,
                title = "Settings",
                subtitle = "Preferences and configuration",
                onClick = onNavigateToSettings
            )

            ProfileMenuItem(
                icon = Icons.Default.RecordVoiceOver,
                title = "Narrator Style",
                subtitle = preferences.narratorStyle.name,
                onClick = onNavigateToSettings
            )

            ProfileMenuItem(
                icon = Icons.Default.LocationOn,
                title = "Location",
                subtitle = if (preferences.isLocationEnabled) "Enabled" else "Disabled",
                onClick = onNavigateToSettings
            )

            // Admin-only menu item
            userProfile?.let { profile ->
                if (profile.isAdmin) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Divider()
                    Spacer(modifier = Modifier.height(16.dp))

                    ProfileMenuItem(
                        icon = Icons.Default.AdminPanelSettings,
                        title = "Cost Analytics (Admin)",
                        subtitle = "Spend by service, feature, POI and tour",
                        onClick = onNavigateToAdminAnalytics
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(32.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
