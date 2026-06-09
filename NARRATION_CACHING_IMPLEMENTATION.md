# Narration Caching and Community Facts System

## Overview

This implementation adds a comprehensive narration caching and community-driven fact system to both iOS and Android apps. The system allows users to contribute interesting facts about POIs, vote on facts, and intelligently caches narrations to minimize AI generation costs while maintaining content freshness.

## Key Features

### 1. **Narration Caching**
- AI-generated narrations are stored in database and reused across tours
- Narrations persist even if a POI is removed from the current tour
- Eventually syncs to cloud for cross-platform sharing

### 2. **Smart Regeneration Logic**
Narrations are regenerated when ONE of these conditions is met:
- Used 10+ times (high reuse threshold reached)
- User-contributed facts have 10+ upvotes (verified facts available)
- Last regenerated over 24 hours ago (daily refresh limit)
- User reported inaccuracy (quality issue flagged)

### 3. **Community Fact System**
- Users can contribute interesting facts about any POI
- Facts require 10+ upvotes before being included in narrations
- Users can flag facts as inaccurate or spam (auto-hidden at 5 inaccuracy flags or 3 spam flags)
- User preference to include unverified facts in their tours

### 4. **Cost Optimization**
- Reuses cached narrations instead of regenerating each time
- Generates tour summaries once when first POI is selected
- Generates detail narrations in background when tour starts
- Only regenerates when there's a reason (new facts, inaccuracy reports, usage threshold)

## Database Schema

### iOS Models (Swift)

#### POINarration
```swift
- id: UUID
- poiId: UUID
- poiName: String
- summaryText: String (10-15 seconds spoken)
- detailText: String (2-5 minutes spoken)
- summaryAudioURL: URL? (cached audio)
- detailAudioURL: URL? (cached audio)
- generatedAt: Date
- lastUsedAt: Date
- usageCount: Int
- lastRegeneratedAt: Date
- inaccuracyReports: Int
- userRating: Double?
- version: Int
- includesUnverifiedFacts: Bool
```

#### UserContributedFact
```swift
- id: UUID
- poiId: UUID
- userId: String
- userName: String
- factText: String
- source: String?
- createdAt: Date
- upvotes: Int
- downvotes: Int
- isVerified: Bool (true if upvotes >= 10)
- inaccuracyFlags: Int
- spamFlags: Int
- isHidden: Bool
- category: FactCategory
- tags: [String]
```

#### FactVote
```swift
- id: UUID
- factId: UUID
- userId: String
- voteType: VoteType (upvote, downvote, flagInaccurate, flagSpam)
- createdAt: Date
```

### Android Models (Kotlin)

Same structure as iOS, using Kotlin data classes:
- `POINarration.kt`
- `UserContributedFact.kt`
- `FactVote.kt`

## Repository Interface

### NarrationRepository

**Narration Management:**
- `getNarration(poi, userWantsUnverifiedFacts, context)` - Get cached or generate new
- `saveNarration(narration)` - Save to cache
- `recordNarrationUsage(narrationId)` - Increment usage count
- `reportNarrationInaccuracy(narrationId, userId, reason)` - Flag issues
- `rateNarration(narrationId, userId, rating)` - Rate 1-5 stars

**Community Facts:**
- `getFacts(poiId, includeUnverified)` - Get all facts for POI
- `getVerifiedFacts(poiId)` - Get only verified facts (10+ upvotes)
- `submitFact(fact)` - Submit new fact
- `updateFact(fact)` - Update existing fact
- `deleteFact(id)` - Delete fact

**Voting:**
- `vote(factId, userId, voteType)` - Vote on fact
- `removeVote(factId, userId)` - Remove vote
- `getUserVote(factId, userId)` - Get user's current vote

**Statistics:**
- `getNarrationStats(poiId)` - Get stats for regeneration decision

## Services

### CachedNarrationService

**iOS:** `Sources/AIRoadTripToursServices/CachedNarrationService.swift`
**Android:** `domain/src/main/java/com/airoadtrip/domain/service/CachedNarrationService.kt`

Main service that orchestrates caching logic:

```swift
// iOS example
let service = CachedNarrationService(
    narrationRepository: repository,
    userPreferences: UserPreferences(
        includeUnverifiedFacts: true,
        userId: "user123"
    )
)

// Get narration (uses cache if available)
let narration = try await service.getNarration(
    for: poi,
    context: NarrationContext(
        previousPOIs: [],
        userInterests: userInterests,
        sequenceNumber: 1
    )
)
```

## UI Components

### iOS

**CommunityFactsView** (`Sources/AIRoadTripToursApp/CommunityFactsView.swift`)

- Displays verified and unverified facts
- Allows users to submit new facts
- Voting buttons (upvote, downvote, flag)
- Shows fact metadata (contributor, date, score)

Usage:
```swift
NavigationLink("Community Facts") {
    CommunityFactsView(
        poi: poi,
        narrationRepository: repository,
        userId: currentUserId
    )
}
```

### Android

**CommunityFactsScreen** (`app/src/main/java/com/airoadtrip/ui/screens/CommunityFactsScreen.kt`)

- Material 3 design
- Verified facts section with checkmark badges
- Community contributions section
- Floating action button to add facts
- Voting and flagging UI

Usage:
```kotlin
CommunityFactsScreen(
    poi = poi,
    facts = facts,
    userVotes = userVotes,
    userId = userId,
    onVote = { factId, voteType -> viewModel.vote(factId, voteType) },
    onAddFact = { viewModel.addFact() },
    onNavigateBack = { navController.popBackStack() }
)
```

## Integration Steps

### 1. Implement Database Layer

**iOS:**
Create a concrete implementation of `NarrationRepository` using your chosen persistence layer (CoreData, SQLite, Realm, etc.)

**Android:**
Create Room database entities and DAOs:
```kotlin
@Entity(tableName = "poi_narrations")
data class POINarrationEntity(...)

@Dao
interface NarrationDao {
    @Query("SELECT * FROM poi_narrations WHERE poiId = :poiId")
    suspend fun getNarration(poiId: String): POINarrationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(narration: POINarrationEntity)
}
```

### 2. Update ViewModel/Manager

**iOS (AudioTourManager.swift):**
```swift
private let cachedNarrationService: CachedNarrationService

// In startTour method:
let narration = try await cachedNarrationService.getNarration(
    for: poi,
    context: context
)
```

**Android (DiscoverViewModel.kt):**
Already partially integrated. Update `generateTourSummaryNarration` to use:
```kotlin
cachedNarrationService.generateTourSummaryNarration(
    pois = selectedPOIs,
    tourName = null,
    userInterests = userInterests,
    userPreferences = UserPreferences(
        includeUnverifiedFacts = preferences.includeUnverifiedFacts,
        userId = currentUserId
    )
)
```

### 3. Add User Preferences

Add setting for "Include unverified community facts":
- iOS: In Settings screen
- Android: In Settings preferences

### 4. Add Navigation to Community Facts

**iOS:**
In POI detail screen, add button:
```swift
NavigationLink("View Community Facts") {
    CommunityFactsView(poi: poi, ...)
}
```

**Android:**
In POI detail screen, add button:
```kotlin
Button(onClick = { navController.navigate("community_facts/$poiId") }) {
    Text("Community Facts")
}
```

## Regeneration Decision Logic

The `shouldRegenerate()` method implements the intelligent regeneration logic:

```swift
func shouldRegenerate(verifiedFactsCount: Int, unverifiedFactsCount: Int, userWantsUnverified: Bool) -> Bool {
    // Always regenerate if user reported inaccuracy
    if inaccuracyReports > 0 {
        return true
    }

    let hoursSinceRegeneration = Date().timeIntervalSince(lastRegeneratedAt) / 3600
    let hasBeenUsed10Times = usageCount >= 10
    let hasVerifiedFacts = verifiedFactsCount > 0

    // Regenerate if used 10+ times AND has verified facts to include
    if hasBeenUsed10Times && hasVerifiedFacts {
        return true
    }

    // Regenerate if 24+ hours AND (used 10+ times OR has verified facts)
    if hoursSinceRegeneration >= 24 && (hasBeenUsed10Times || hasVerifiedFacts) {
        return true
    }

    // Regenerate if user wants unverified facts and there are new ones
    if userWantsUnverified && unverifiedFactsCount > 0 && !includesUnverifiedFacts {
        return true
    }

    return false
}
```

## Cloud Sync Preparation

The models are designed for eventual cloud sync:
- All IDs are UUIDs/Strings (platform independent)
- All dates are stored as timestamps
- No platform-specific types
- Ready for Firebase, AWS, or custom backend

## Cost Savings Estimate

Assumptions:
- Average POI used in 10 tours
- 1000 POIs in database
- Cost per narration generation: $0.02 (xAI Grok-4)

**Without caching:**
- 10,000 narration generations
- Cost: $200

**With caching:**
- 1,000 initial generations
- 100 regenerations (10% due to new facts/reports)
- Cost: $22

**Savings: ~89%**

## Next Steps

1. **Implement database layer** for both platforms
2. **Add user authentication** to track contributors
3. **Implement cloud sync** for cross-platform sharing
4. **Add moderation tools** for admin review
5. **Analytics dashboard** to track fact quality and narration reuse
6. **Notification system** when your contributed fact gets verified
7. **Gamification** - badges for top contributors

## Files Created

### iOS
- `Sources/AIRoadTripToursCore/Models/POINarration.swift`
- `Sources/AIRoadTripToursCore/Models/UserContributedFact.swift`
- `Sources/AIRoadTripToursCore/Models/FactVote.swift`
- `Sources/AIRoadTripToursCore/NarrationRepository.swift`
- `Sources/AIRoadTripToursServices/CachedNarrationService.swift`
- `Sources/AIRoadTripToursApp/CommunityFactsView.swift`

### Android
- `core/src/main/java/com/airoadtrip/core/models/POINarration.kt`
- `core/src/main/java/com/airoadtrip/core/models/UserContributedFact.kt`
- `core/src/main/java/com/airoadtrip/core/models/FactVote.kt`
- `domain/src/main/java/com/airoadtrip/domain/repository/NarrationRepository.kt`
- `domain/src/main/java/com/airoadtrip/domain/service/CachedNarrationService.kt`
- `app/src/main/java/com/airoadtrip/ui/screens/CommunityFactsScreen.kt`

## Testing Checklist

- [ ] Narration cached on first generation
- [ ] Cached narration reused on subsequent tours
- [ ] Usage count increments correctly
- [ ] Regenerates after 10 uses with verified facts
- [ ] Regenerates after 24 hours
- [ ] Users can submit facts
- [ ] Voting updates fact counts
- [ ] Facts become verified at 10 upvotes
- [ ] Facts hidden after 5 inaccuracy flags
- [ ] Unverified facts optionally included based on user preference
- [ ] Cross-tour POI narration reuse works
