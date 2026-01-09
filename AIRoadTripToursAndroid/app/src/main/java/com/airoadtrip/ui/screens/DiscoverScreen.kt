package com.airoadtrip.ui.screens

import android.Manifest
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.POICategory
import com.airoadtrip.ui.utils.POIImageHelper
import com.airoadtrip.ui.viewmodel.DiscoverViewModel
import com.airoadtrip.ui.viewmodel.SortBy
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun DiscoverScreen(
    onPOIClick: (String) -> Unit,
    onStartTour: () -> Unit,
    onNavigateToTourDetails: (String) -> Unit,
    onProfileClick: () -> Unit,
    viewModel: DiscoverViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showTourDialog by remember { mutableStateOf(false) }

    // Location permissions
    val locationPermissions = rememberMultiplePermissionsState(
        permissions = listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    )

    // Request location permissions on first composition
    LaunchedEffect(Unit) {
        if (!locationPermissions.allPermissionsGranted) {
            locationPermissions.launchMultiplePermissionRequest()
        }
    }

    // Fetch POIs when permissions are granted
    LaunchedEffect(locationPermissions.allPermissionsGranted) {
        if (locationPermissions.allPermissionsGranted && uiState.pois.isEmpty() && !uiState.isLoading) {
            viewModel.initialize()
        }
    }

    // Navigate to tour introduction when user wants to start a tour
    LaunchedEffect(uiState.tourToStart) {
        if (uiState.tourToStart != null) {
            onStartTour()
            viewModel.clearTourToStart()
        }
    }

    // Navigate to tour details when a new tour is created
    LaunchedEffect(uiState.createdTourId) {
        if (uiState.createdTourId != null) {
            onNavigateToTourDetails(uiState.createdTourId!!)
            viewModel.clearCreatedTourId()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Discover") },
                actions = {
                    IconButton(onClick = onProfileClick) {
                        Icon(Icons.Default.Person, contentDescription = "Profile")
                    }
                }
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Create Tour button (when POIs selected)
                if (uiState.selectedCount > 0) {
                    ExtendedFloatingActionButton(
                        onClick = { showTourDialog = true },
                        icon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                        text = { Text("Create Tour (${uiState.selectedCount})") }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Search and Filter Section
            if (locationPermissions.allPermissionsGranted && !uiState.isLoading) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Location Search Bar
                    var locationQuery by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = locationQuery,
                        onValueChange = { locationQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search location (e.g., San Francisco, CA)") },
                        leadingIcon = {
                            Icon(Icons.Default.Place, contentDescription = "Location")
                        },
                        trailingIcon = {
                            Row {
                                if (locationQuery.isNotBlank()) {
                                    IconButton(onClick = { locationQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear")
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        if (locationQuery.isNotBlank()) {
                                            viewModel.searchLocation(locationQuery)
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = "Search location")
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (locationQuery.isNotBlank()) {
                                    viewModel.searchLocation(locationQuery)
                                }
                            }
                        ),
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium
                    )

                    // Current Location Indicator
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = "Current search location",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = uiState.searchLocation,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        IconButton(onClick = { viewModel.setSearchLocation(null) }) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = "Use current location"
                            )
                        }
                    }
                }

                SearchAndFilterSection(
                    searchQuery = uiState.searchQuery,
                    onSearchQueryChange = { viewModel.searchPOIs(it) },
                    selectedCategory = uiState.selectedCategory,
                    onCategorySelected = { viewModel.filterByCategory(it) },
                    sortBy = uiState.sortBy,
                    onSortSelected = { viewModel.sortPOIs(it) },
                    hasActiveFilters = uiState.searchQuery.isNotBlank() || uiState.selectedCategory != null,
                    onClearFilters = { viewModel.clearFilters() }
                )
            }

            // Main Content
            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    !locationPermissions.allPermissionsGranted -> {
                        PermissionDeniedContent(
                            onRequestPermissions = {
                                locationPermissions.launchMultiplePermissionRequest()
                            }
                        )
                    }
                    uiState.isLoading -> {
                        LoadingContent()
                    }
                    uiState.error != null -> {
                        ErrorScreen(
                            error = uiState.error!!,
                            onRetry = { viewModel.clearError() },
                            showVideo = true
                        )
                    }
                    uiState.displayPOIs.isEmpty() && !uiState.isLoading -> {
                        EmptyContent()
                    }
                    else -> {
                        POIListContent(
                            pois = uiState.displayPOIs,
                            selectedPOIs = uiState.selectedPOIs,
                            onPOIClick = onPOIClick,
                            onPOISelect = { viewModel.togglePOISelection(it) },
                            isSelected = { poi -> uiState.isPOISelected(poi) }
                        )
                    }
                }
            }
        }
    }

    // Create Tour Dialog
    if (showTourDialog) {
        CreateTourDialog(
            selectedCount = uiState.selectedCount,
            isCreating = uiState.isCreatingTour,
            onConfirm = { tourName ->
                viewModel.createTour(tourName)
                showTourDialog = false
            },
            onDismiss = { showTourDialog = false }
        )
    }
}

/**
 * Search bar, category filters, and sort controls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchAndFilterSection(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedCategory: POICategory?,
    onCategorySelected: (POICategory?) -> Unit,
    sortBy: SortBy,
    onSortSelected: (SortBy) -> Unit,
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Filter POIs by name...") },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = "Search POIs")
            },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium
        )

        // Category Filters and Sort Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Category Filter Chips
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // All Categories chip
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { onCategorySelected(null) },
                        label = { Text("All") }
                    )
                }

                // Individual category chips
                items(POICategory.values()) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            onCategorySelected(if (selectedCategory == category) null else category)
                        },
                        label = { Text(category.displayName) }
                    )
                }
            }

            // Sort Dropdown
            SortDropdown(
                sortBy = sortBy,
                onSortSelected = onSortSelected
            )
        }

        // Clear Filters Button
        if (hasActiveFilters) {
            TextButton(
                onClick = onClearFilters,
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(
                    imageVector = Icons.Default.FilterAltOff,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Clear Filters")
            }
        }
    }
}

/**
 * Sort dropdown menu.
 */
@Composable
private fun SortDropdown(
    sortBy: SortBy,
    onSortSelected: (SortBy) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.Sort, contentDescription = "Sort")
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("Distance") },
                onClick = {
                    onSortSelected(SortBy.DISTANCE)
                    expanded = false
                },
                leadingIcon = {
                    if (sortBy == SortBy.DISTANCE) {
                        Icon(Icons.Default.Check, contentDescription = null)
                    }
                }
            )

            DropdownMenuItem(
                text = { Text("Name") },
                onClick = {
                    onSortSelected(SortBy.NAME)
                    expanded = false
                },
                leadingIcon = {
                    if (sortBy == SortBy.NAME) {
                        Icon(Icons.Default.Check, contentDescription = null)
                    }
                }
            )

            DropdownMenuItem(
                text = { Text("Category") },
                onClick = {
                    onSortSelected(SortBy.CATEGORY)
                    expanded = false
                },
                leadingIcon = {
                    if (sortBy == SortBy.CATEGORY) {
                        Icon(Icons.Default.Check, contentDescription = null)
                    }
                }
            )
        }
    }
}

@Composable
private fun POIListContent(
    pois: List<POI>,
    selectedPOIs: List<POI>,
    onPOIClick: (String) -> Unit,
    onPOISelect: (POI) -> Unit,
    isSelected: (POI) -> Boolean
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(pois, key = { it.id }) { poi ->
            POICard(
                poi = poi,
                isSelected = isSelected(poi),
                onClick = { onPOIClick(poi.id) },
                onSelect = { onPOISelect(poi) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun POICard(
    poi: POI,
    isSelected: Boolean,
    onClick: () -> Unit,
    onSelect: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            modifier = Modifier
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Category placeholder icon (no images on discover page - images load on details page only)
            Surface(
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(8.dp)),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Icon(
                    imageVector = POIImageHelper.getPlaceholderIcon(poi.category),
                    contentDescription = poi.category.displayName,
                    modifier = Modifier.padding(12.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Selection checkbox
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onSelect() }
            )

            Spacer(modifier = Modifier.width(12.dp))

            // POI details
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = poi.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                poi.description?.let { description ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Category chip
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = poi.category.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    // Distance indicator
                    poi.distance?.let { distance ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = String.format("%.1f mi", distance),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Navigate icon
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "View details",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LoadingContent() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator()
            Text("Finding nearby points of interest...")
        }
    }
}

@Composable
private fun ErrorContent(error: String, onRetry: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = error,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error
            )
            Button(onClick = onRetry) {
                Text("Retry")
            }
        }
    }
}

@Composable
private fun EmptyContent() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Explore,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "No points of interest found nearby",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Try adjusting your location or search radius",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionDeniedContent(onRequestPermissions: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Icon(
                imageVector = Icons.Default.LocationOff,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.error
            )
            Text(
                text = "Location Permission Required",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "We need your location to find nearby points of interest and provide turn-by-turn narration.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onRequestPermissions) {
                Text("Grant Permission")
            }
        }
    }
}

@Composable
private fun CreateTourDialog(
    selectedCount: Int,
    isCreating: Boolean,
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var tourName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Tour") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Create a tour with $selectedCount selected locations?")

                OutlinedTextField(
                    value = tourName,
                    onValueChange = { tourName = it },
                    label = { Text("Tour Name (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(tourName.ifBlank { null })
                },
                enabled = !isCreating
            ) {
                if (isCreating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Create")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isCreating) {
                Text("Cancel")
            }
        }
    )
}
