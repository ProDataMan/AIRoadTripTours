package com.airoadtrip.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.airoadtrip.core.models.UserProfile
import com.airoadtrip.domain.model.PhotoGuidelines
import com.airoadtrip.domain.model.RewardActionType

/**
 * Screen displaying contribution guidelines and token rewards program.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContributeScreen(
    userProfile: UserProfile?,
    onNavigateBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Contribute") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Token Balance Card
            item {
                userProfile?.let { profile ->
                    TokenBalanceCard(profile)
                }
            }

            // Program Description
            item {
                Text(
                    text = "Earn tokens by contributing to the AI Road Trip Tours community. Tokens can be used to unlock premium tours and features.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Guidelines Header
            item {
                Text(
                    text = "Guidelines",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Follow these guidelines to earn tokens and contribute to the community.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Photo Upload
            item {
                RewardActionCard(
                    actionType = RewardActionType.PHOTO_UPLOAD,
                    icon = Icons.Default.CameraAlt,
                    iconTint = MaterialTheme.colorScheme.primary
                )
            }

            // Place Review
            item {
                RewardActionCard(
                    actionType = RewardActionType.PLACE_REVIEW,
                    icon = Icons.Default.Star,
                    iconTint = MaterialTheme.colorScheme.tertiary
                )
            }

            // Narration Suggestions
            item {
                RewardActionCard(
                    actionType = RewardActionType.NARRATION_SUGGESTION,
                    icon = Icons.Default.Lightbulb,
                    iconTint = MaterialTheme.colorScheme.secondary
                )
            }

            // Tour Creation
            item {
                RewardActionCard(
                    actionType = RewardActionType.TOUR_CREATION,
                    icon = Icons.Default.Map,
                    iconTint = MaterialTheme.colorScheme.error
                )
            }

            // Tour Reviews
            item {
                RewardActionCard(
                    actionType = RewardActionType.TOUR_REVIEW,
                    icon = Icons.Default.Favorite,
                    iconTint = MaterialTheme.colorScheme.primary
                )
            }

            // Token Usage Section
            item {
                TokenUsageCard()
            }
        }
    }
}

@Composable
private fun TokenBalanceCard(profile: UserProfile) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Stars,
                contentDescription = null,
                modifier = Modifier.size(60.dp),
                tint = MaterialTheme.colorScheme.primary
            )

            Text(
                text = "${profile.tokenBalance}",
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Tokens",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${profile.totalTokensEarned}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Earned",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Divider(
                    modifier = Modifier
                        .height(40.dp)
                        .width(1.dp)
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${profile.totalTokensSpent}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Spent",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun RewardActionCard(
    actionType: RewardActionType,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: androidx.compose.ui.graphics.Color
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(32.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = actionType.description,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "+${actionType.tokenValue} ${if (actionType.tokenValue == 1) "token" else "tokens"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Divider()

            // Guidelines
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                actionType.getGuidelines().forEach { guideline ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = guideline,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TokenUsageCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Using Tokens",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Divider()

            UsageItem(
                icon = Icons.Default.CardGiftcard,
                text = "Unlock premium tours created by the community"
            )

            UsageItem(
                icon = Icons.Default.Public,
                text = "Access exclusive content and features"
            )

            UsageItem(
                icon = Icons.Default.AutoAwesome,
                text = "Support tour creators and the community"
            )
        }
    }
}

@Composable
private fun UsageItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
    }
}
