package com.airoadtrip.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.airoadtrip.core.models.POICategory
import com.airoadtrip.domain.model.Fact
import com.airoadtrip.domain.model.POIDetail
import com.airoadtrip.ui.components.ErrorState
import com.airoadtrip.ui.components.LoadingState
import com.airoadtrip.ui.components.SuccessMessage
import com.airoadtrip.ui.utils.POIImageHelper
import com.airoadtrip.ui.viewmodel.POIDetailViewModel

/**
 * POI Detail Screen.
 *
 * Displays comprehensive information about a point of interest including:
 * - Hero image and image gallery
 * - Title, category, and distance
 * - Wikipedia description
 * - Key facts (coordinates, tags)
 * - Actions (add to tour, view on Wikipedia)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun POIDetailScreen(
    poiId: String,
    onBack: () -> Unit,
    discoverViewModel: com.airoadtrip.ui.viewmodel.DiscoverViewModel,
    viewModel: POIDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    // Load POI details on first composition
    LaunchedEffect(poiId) {
        viewModel.loadPOIDetail(poiId)
    }

    // Navigate back after successfully adding to tour
    LaunchedEffect(uiState.addedToTour) {
        if (uiState.addedToTour) {
            kotlinx.coroutines.delay(1500) // Show success message for 1.5 seconds
            onBack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                uiState.isLoading -> {
                    LoadingState(message = "Loading details...")
                }

                uiState.error != null -> {
                    ErrorState(
                        error = uiState.error!!,
                        onRetry = { viewModel.retry(poiId) }
                    )
                }

                uiState.poiDetail != null -> {
                    POIDetailContent(
                        detail = uiState.poiDetail!!,
                        onAddToTour = {
                            // Add POI to DiscoverViewModel selection
                            discoverViewModel.togglePOISelection(uiState.poiDetail!!.poi)
                            // Mark as added in local ViewModel for UI feedback
                            viewModel.addToTour()
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Success message when added to tour
            if (uiState.addedToTour) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                ) {
                    SuccessMessage(
                        message = "Added to tour",
                        onDismiss = { viewModel.dismissAddedMessage() }
                    )
                }
            }
        }
    }
}

/**
 * Main content for POI detail screen.
 */
@Composable
private fun POIDetailContent(
    detail: POIDetail,
    onAddToTour: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current

    Column(
        modifier = modifier.verticalScroll(scrollState)
    ) {
        // Hero image section
        HeroImageSection(
            images = detail.poi.images,
            poiName = detail.poi.name,
            category = detail.poi.category
        )

        // Content sections
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Title and category
            TitleSection(
                name = detail.poi.name,
                category = detail.poi.category,
                distance = detail.poi.distance
            )

            // Description
            DescriptionSection(description = detail.poi.fullDescription ?: detail.poi.description ?: "No description available")

            // Key facts
            if (detail.facts.isNotEmpty()) {
                KeyFactsSection(facts = detail.facts)
            }

            // Action buttons
            ActionButtons(
                onAddToTour = onAddToTour,
                wikipediaUrl = detail.poi.wikipediaUrl,
                context = context
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Hero image section with carousel.
 */
@Composable
private fun HeroImageSection(
    images: List<String>,
    poiName: String,
    category: POICategory
) {
    if (images.isEmpty()) {
        // Category-specific placeholder when no images available
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = POIImageHelper.getPlaceholderIcon(category),
                contentDescription = category.displayName,
                modifier = Modifier.size(100.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        // Display primary image (or carousel if multiple)
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(images.first())
                .crossfade(true)
                .build(),
            contentDescription = poiName,
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp),
            contentScale = ContentScale.Crop
        )

        // TODO: Add image carousel for multiple images
    }
}

/**
 * Title, category, and distance section.
 */
@Composable
private fun TitleSection(
    name: String,
    category: POICategory,
    distance: Double?
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Category badge
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Text(
                text = category.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        // Title
        Text(
            text = name,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        // Distance
        distance?.let {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Place,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "%.1f miles away".format(it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Description section with Wikipedia content.
 */
@Composable
private fun DescriptionSection(description: String) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "About",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Key facts section.
 */
@Composable
private fun KeyFactsSection(facts: List<Fact>) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Key Information",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            facts.forEach { fact ->
                FactRow(fact = fact)
            }
        }
    }
}

/**
 * Individual fact row.
 */
@Composable
private fun FactRow(fact: Fact) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = fact.label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.4f)
        )

        Text(
            text = fact.value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.6f)
        )
    }
}

/**
 * Action buttons section.
 */
@Composable
private fun ActionButtons(
    onAddToTour: () -> Unit,
    wikipediaUrl: String?,
    context: android.content.Context
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Add to Tour button
        Button(
            onClick = onAddToTour,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Add to Tour")
        }

        // View on Wikipedia button
        wikipediaUrl?.let { url ->
            OutlinedButton(
                onClick = {
                    val intent = android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse(url)
                    )
                    context.startActivity(intent)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("View on Wikipedia")
            }
        }
    }
}
