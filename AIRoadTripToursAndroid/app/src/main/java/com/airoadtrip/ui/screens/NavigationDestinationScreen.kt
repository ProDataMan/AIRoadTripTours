package com.airoadtrip.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.airoadtrip.core.models.*
import com.airoadtrip.ui.viewmodel.NavigationDestinationViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavigationDestinationScreen(
    onNavigateBack: () -> Unit,
    onTourCreated: (List<POI>) -> Unit,
    viewModel: NavigationDestinationViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.routeTourPlan) {
        uiState.routeTourPlan?.let { plan ->
            val allPOIs = plan.routePOIs + plan.detourSuggestions.map { it.poi }
            onTourCreated(allPOIs)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Create Route Tour") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "Navigate back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            uiState.errorMessage?.let { error ->
                ErrorMessage(
                    message = error,
                    onDismiss = { viewModel.clearError() }
                )
            }

            DestinationSection(
                destinationQuery = uiState.destinationQuery,
                onDestinationChange = viewModel::updateDestination,
                onSearchClick = viewModel::geocodeDestination,
                isGeocoding = uiState.isGeocoding,
                destinationFound = uiState.destinationLocation != null,
                destinationName = uiState.destinationName
            )

            RouteTypeSection(
                selectedType = uiState.preferences.routeType,
                onTypeSelected = viewModel::updateRouteType
            )

            DetourPreferencesSection(
                maxDetourMinutes = uiState.preferences.maxDetourMinutes,
                onMaxDetourChanged = viewModel::updateMaxDetourMinutes,
                categoryDetours = uiState.preferences.detourWorthyCategories,
                onCategoryDetourChanged = viewModel::updateCategoryDetourTime
            )

            CreateTourButton(
                enabled = uiState.destinationLocation != null && !uiState.isCreatingTour,
                isLoading = uiState.isCreatingTour,
                onClick = viewModel::createRouteTour
            )

            if (uiState.isCreatingTour) {
                TourCreationProgress()
            }
        }
    }
}

@Composable
private fun ErrorMessage(
    message: String,
    onDismiss: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Dismiss error",
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

@Composable
private fun DestinationSection(
    destinationQuery: String,
    onDestinationChange: (String) -> Unit,
    onSearchClick: () -> Unit,
    isGeocoding: Boolean,
    destinationFound: Boolean,
    destinationName: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Where are you going?",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = destinationQuery,
                onValueChange = onDestinationChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Enter destination...") },
                leadingIcon = {
                    Icon(Icons.Default.Place, contentDescription = null)
                },
                singleLine = true,
                enabled = !isGeocoding
            )

            Button(
                onClick = onSearchClick,
                enabled = !isGeocoding && destinationQuery.isNotBlank()
            ) {
                if (isGeocoding) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Search")
                }
            }
        }

        if (destinationFound) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Destination found: $destinationName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun RouteTypeSection(
    selectedType: RouteType,
    onTypeSelected: (RouteType) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Route Type",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        RouteType.values().forEach { routeType ->
            RouteTypeCard(
                routeType = routeType,
                isSelected = selectedType == routeType,
                onClick = { onTypeSelected(routeType) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RouteTypeCard(
    routeType: RouteType,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = if (isSelected) {
            CardDefaults.outlinedCardBorder().copy(
                width = 2.dp
            )
        } else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = routeType.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = routeType.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isSelected) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun DetourPreferencesSection(
    maxDetourMinutes: Int,
    onMaxDetourChanged: (Int) -> Unit,
    categoryDetours: Map<POICategory, Int>,
    onCategoryDetourChanged: (POICategory, Int?) -> Unit
) {
    var showCategoryDetours by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Detour Preferences",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Card {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Max detour time",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "$maxDetourMinutes min",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Slider(
                        value = maxDetourMinutes.toFloat(),
                        onValueChange = { onMaxDetourChanged(it.toInt()) },
                        valueRange = 5f..30f,
                        steps = 24
                    )

                    Text(
                        text = "Maximum time you're willing to detour from your route",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Divider()

                TextButton(
                    onClick = { showCategoryDetours = !showCategoryDetours },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Category-specific detours")
                        Icon(
                            if (showCategoryDetours) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (showCategoryDetours) "Hide" else "Show"
                        )
                    }
                }

                if (showCategoryDetours) {
                    CategoryDetourSettings(
                        categoryDetours = categoryDetours,
                        onCategoryDetourChanged = onCategoryDetourChanged
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryDetourSettings(
    categoryDetours: Map<POICategory, Int>,
    onCategoryDetourChanged: (POICategory, Int?) -> Unit
) {
    val commonCategories = listOf(
        POICategory.PARK,
        POICategory.BEACH,
        POICategory.VIEWPOINT,
        POICategory.HISTORIC,
        POICategory.MUSEUM,
        POICategory.RESTAURANT,
        POICategory.CAFE
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Set specific detour times for categories you care about most",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        commonCategories.forEach { category ->
            CategoryDetourSlider(
                category = category,
                currentValue = categoryDetours[category],
                onValueChanged = { value ->
                    onCategoryDetourChanged(category, value)
                }
            )
        }
    }
}

@Composable
private fun CategoryDetourSlider(
    category: POICategory,
    currentValue: Int?,
    onValueChanged: (Int?) -> Unit
) {
    var enabled by remember { mutableStateOf(currentValue != null) }
    var sliderValue by remember { mutableStateOf(currentValue?.toFloat() ?: 15f) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Checkbox(
                    checked = enabled,
                    onCheckedChange = { isEnabled ->
                        enabled = isEnabled
                        if (isEnabled) {
                            onValueChanged(sliderValue.toInt())
                        } else {
                            onValueChanged(null)
                        }
                    }
                )
                Text(
                    text = category.displayName,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (enabled) {
                Text(
                    text = "${sliderValue.toInt()} min",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (enabled) {
            Slider(
                value = sliderValue,
                onValueChange = { value ->
                    sliderValue = value
                    onValueChanged(value.toInt())
                },
                valueRange = 5f..30f,
                steps = 24,
                modifier = Modifier.padding(start = 48.dp)
            )
        }
    }
}

@Composable
private fun CreateTourButton(
    enabled: Boolean,
    isLoading: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Creating Tour...")
        } else {
            Icon(Icons.Default.Explore, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Create Route Tour")
        }
    }
}

@Composable
private fun TourCreationProgress() {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator()

            Text(
                text = "Creating your route tour...",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = "Finding interesting places along your route and calculating detours",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}
