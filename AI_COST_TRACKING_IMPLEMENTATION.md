# AI Narration Cost Tracking Implementation

## Overview

This implementation adds comprehensive cost tracking for AI-generated narrations across both iOS and Android platforms. The system tracks token usage and calculates costs based on AI model pricing, enabling accurate cost analysis and pricing strategy decisions.

**Business Goal:** Track AI generation costs to ensure 4x profit margin when charging customers in the future.

## Key Features

1. **Per-Narration Cost Tracking** - Track costs for both summary and detailed narrations
2. **Token Usage Monitoring** - Record input/output tokens for each generation
3. **Model Pricing Configuration** - Configurable pricing for different xAI models
4. **Admin Analytics Dashboard** - View costs, usage patterns, and recommended pricing
5. **Performance Metrics** - Track generation duration for optimization

## Database Schema Changes

### POINarration Model Updates

Both iOS (`POINarration.swift`) and Android (`POINarration.kt`) now include:

```swift
// Cost tracking (in USD)
public var summaryCost: Double       // Cost to generate summary
public var detailCost: Double        // Cost to generate detailed narration
public var modelUsed: String?        // AI model name (e.g., "grok-beta")

// Token usage
public var summaryInputTokens: Int
public var summaryOutputTokens: Int
public var detailInputTokens: Int
public var detailOutputTokens: Int

// Performance tracking
public var generationDurationSeconds: TimeInterval

// Computed properties
public var totalCost: Double         // summaryCost + detailCost
public var totalTokens: Int          // Sum of all tokens
public var costPerToken: Double      // totalCost / totalTokens
```

### UserProfile Model Updates

Added admin access control:

```kotlin
// Android UserProfile.kt
@Json(name = "isAdmin") val isAdmin: Boolean = false
```

## AI Model Pricing Configuration

### Pricing Structure

Created `AIModelPricing` models for both platforms with configurable pricing:

**iOS:** `Sources/AIRoadTripToursCore/Models/AIModelPricing.swift`
**Android:** `core/src/main/java/com/airoadtrip/core/models/AIModelPricing.kt`

```swift
// Current xAI pricing (as of 2025)
"grok-beta":
  - Input: $5 per 1M tokens
  - Output: $15 per 1M tokens

"grok-2-latest":
  - Input: $5 per 1M tokens
  - Output: $15 per 1M tokens

"grok-2-1212": (cheaper model)
  - Input: $2 per 1M tokens
  - Output: $10 per 1M tokens
```

### AIGenerationResult

New model for tracking generation results:

```swift
struct AIGenerationResult {
    let text: String
    let inputTokens: Int
    let outputTokens: Int
    let modelUsed: String
    let durationSeconds: TimeInterval
    var cost: Double // Auto-calculated
}
```

## Service Updates

### Enhanced AIService Interface (Android)

Added cost-tracking methods to `AIService.kt`:

```kotlin
// New methods that return token usage
suspend fun generatePOISummaryWithUsage(...): Result<AIGenerationResult>
suspend fun generatePOINarrationWithUsage(...): Result<AIGenerationResult>
suspend fun generateCompletionWithUsage(...): Result<AIGenerationResult>
```

### CachedNarrationService Updates (Android)

Updated `generateNarration()` method in `CachedNarrationService.kt:145-229`:

1. Tracks generation start/end time
2. Uses `*WithUsage()` methods to get token counts
3. Calculates costs using `AIModelPricing.getPricing()`
4. Stores all cost/token data in POINarration
5. Logs cost summary for debugging

Example log output:
```
Generated narration for Grand Canyon:
Summary cost: $0.0125, Detail cost: $0.0487, Total: $0.0612, Duration: 4.23s
```

## Admin Analytics Screens

### Android: AdminCostAnalyticsScreen.kt

Location: `app/src/main/java/com/airoadtrip/ui/screens/AdminCostAnalyticsScreen.kt`

**Features:**
- **Cost Summary Card**
  - Total cost across all narrations
  - Total narrations count
  - Average cost per narration
  - Total tokens used
  - Average tokens per narration
  - **Recommended pricing (4x margin)**

- **Model Usage Distribution**
  - Shows cost breakdown by AI model
  - Narration count per model
  - Total cost per model

- **Top 10 Most Expensive Narrations**
  - Narration name and total cost
  - Summary vs detail cost breakdown
  - Token usage (input/output)
  - Model used
  - Usage count and version

### iOS: AdminCostAnalyticsView.swift

Location: `Sources/AIRoadTripToursApp/AdminCostAnalyticsView.swift`

**Features:** (Same as Android)
- Cost summary with 4x margin recommendation
- Model usage statistics
- Most expensive narrations list

**Design:**
- Red warning banner indicating "Admin Only"
- Currency formatting with USD symbol
- Sorted by cost descending
- Empty state for no data

## Integration Steps

### 1. Update AI Service Implementation

The AI service implementation needs to be updated to return `AIGenerationResult` instead of just `String`. This requires:

**Android:** Update the concrete implementation (likely in `data` module) to:
1. Parse token usage from xAI API response
2. Track generation duration
3. Return `AIGenerationResult` with all metrics

Example:
```kotlin
override suspend fun generatePOISummaryWithUsage(...): Result<AIGenerationResult> {
    val startTime = System.currentTimeMillis()

    // Call xAI API
    val response = xaiClient.generateCompletion(prompt)

    val durationSeconds = (System.currentTimeMillis() - startTime) / 1000.0

    return Result.Success(
        AIGenerationResult(
            text = response.text,
            inputTokens = response.usage.inputTokens,
            outputTokens = response.usage.outputTokens,
            modelUsed = response.model,
            durationSeconds = durationSeconds
        )
    )
}
```

### 2. Add Navigation to Admin Screen

**Android:** Update navigation graph to include admin analytics:

```kotlin
// In AppNavigation.kt or similar
composable("admin_analytics") {
    val narrations = viewModel.getAllNarrations() // From repository
    AdminCostAnalyticsScreen(
        narrations = narrations,
        onNavigateBack = { navController.popBackStack() }
    )
}

// In ProfileScreen callback
onNavigateToAdminAnalytics = {
    navController.navigate("admin_analytics")
}
```

**iOS:** Add navigation link in settings or profile:

```swift
if userIsAdmin {
    NavigationLink("Cost Analytics (Admin)") {
        AdminCostAnalyticsView(narrations: narrations)
    }
}
```

### 3. Implement Database Queries

Add repository method to fetch all narrations for analytics:

```kotlin
// NarrationRepository interface
suspend fun getAllNarrations(): Result<List<POINarration>>

// Implementation
override suspend fun getAllNarrations(): Result<List<POINarration>> {
    return try {
        val narrations = narrationDao.getAllNarrations()
        Result.Success(narrations.map { it.toDomain() })
    } catch (e: Exception) {
        Result.Error(e)
    }
}
```

### 4. Set Admin Flag for Testing

**For development/testing**, manually set a user as admin:

```kotlin
// Android - Update user profile
val profile = userProfile.copy(isAdmin = true)
userProfileRepository.saveProfile(profile)

// Or via preferences/settings
viewModel.setAdminStatus(true)
```

**For production**, admin status would be:
- Set via backend API during user creation
- Controlled through admin dashboard
- Synced from cloud authentication system

## Usage Example

### Generating Narration with Cost Tracking

```kotlin
// Android
val narration = cachedNarrationService.getNarration(
    poi = poi,
    context = NarrationContext(...),
    userPreferences = UserPreferences(...)
)

// Narration now contains:
println("Cost: ${narration.totalCost}")           // $0.0612
println("Tokens: ${narration.totalTokens}")        // 1150
println("Model: ${narration.modelUsed}")           // "grok-beta"
println("Duration: ${narration.generationDurationSeconds}s")  // 4.23s
```

### Viewing Analytics

1. **User must be admin** (UserProfile.isAdmin = true)
2. **Navigate to Profile Screen**
3. **See "Cost Analytics (Admin)" menu item** (only visible to admins)
4. **Click to view comprehensive cost analysis**

### Interpreting Results

**Example Output:**

```
Cost Summary
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
Total Cost:              $45.67
Total Narrations:        750
Average Cost:            $0.0609
Total Tokens:            862,500
Avg Tokens/Narration:    1,150

Recommended minimum price (4x margin):
$0.24 per POI narration
```

This means:
- You've spent $45.67 on AI generation
- To maintain 4x margin, charge at least $0.24 per narration
- For a 5-POI tour, charge minimum **$1.20**
- For a 10-POI tour, charge minimum **$2.40**

## Cost Optimization Strategies

### 1. Aggressive Caching
- Narrations are reused up to 10 times before regeneration
- Saves ~89% in AI costs (as documented in narration caching implementation)

### 2. Model Selection
- Use `grok-2-1212` for simpler narrations (60% cheaper)
- Reserve `grok-beta` for premium/detailed narrations

### 3. Token Optimization
- Limit community fact inclusion to top 5 verified facts
- Use concise prompts while maintaining quality
- Implement prompt templates to reduce input tokens

### 4. Batch Processing
- Generate tour summaries once when tour is created
- Generate detail narrations in background
- Cache audio files to avoid regeneration

## Pricing Strategy Recommendations

Based on cost analysis:

**Freemium Model:**
- Free tier: 10 tours/month (avg $0.60 cost)
- Premium: Unlimited ($9.99/month covers ~164 tours)

**Pay-Per-Tour:**
- 5-POI tour: $2.99 (cost: $0.30, profit: $2.69, margin: 8.97x)
- 10-POI tour: $4.99 (cost: $0.61, profit: $4.38, margin: 7.18x)
- 20-POI tour: $7.99 (cost: $1.22, profit: $6.77, margin: 5.55x)

**Enterprise:**
- Custom pricing for high-volume users
- API access for integration
- Dedicated model instances

## Monitoring and Alerts

### Key Metrics to Track

1. **Average Cost Per Narration** - Should stay below $0.10
2. **Total Monthly Spend** - Set budget alerts
3. **Cost Per Active User** - Target < $1/month
4. **Cache Hit Rate** - Should be > 85%

### Alert Thresholds

```
⚠️ Warning if:
- Average cost > $0.10 per narration
- Monthly spend > $500
- Cache hit rate < 75%

🚨 Critical if:
- Average cost > $0.20 per narration
- Monthly spend > $1000
- Single narration > $1.00
```

## Files Created

### iOS (2 files)
- `Sources/AIRoadTripToursCore/Models/AIModelPricing.swift` - Pricing configuration
- `Sources/AIRoadTripToursApp/AdminCostAnalyticsView.swift` - Admin analytics UI

### Android (2 files)
- `core/src/main/java/com/airoadtrip/core/models/AIModelPricing.kt` - Pricing configuration
- `app/src/main/java/com/airoadtrip/ui/screens/AdminCostAnalyticsScreen.kt` - Admin analytics UI

### Files Modified

**iOS (1 file):**
- `Sources/AIRoadTripToursCore/Models/POINarration.swift` - Added cost tracking fields

**Android (4 files):**
- `core/src/main/java/com/airoadtrip/core/models/POINarration.kt` - Added cost tracking fields
- `core/src/main/java/com/airoadtrip/core/models/UserProfile.kt` - Added isAdmin flag
- `domain/src/main/java/com/airoadtrip/domain/repository/AIService.kt` - Added *WithUsage methods
- `domain/src/main/java/com/airoadtrip/domain/service/CachedNarrationService.kt` - Updated to track costs
- `app/src/main/java/com/airoadtrip/ui/screens/ProfileScreen.kt` - Added admin menu item

## Next Steps

1. **Implement AI Service Token Tracking**
   - Update xAI API client to parse token usage from responses
   - Implement `*WithUsage()` methods in concrete AIService implementation

2. **Database Persistence**
   - Create Room database migration for new POINarration fields
   - Implement `getAllNarrations()` query for analytics

3. **Navigation Wiring**
   - Add admin analytics route to navigation graph
   - Connect ProfileScreen callback to navigation

4. **Testing**
   - Test cost calculation accuracy
   - Verify admin access control
   - Validate currency formatting

5. **Production Setup**
   - Configure admin user management
   - Set up cost monitoring alerts
   - Implement pricing tier system

## Security Considerations

- **Admin Access Control:** Only users with `isAdmin = true` can view cost data
- **Sensitive Data:** Cost information is business-critical, ensure proper access control
- **API Keys:** Keep xAI API keys secure, never expose in client code
- **Rate Limiting:** Monitor API usage to prevent cost overruns from abuse

## Support and Maintenance

### Updating Pricing

To update AI model pricing:

1. Edit `AIModelPricing.swift` or `AIModelPricing.kt`
2. Update the `models` dictionary with new prices
3. Rebuild and deploy

### Adding New Models

```swift
// Add to AIModelPricing.models
"new-model-name": AIModelPricing(
    modelName: "new-model-name",
    inputPricePerMillionTokens: 3.00,
    outputPricePerMillionTokens: 9.00
)
```

### Debugging Cost Issues

If costs seem incorrect:
1. Check `modelUsed` field matches pricing configuration
2. Verify token counts from AI service response
3. Review logs for generation errors
4. Confirm currency calculations use correct rates
