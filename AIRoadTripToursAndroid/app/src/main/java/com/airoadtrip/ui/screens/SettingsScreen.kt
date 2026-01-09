package com.airoadtrip.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.airoadtrip.core.models.TemperatureUnit
import com.airoadtrip.domain.preferences.PreferencesManager
import com.airoadtrip.domain.usecase.NarratorStyle
import com.airoadtrip.ui.viewmodels.SettingsViewModel

/**
 * Settings screen for user preferences and app configuration.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToDiagnostics: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val preferences by viewModel.userPreferences.collectAsState()
    var showNarratorStyleDialog by remember { mutableStateOf(false) }
    var showTemperatureUnitDialog by remember { mutableStateOf(false) }
    var showInterestsDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            item {
                SettingsSection(title = "Account")
                SettingsTextField(
                    label = "Name",
                    value = preferences.userName ?: "",
                    onValueChange = viewModel::setUserName,
                    placeholder = "Enter your name"
                )
                SettingsClickableItem(
                    title = "Interests",
                    subtitle = if (preferences.userInterests.isEmpty()) {
                        "Not selected"
                    } else {
                        preferences.userInterests.take(2).joinToString(", ") +
                                if (preferences.userInterests.size > 2) "..." else ""
                    },
                    icon = Icons.Default.Category,
                    onClick = { showInterestsDialog = true }
                )
            }

            item {
                Divider(modifier = Modifier.padding(vertical = 8.dp))
                SettingsSection(title = "Audio & Narration")
                SettingsClickableItem(
                    title = "Narrator Style",
                    subtitle = preferences.narratorStyle.displayName(),
                    icon = Icons.Default.RecordVoiceOver,
                    onClick = { showNarratorStyleDialog = true }
                )
                SettingsSwitchItem(
                    title = "Auto-play Narrations",
                    subtitle = "Automatically play narrations when approaching POIs",
                    icon = Icons.Default.PlayArrow,
                    checked = preferences.autoPlayNarrations,
                    onCheckedChange = viewModel::setAutoPlayNarrations
                )
                SettingsSliderItem(
                    title = "Audio Volume",
                    icon = Icons.Default.VolumeUp,
                    value = preferences.audioVolume,
                    onValueChange = viewModel::setAudioVolume
                )
            }

            item {
                Divider(modifier = Modifier.padding(vertical = 8.dp))
                SettingsSection(title = "Tour Preferences")
                SettingsSwitchItem(
                    title = "Proximity Alerts",
                    subtitle = "Get notified when approaching POIs",
                    icon = Icons.Default.Notifications,
                    checked = preferences.enableProximityAlerts,
                    onCheckedChange = viewModel::setEnableProximityAlerts
                )
                SettingsSliderItem(
                    title = "Proximity Radius (${String.format("%.1f", preferences.proximityRadiusMiles)} mi)",
                    icon = Icons.Default.MyLocation,
                    value = (preferences.proximityRadiusMiles / 2.0).toFloat(),
                    onValueChange = { viewModel.setProximityRadiusMiles(it.toDouble() * 2.0) },
                    valueRange = 0.1f..1f
                )
                SettingsSliderItem(
                    title = "Search Radius (${String.format("%.0f", preferences.searchRadiusMiles)} mi)",
                    icon = Icons.Default.Search,
                    value = (preferences.searchRadiusMiles / 100.0).toFloat(),
                    onValueChange = { viewModel.setSearchRadiusMiles(it.toDouble() * 100.0) },
                    valueRange = 0.1f..1f
                )
                SettingsSwitchItem(
                    title = "Show Tour Introduction",
                    subtitle = "Display introduction sequence before starting tours",
                    icon = Icons.Default.Info,
                    checked = preferences.showIntroductionSequence,
                    onCheckedChange = viewModel::setShowIntroductionSequence
                )
            }

            item {
                Divider(modifier = Modifier.padding(vertical = 8.dp))
                SettingsSection(title = "Display")
                SettingsClickableItem(
                    title = "Temperature Unit",
                    subtitle = preferences.temperatureUnit.name,
                    icon = Icons.Default.Thermostat,
                    onClick = { showTemperatureUnitDialog = true }
                )
                SettingsSwitchItem(
                    title = "Dark Mode",
                    subtitle = "Use dark theme",
                    icon = Icons.Default.DarkMode,
                    checked = preferences.isDarkMode,
                    onCheckedChange = viewModel::setDarkMode
                )
            }

            item {
                Divider(modifier = Modifier.padding(vertical = 8.dp))
                SettingsSection(title = "Permissions")
                SettingsSwitchItem(
                    title = "Location Access",
                    subtitle = "Required for tour features",
                    icon = Icons.Default.LocationOn,
                    checked = preferences.isLocationEnabled,
                    onCheckedChange = viewModel::setLocationEnabled
                )
                SettingsSwitchItem(
                    title = "Notifications",
                    subtitle = "Receive proximity alerts and updates",
                    icon = Icons.Default.Notifications,
                    checked = preferences.notificationsEnabled,
                    onCheckedChange = viewModel::setNotificationsEnabled
                )
            }

            item {
                Divider(modifier = Modifier.padding(vertical = 8.dp))
                SettingsSection(title = "Advanced")
                SettingsSwitchItem(
                    title = "Voice Commands",
                    subtitle = "Control app with voice",
                    icon = Icons.Default.Mic,
                    checked = preferences.enableVoiceCommands,
                    onCheckedChange = viewModel::setEnableVoiceCommands
                )
                SettingsClickableItem(
                    title = "AI Service Diagnostics",
                    subtitle = "Test AI service connectivity",
                    icon = Icons.Default.BugReport,
                    onClick = onNavigateToDiagnostics
                )
            }
        }
    }

    if (showNarratorStyleDialog) {
        NarratorStyleDialog(
            currentStyle = preferences.narratorStyle,
            onStyleSelected = { style ->
                viewModel.setNarratorStyle(style)
                showNarratorStyleDialog = false
            },
            onDismiss = { showNarratorStyleDialog = false }
        )
    }

    if (showTemperatureUnitDialog) {
        TemperatureUnitDialog(
            currentUnit = preferences.temperatureUnit,
            onUnitSelected = { unit ->
                viewModel.setTemperatureUnit(unit)
                showTemperatureUnitDialog = false
            },
            onDismiss = { showTemperatureUnitDialog = false }
        )
    }

    if (showInterestsDialog) {
        InterestsDialog(
            selectedInterests = preferences.userInterests.toSet(),
            onInterestsUpdated = { interests ->
                viewModel.setUserInterests(interests.toList())
                showInterestsDialog = false
            },
            onDismiss = { showInterestsDialog = false }
        )
    }
}

@Composable
private fun SettingsSection(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        singleLine = true
    )
}

@Composable
private fun SettingsClickableItem(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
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

@Composable
private fun SettingsSwitchItem(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsSliderItem(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.padding(start = 40.dp, top = 4.dp)
        )
    }
}

@Composable
private fun NarratorStyleDialog(
    currentStyle: NarratorStyle,
    onStyleSelected: (NarratorStyle) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Narrator Style") },
        text = {
            Column {
                NarratorStyle.values().forEach { style ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onStyleSelected(style) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = style == currentStyle,
                            onClick = { onStyleSelected(style) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(text = style.displayName())
                            Text(
                                text = style.description(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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

@Composable
private fun TemperatureUnitDialog(
    currentUnit: TemperatureUnit,
    onUnitSelected: (TemperatureUnit) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Temperature Unit") },
        text = {
            Column {
                TemperatureUnit.values().forEach { unit ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onUnitSelected(unit) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = unit == currentUnit,
                            onClick = { onUnitSelected(unit) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = unit.name)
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun InterestsDialog(
    selectedInterests: Set<String>,
    onInterestsUpdated: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var tempSelectedInterests by remember { mutableStateOf(selectedInterests) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Interests") },
        text = {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PreferencesManager.UserPreferences.AVAILABLE_INTERESTS.forEach { interest ->
                    val isSelected = tempSelectedInterests.contains(interest)
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            tempSelectedInterests = if (isSelected) {
                                tempSelectedInterests - interest
                            } else {
                                tempSelectedInterests + interest
                            }
                        },
                        label = { Text(interest) },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else null
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onInterestsUpdated(tempSelectedInterests) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun NarratorStyle.displayName(): String = when (this) {
    NarratorStyle.FRIENDLY -> "Friendly"
    NarratorStyle.EDUCATIONAL -> "Educational"
    NarratorStyle.ENTERTAINING -> "Entertaining"
    NarratorStyle.CONCISE -> "Concise"
    NarratorStyle.CONVERSATIONAL -> "Conversational"
    NarratorStyle.BRIEF -> "Brief"
}

private fun NarratorStyle.description(): String = when (this) {
    NarratorStyle.FRIENDLY -> "Conversational and warm"
    NarratorStyle.EDUCATIONAL -> "Informative and factual"
    NarratorStyle.ENTERTAINING -> "Humorous and engaging"
    NarratorStyle.CONCISE -> "Brief and to the point"
    NarratorStyle.CONVERSATIONAL -> "Conversational and warm"
    NarratorStyle.BRIEF -> "Brief and to the point"
}
