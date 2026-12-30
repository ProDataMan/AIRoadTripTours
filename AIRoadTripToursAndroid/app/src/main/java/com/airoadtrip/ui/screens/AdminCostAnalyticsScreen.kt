package com.airoadtrip.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.airoadtrip.core.models.POINarration
import com.airoadtrip.domain.model.ModelCostInfo
import com.airoadtrip.ui.components.usageBreakdownSections
import java.text.NumberFormat
import java.util.*

/**
 * Admin-only screen for analyzing comprehensive API costs.
 *
 * All totals come from the usage ledger, which records every paid call and every
 * cache hit (with the cost it avoided).
 *
 * Displays:
 * - AI narration costs
 * - Places API costs (search, details, photos)
 * - Navigation costs (directions, distance matrix, geocoding, maps)
 * - Total cost breakdown by service
 * - Recommended pricing with 4x margin
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminCostAnalyticsScreen(
    narrations: List<POINarration>,
    totalCost: Double = 0.0,
    averageCost: Double = 0.0,
    costByModel: List<ModelCostInfo> = emptyList(),
    mostExpensiveNarrations: List<POINarration> = emptyList(),
    isLoading: Boolean = false,
    // Places API costs
    totalPlacesCost: Double = 0.0,
    placesSearchCost: Double = 0.0,
    placesDetailsCost: Double = 0.0,
    placesPhotosCost: Double = 0.0,
    // Navigation costs
    totalNavigationCost: Double = 0.0,
    directionsCost: Double = 0.0,
    distanceMatrixCost: Double = 0.0,
    geocodingCost: Double = 0.0,
    mapLoadsCost: Double = 0.0,
    // Grand total
    grandTotalCost: Double = 0.0,
    // Date range filtering
    startDate: Long? = null,
    endDate: Long? = null,
    onDateRangeSelected: (Long?, Long?) -> Unit = { _, _ -> },
    onClearDateRange: () -> Unit = {},
    // Export
    onExportReport: () -> Unit = {},
    // Cost monitoring
    costAlerts: List<com.airoadtrip.core.models.CostAlert> = emptyList(),
    onDismissAlert: (String) -> Unit = {},
    // Ledger-based breakdowns (every API call and cache hit)
    usageReport: com.airoadtrip.core.models.UsageReport = com.airoadtrip.core.models.UsageReport.EMPTY,
    onNavigateBack: () -> Unit,
    onRefresh: () -> Unit = {}
) {
    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale.US) }
    val dateFormat = remember { java.text.SimpleDateFormat("MMM dd, yyyy", Locale.US) }

    // Date picker dialog states
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }

    // Calculate statistics from narrations
    val totalNarrations = narrations.size
    val totalTokens = narrations.sumOf { it.totalTokens }
    val avgTokensPerNarration = if (totalNarrations > 0) totalTokens / totalNarrations else 0

    // Use provided values or fall back to calculations
    val topCostlyNarrations = if (mostExpensiveNarrations.isNotEmpty()) {
        mostExpensiveNarrations
    } else {
        narrations.sortedByDescending { it.totalCost }.take(10)
    }

    // Model usage distribution
    val modelUsage = if (costByModel.isNotEmpty()) {
        costByModel.associate { it.modelName to (it.narrationCount to it.totalCost) }
    } else {
        narrations
            .groupBy { it.modelUsed ?: "unknown" }
            .mapValues { (_, narrations) ->
                narrations.size to narrations.sumOf { it.totalCost }
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cost Analytics (Admin)") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "Navigate back")
                    }
                },
                actions = {
                    IconButton(onClick = onExportReport) {
                        Icon(Icons.Default.Share, "Export report")
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Default.Refresh, "Refresh")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    titleContentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            )
        }
    ) { paddingValues ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Date Range Filter Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Date Range Filter",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(Icons.Default.DateRange, contentDescription = null)
                            }

                            Divider()

                            // Filter status
                            if (startDate != null && endDate != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Showing data from:",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${dateFormat.format(java.util.Date(startDate))} - ${dateFormat.format(java.util.Date(endDate))}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    IconButton(onClick = onClearDateRange) {
                                        Icon(
                                            Icons.Default.Clear,
                                            contentDescription = "Clear filter",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "Showing all-time data",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Divider()

                            // Date picker buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showStartDatePicker = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (startDate != null) dateFormat.format(java.util.Date(startDate)) else "Start Date",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                OutlinedButton(
                                    onClick = { showEndDatePicker = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (endDate != null) dateFormat.format(java.util.Date(endDate)) else "End Date",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }

                            // Quick filters
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val now = System.currentTimeMillis()
                                val calendar = java.util.Calendar.getInstance()

                                AssistChip(
                                    onClick = {
                                        calendar.timeInMillis = now
                                        calendar.add(java.util.Calendar.DAY_OF_YEAR, -7)
                                        onDateRangeSelected(calendar.timeInMillis, now)
                                    },
                                    label = { Text("Last 7 days", style = MaterialTheme.typography.labelSmall) }
                                )

                                AssistChip(
                                    onClick = {
                                        calendar.timeInMillis = now
                                        calendar.add(java.util.Calendar.DAY_OF_YEAR, -30)
                                        onDateRangeSelected(calendar.timeInMillis, now)
                                    },
                                    label = { Text("Last 30 days", style = MaterialTheme.typography.labelSmall) }
                                )

                                AssistChip(
                                    onClick = {
                                        calendar.timeInMillis = now
                                        calendar.add(java.util.Calendar.DAY_OF_YEAR, -90)
                                        onDateRangeSelected(calendar.timeInMillis, now)
                                    },
                                    label = { Text("Last 90 days", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                // Cost Alerts (if any)
                if (costAlerts.isNotEmpty()) {
                    items(costAlerts) { alert ->
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = when (alert.severity) {
                                    com.airoadtrip.core.models.CostAlert.Severity.CRITICAL -> MaterialTheme.colorScheme.errorContainer
                                    com.airoadtrip.core.models.CostAlert.Severity.HIGH -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                    com.airoadtrip.core.models.CostAlert.Severity.MEDIUM -> MaterialTheme.colorScheme.tertiaryContainer
                                    com.airoadtrip.core.models.CostAlert.Severity.LOW -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = when (alert.severity) {
                                                com.airoadtrip.core.models.CostAlert.Severity.CRITICAL,
                                                com.airoadtrip.core.models.CostAlert.Severity.HIGH -> Icons.Default.Warning
                                                else -> Icons.Default.Info
                                            },
                                            contentDescription = null,
                                            tint = when (alert.severity) {
                                                com.airoadtrip.core.models.CostAlert.Severity.CRITICAL -> MaterialTheme.colorScheme.error
                                                com.airoadtrip.core.models.CostAlert.Severity.HIGH -> MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                        Text(
                                            text = "${alert.severity.name} ALERT",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = when (alert.severity) {
                                                com.airoadtrip.core.models.CostAlert.Severity.CRITICAL -> MaterialTheme.colorScheme.error
                                                com.airoadtrip.core.models.CostAlert.Severity.HIGH -> MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = alert.message(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )

                                    Text(
                                        text = "Category: ${alert.category}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                IconButton(onClick = { onDismissAlert(alert.id) }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Dismiss alert")
                                }
                            }
                        }
                    }
                }

                // Grand Total Summary Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Grand Total (All Services)",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )

                            Divider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Total API Costs:", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    currencyFormat.format(grandTotalCost),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            Divider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("AI Narrations:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    currencyFormat.format(totalCost),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Places API:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    currencyFormat.format(totalPlacesCost),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Navigation:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    currencyFormat.format(totalNavigationCost),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Divider()

                            // Recommended pricing (4x margin)
                            val recommendedPrice = grandTotalCost * 4
                            Text(
                                text = "Recommended Pricing (4x margin):",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = currencyFormat.format(recommendedPrice),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                // Where the money goes: ledger breakdowns and cache savings
                usageBreakdownSections(usageReport)

                // AI Narration Costs Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "AI Narration Costs",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(Icons.Default.SmartToy, contentDescription = null)
                            }

                            Divider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Total Cost:", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    currencyFormat.format(totalCost),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Total Narrations:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    totalNarrations.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Average Cost:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    currencyFormat.format(averageCost),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Total Tokens:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "%,d".format(totalTokens),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // Places API Costs Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Places API Costs",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(Icons.Default.Place, contentDescription = null)
                            }

                            Divider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Total Cost:", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    currencyFormat.format(totalPlacesCost),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Search Requests:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    currencyFormat.format(placesSearchCost),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Place Details:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    currencyFormat.format(placesDetailsCost),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Photos:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    currencyFormat.format(placesPhotosCost),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // Navigation Costs Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Navigation API Costs",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(Icons.Default.Navigation, contentDescription = null)
                            }

                            Divider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Total Cost:", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    currencyFormat.format(totalNavigationCost),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Directions:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    currencyFormat.format(directionsCost),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Distance Matrix:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    currencyFormat.format(distanceMatrixCost),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Geocoding:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    currencyFormat.format(geocodingCost),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Map Loads:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    currencyFormat.format(mapLoadsCost),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // Model Usage Distribution
                if (modelUsage.isNotEmpty()) {
                    item {
                        Card {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "AI Model Usage",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )

                                Divider()

                                modelUsage.forEach { (model, stats) ->
                                    val (count, cost) = stats
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = model,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "$count narrations",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = currencyFormat.format(cost),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Top 10 Most Expensive Narrations
                if (topCostlyNarrations.isNotEmpty()) {
                    item {
                        Text(
                            text = "Most Expensive Narrations",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }

                    items(topCostlyNarrations) { narration ->
                        NarrationCostCard(narration = narration, currencyFormat = currencyFormat)
                    }
                }

                if (totalNarrations == 0 && grandTotalCost == 0.0) {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "No cost data available",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Generate some tours to see cost analytics",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Date Picker Dialogs
    if (showStartDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = startDate ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedDate ->
                            onDateRangeSelected(selectedDate, endDate)
                        }
                        showStartDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showEndDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = endDate ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedDate ->
                            onDateRangeSelected(startDate, selectedDate)
                        }
                        showEndDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun NarrationCostCard(
    narration: POINarration,
    currencyFormat: NumberFormat
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = narration.poiName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = currencyFormat.format(narration.totalCost),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Summary:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = currencyFormat.format(narration.summaryCost),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Detail:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = currencyFormat.format(narration.detailCost),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Tokens:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "%,d (in: %,d, out: %,d)".format(
                        narration.totalTokens,
                        narration.summaryInputTokens + narration.detailInputTokens,
                        narration.summaryOutputTokens + narration.detailOutputTokens
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            narration.modelUsed?.let { model ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Model:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = model,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Usage:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${narration.usageCount} times (v${narration.version})",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
