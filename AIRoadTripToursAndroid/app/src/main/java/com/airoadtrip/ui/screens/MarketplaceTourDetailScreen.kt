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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.airoadtrip.core.models.MarketplaceTour

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketplaceTourDetailScreen(
    tour: MarketplaceTour,
    hasPurchased: Boolean,
    isPurchasing: Boolean,
    onPurchaseClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showPurchaseDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tour Details") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, "Back")
                    }
                }
            )
        },
        bottomBar = {
            PurchaseBottomBar(
                tour = tour,
                hasPurchased = hasPurchased,
                isPurchasing = isPurchasing,
                onPurchaseClick = {
                    if (tour.isFree) {
                        onPurchaseClick()
                    } else {
                        showPurchaseDialog = true
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            // Cover Image
            AsyncImage(
                model = tour.coverImageURL,
                contentDescription = tour.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
            )

            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                // Title and Creator
                Text(
                    text = tour.title,
                    style = MaterialTheme.typography.headlineMedium
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "by ${tour.creatorName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Stats Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    StatBadge(
                        icon = Icons.Default.Star,
                        value = String.format("%.1f", tour.rating),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    StatBadge(
                        icon = Icons.Default.Place,
                        value = "${tour.poiCount} POIs",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    StatBadge(
                        icon = Icons.Default.Schedule,
                        value = tour.formattedDuration(),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    StatBadge(
                        icon = Icons.Default.Map,
                        value = tour.formattedDistance(),
                        tint = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Divider()

                Spacer(modifier = Modifier.height(16.dp))

                // About Section
                Text(
                    text = "About This Tour",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = tour.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Details
                DetailRow(label = "Category", value = tour.category.displayName)
                DetailRow(label = "Difficulty", value = tour.difficulty.displayName)
                DetailRow(label = "Region", value = tour.region)
                DetailRow(label = "Reviews", value = "${tour.reviewCount}")
                DetailRow(label = "Purchased", value = "${tour.purchaseCount} times")

                // Tags
                if (tour.tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Tags",
                        style = MaterialTheme.typography.titleMedium
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tour.tags.take(5).forEach { tag ->
                            AssistChip(
                                onClick = {},
                                label = { Text(tag) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(80.dp))
            }
        }

        // Purchase Confirmation Dialog
        if (showPurchaseDialog) {
            AlertDialog(
                onDismissRequest = { showPurchaseDialog = false },
                title = { Text("Purchase Tour?") },
                text = {
                    Text("This will deduct ${tour.price} tokens from your balance.")
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onPurchaseClick()
                            showPurchaseDialog = false
                        }
                    ) {
                        Text("Purchase for ${tour.price} tokens")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showPurchaseDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
private fun StatBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
        )
    }
}

@Composable
private fun PurchaseBottomBar(
    tour: MarketplaceTour,
    hasPurchased: Boolean,
    isPurchasing: Boolean,
    onPurchaseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        tonalElevation = 3.dp
    ) {
        Button(
            onClick = onPurchaseClick,
            enabled = !hasPurchased && !isPurchasing,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            when {
                isPurchasing -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Processing...")
                }
                hasPurchased -> {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Owned")
                }
                tour.isFree -> {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Get Free Tour")
                }
                else -> {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Purchase for ${tour.price} tokens")
                }
            }
        }
    }
}
