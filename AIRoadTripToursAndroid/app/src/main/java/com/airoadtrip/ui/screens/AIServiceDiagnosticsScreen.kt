package com.airoadtrip.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.airoadtrip.ui.viewmodel.AIServiceDiagnosticsViewModel

/**
 * Screen for diagnosing AI service issues.
 *
 * Runs comprehensive tests to identify problems with xAI/OpenAI API connectivity.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AIServiceDiagnosticsScreen(
    onBack: () -> Unit,
    viewModel: AIServiceDiagnosticsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Service Diagnostics") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Text(
                text = "AI Service Diagnostic Tool",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "This tool tests the AI service to identify connectivity and configuration issues.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Run button
            Button(
                onClick = { viewModel.runDiagnostics() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isRunning
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (uiState.isRunning) "Running Tests..." else "Run Diagnostics")
            }

            // Loading indicator
            if (uiState.isRunning) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Results
            if (uiState.report != null) {
                DiagnosticResults(report = uiState.report!!)
            }

            // Logs
            if (uiState.logs.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Detailed Logs",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Check Android logcat with tag 'AIServiceDiag' for complete details",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticResults(report: com.airoadtrip.data.ai.DiagnosticReport) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Test Results",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        // API Key Configuration
        TestResultCard(
            testName = "API Key Configuration",
            success = report.apiKeyConfigured,
            message = if (report.apiKeyConfigured) "API keys are configured" else "No API keys found",
            duration = null
        )

        // POI Teaser Generation
        TestResultCard(
            testName = "POI Teaser Generation",
            result = report.teaserGenerationResult
        )

        // POI Description Generation
        TestResultCard(
            testName = "POI Description Generation",
            result = report.descriptionGenerationResult
        )

        // Tour Introduction Generation
        TestResultCard(
            testName = "Tour Introduction Generation",
            result = report.tourIntroductionResult
        )

        // Summary
        val totalTests = 4
        val passedTests = listOf(
            report.apiKeyConfigured,
            report.teaserGenerationResult is com.airoadtrip.data.ai.TestResult.Success,
            report.descriptionGenerationResult is com.airoadtrip.data.ai.TestResult.Success,
            report.tourIntroductionResult is com.airoadtrip.data.ai.TestResult.Success
        ).count { it }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (passedTests == totalTests) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                }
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
                    text = "Overall Result",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$passedTests / $totalTests passed",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TestResultCard(
    testName: String,
    result: com.airoadtrip.data.ai.TestResult
) {
    val (success, message, duration) = when (result) {
        is com.airoadtrip.data.ai.TestResult.Success -> Triple(true, result.content, result.durationMs)
        is com.airoadtrip.data.ai.TestResult.Failure -> Triple(false, result.error, result.durationMs)
    }
    TestResultCard(testName, success, message, duration)
}

@Composable
private fun TestResultCard(
    testName: String,
    success: Boolean,
    message: String,
    duration: Long?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (success) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = testName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (success) "✅ PASS" else "❌ FAIL",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            if (duration != null && duration > 0) {
                Text(
                    text = "Duration: ${duration}ms",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = if (!success) FontFamily.Monospace else FontFamily.Default
            )
        }
    }
}
