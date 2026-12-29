package com.airoadtrip.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.airoadtrip.core.models.UsageBreakdownRow
import com.airoadtrip.core.models.UsageReport

/**
 * Ledger-based spend breakdowns for the admin cost screen: where money goes (by group,
 * operation, POI, tour run, day) and how much the caches are saving.
 */
fun LazyListScope.usageBreakdownSections(report: UsageReport) {
    if (report.totalCalls == 0 && report.totalCacheHits == 0) return

    item {
        UsageCard(title = "Cache Effectiveness") {
            AmountRow("Spent", formatUsd(report.totalCostUsd), emphasize = true)
            AmountRow("Saved by caches", formatUsd(report.totalSavedUsd))
            AmountRow("Paid calls", report.totalCalls.toString())
            AmountRow("Cache hits", report.totalCacheHits.toString())
            Text(
                text = "Cache hit rate ${"%.0f".format(report.cacheHitRate * 100)}%",
                style = MaterialTheme.typography.bodySmall
            )
            LinearProgressIndicator(
                progress = report.cacheHitRate.toFloat(),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    item {
        BreakdownCard(title = "Spend by Group", rows = report.byGroup, total = report.totalCostUsd)
    }

    item {
        BreakdownCard(
            title = "Spend by Operation",
            rows = report.byOperation.filter { it.costUsd > 0 || it.cacheHits > 0 }.take(12),
            total = report.totalCostUsd
        )
    }

    if (report.topPois.isNotEmpty()) {
        item {
            BreakdownCard(title = "Most Expensive POIs", rows = report.topPois.take(10), total = report.totalCostUsd)
        }
    }

    if (report.byTourRun.isNotEmpty()) {
        item {
            BreakdownCard(title = "Spend by Tour Run", rows = report.byTourRun.take(10), total = report.totalCostUsd)
        }
    }

    if (report.byDay.isNotEmpty()) {
        item {
            UsageCard(title = "Daily Spend (last 14 days)") {
                val days = report.byDay.take(14)
                val maxCost = days.maxOf { it.costUsd }.takeIf { it > 0 } ?: 1.0
                days.forEach { day ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(day.day, style = MaterialTheme.typography.bodySmall)
                        LinearProgressIndicator(
                            progress = (day.costUsd / maxCost).toFloat(),
                            modifier = Modifier.weight(1f)
                        )
                        Text(formatUsd(day.costUsd), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun BreakdownCard(title: String, rows: List<UsageBreakdownRow>, total: Double) {
    UsageCard(title = title) {
        if (rows.isEmpty()) {
            Text("No usage recorded", style = MaterialTheme.typography.bodySmall)
        }
        rows.forEach { row ->
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = row.label,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatUsd(row.costUsd),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = buildString {
                        append("${row.calls} calls")
                        if (row.cacheHits > 0) {
                            append(" • ${row.cacheHits} cache hits (${"%.0f".format(row.cacheHitRate * 100)}%)")
                            append(" • saved ${formatUsd(row.savedUsd)}")
                        }
                        if (total > 0) append(" • ${"%.0f".format(row.costUsd / total * 100)}% of spend")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun UsageCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Divider()
            content()
        }
    }
}

@Composable
private fun AmountRow(label: String, value: String, emphasize: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}

/**
 * Formats USD with enough precision for per-call costs ($0.0032 rather than $0.00).
 */
private fun formatUsd(value: Double): String = when {
    value == 0.0 -> "$0"
    value < 0.01 -> "$${"%.4f".format(value)}"
    value < 100 -> "$${"%.2f".format(value)}"
    else -> "$${"%,.0f".format(value)}"
}
