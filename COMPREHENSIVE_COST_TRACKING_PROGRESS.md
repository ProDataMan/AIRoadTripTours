# Comprehensive API Cost Tracking Implementation - Progress Report

## ✅ Completed (Steps 1-3)

### 1. Comprehensive API Service Pricing Configuration ✓

**Files Created:**
- `core/src/main/java/com/airoadtrip/core/models/APIServicePricing.kt` (Android)
- `Sources/AIRoadTripToursCore/Models/APIServicePricing.swift` (iOS)

**Tracks pricing for:**
- **Google Places API**: Search ($0.032), Details ($0.017-0.025), Photos ($0.007)
- **Google Geocoding API**: $0.005 per request
- **Google Directions API**: $0.005 basic, $0.010 with waypoints
- **Google Distance Matrix API**: $0.005 per element
- **Google Maps SDK**: $0.007 per load
- **xAI Grok API**: $5/1M input tokens, $15/1M output tokens (varies by model)
- **Text-to-Speech**: $4-16 per 1M characters (local TTS is free)
- **Cloud Storage**: $0.02 per GB/month

**Models Created:**
- `APIService` enum - All service types
- `APICallCost` - Individual API call tracking
- `CostSummary` - Aggregated cost analytics

### 2. POI Model with Places API Cost Tracking ✓

**File Updated:**
- `core/src/main/java/com/airoadtrip/core/models/POI.kt`

**Added `PlacesAPICost` model:**
```kotlin
data class PlacesAPICost(
    val searchCost: Double = 0.0,     // Cost to find this POI
    val detailsCost: Double = 0.0,    // Cost for place details
    val photosCost: Double = 0.0,     // Cost for photos
    val geocodingCost: Double = 0.0,  // Cost for geocoding
    val lastUpdated: Long
)
```

**Helper methods:**
- `withSearchCost()` - Records search API call
- `withDetailsCost()` - Records details API call with optional fields
- `withPhotosCost(count)` - Records photo fetches
- `withGeocodingCost()` - Records geocoding call

### 3. Tour Model with Navigation Cost Tracking ✓

**File Updated:**
- `core/src/main/java/com/airoadtrip/core/models/Tour.kt`

**Added Models:**
- `NavigationCost` - Tracks directions, distance matrix, geocoding, map loads
- `TourCostBreakdown` - Comprehensive cost breakdown for analytics

**Tour computed properties:**
- `totalCost()` - Sum of all API costs (Places + Navigation + AI)
- `costPerPOI()` - Average cost per POI
- `recommendedPrice()` - 4x margin pricing

**NavigationCost tracking methods:**
- `withDirectionsRequest()` - Records directions API calls
- `withDistanceMatrixRequest(elements)` - Records distance matrix calls
- `withGeocodingRequest(count)` - Records geocoding calls
- `withMapLoads(count)` - Records map SDK loads

## 🔄 In Progress (Step 4)

### 4. Room Database Entities and DAOs

**What Needs to be Done:**

#### A. Create POINarration Entity

**File:** `data/src/main/java/com/airoadtrip/data/database/entities/POINarrationEntity.kt`

```kotlin
@Entity(tableName = "poi_narrations")
data class POINarrationEntity(
    @PrimaryKey val id: String,
    val poiId: String,
    val poiName: String,
    val summaryText: String,
    val detailText: String,
    val summaryAudioURL: String?,
    val detailAudioURL: String?,
    val generatedAt: Long,
    val lastUsedAt: Long,
    val usageCount: Int,
    val lastRegeneratedAt: Long,
    val inaccuracyReports: Int,
    val userRating: Double?,
    val version: Int,
    val includesUnverifiedFacts: Boolean,

    // Cost tracking
    val summaryCost: Double,
    val detailCost: Double,
    val modelUsed: String?,
    val summaryInputTokens: Int,
    val summaryOutputTokens: Int,
    val detailInputTokens: Int,
    val detailOutputTokens: Int,
    val generationDurationSeconds: Double
)
```

#### B. Create POINarrationDao

**File:** `data/src/main/java/com/airoadtrip/data/database/dao/POINarrationDao.kt`

```kotlin
@Dao
interface POINarrationDao {
    @Query("SELECT * FROM poi_narrations WHERE poiId = :poiId LIMIT 1")
    suspend fun getNarrationForPOI(poiId: String): POINarrationEntity?

    @Query("SELECT * FROM poi_narrations ORDER BY generatedAt DESC")
    suspend fun getAllNarrations(): List<POINarrationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(narration: POINarrationEntity)

    @Update
    suspend fun update(narration: POINarrationEntity)

    @Query("UPDATE poi_narrations SET usageCount = usageCount + 1, lastUsedAt = :timestamp WHERE id = :id")
    suspend fun incrementUsageCount(id: String, timestamp: Long)

    @Query("SELECT SUM(summaryCost + detailCost) FROM poi_narrations")
    suspend fun getTotalCost(): Double?

    @Query("SELECT AVG(summaryCost + detailCost) FROM poi_narrations")
    suspend fun getAverageCost(): Double?
}
```

#### C. Create AppDatabase with Migration

**File:** `data/src/main/java/com/airoadtrip/data/database/AppDatabase.kt`

Add migration for new narration tables:

```kotlin
val MIGRATION_X_Y = object : Migration(X, Y) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("""
            CREATE TABLE IF NOT EXISTS poi_narrations (
                id TEXT PRIMARY KEY NOT NULL,
                poiId TEXT NOT NULL,
                poiName TEXT NOT NULL,
                summaryText TEXT NOT NULL,
                detailText TEXT NOT NULL,
                ...
                summaryCost REAL NOT NULL DEFAULT 0.0,
                detailCost REAL NOT NULL DEFAULT 0.0,
                modelUsed TEXT,
                summaryInputTokens INTEGER NOT NULL DEFAULT 0,
                summaryOutputTokens INTEGER NOT NULL DEFAULT 0,
                detailInputTokens INTEGER NOT NULL DEFAULT 0,
                detailOutputTokens INTEGER NOT NULL DEFAULT 0,
                generationDurationSeconds REAL NOT NULL DEFAULT 0.0
            )
        """)

        database.execSQL("CREATE INDEX idx_poi_narrations_poiId ON poi_narrations(poiId)")
    }
}
```

## ⏳ Pending (Steps 5-8)

### 5. Implement Concrete AIService with Token Tracking

**What Needs to be Done:**

Update xAI service implementation to return `AIGenerationResult`:

**File:** `data/src/main/java/com/airoadtrip/data/service/XAIServiceImpl.kt`

```kotlin
override suspend fun generatePOISummaryWithUsage(
    poi: POI,
    distanceFromPrevious: Double?,
    distanceFromStart: Double?,
    sequenceNumber: Int
): Result<AIGenerationResult> {
    val startTime = System.currentTimeMillis()

    try {
        val response = xaiClient.createCompletion(
            model = "grok-beta",
            messages = listOf(Message(role = "user", content = buildPrompt(poi))),
            maxTokens = 500
        )

        val durationSeconds = (System.currentTimeMillis() - startTime) / 1000.0

        return Result.Success(
            AIGenerationResult(
                text = response.choices.first().message.content,
                inputTokens = response.usage.promptTokens,
                outputTokens = response.usage.completionTokens,
                modelUsed = response.model,
                durationSeconds = durationSeconds
            )
        )
    } catch (e: Exception) {
        return Result.Error(e)
    }
}
```

**Key Changes:**
- Parse `usage` object from xAI API response
- Extract `promptTokens` and `completionTokens`
- Track generation duration
- Return `AIGenerationResult` instead of `String`

### 6. Add getAllNarrations Repository Method

**File:** `domain/src/main/java/com/airoadtrip/domain/repository/NarrationRepository.kt`

Add interface method:
```kotlin
suspend fun getAllNarrations(): Result<List<POINarration>>
suspend fun getCostSummary(startDate: Long, endDate: Long): Result<CostSummary>
```

**File:** `data/src/main/java/com/airoadtrip/data/repository/NarrationRepositoryImpl.kt`

Implement:
```kotlin
override suspend fun getAllNarrations(): Result<List<POINarration>> {
    return try {
        val entities = narrationDao.getAllNarrations()
        Result.Success(entities.map { it.toDomain() })
    } catch (e: Exception) {
        Result.Error(e)
    }
}
```

### 7. Wire Admin Analytics Navigation

**Android Navigation:**

**File:** `app/src/main/java/com/airoadtrip/ui/navigation/AppNavigation.kt`

Add route:
```kotlin
composable("admin_analytics") {
    val viewModel: AdminViewModel = hiltViewModel()
    val narrations by viewModel.allNarrations.collectAsState()

    AdminCostAnalyticsScreen(
        narrations = narrations,
        onNavigateBack = { navController.popBackStack() }
    )
}
```

**Create AdminViewModel:**

**File:** `app/src/main/java/com/airoadtrip/ui/viewmodels/AdminViewModel.kt`

```kotlin
@HiltViewModel
class AdminViewModel @Inject constructor(
    private val narrationRepository: NarrationRepository
) : ViewModel() {

    val allNarrations: StateFlow<List<POINarration>> = flow {
        when (val result = narrationRepository.getAllNarrations()) {
            is Result.Success -> emit(result.data)
            else -> emit(emptyList())
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )
}
```

**Update ProfileScreen callback:**

Already added in ProfileScreen.kt line 22 - just needs navigation connection:
```kotlin
onNavigateToAdminAnalytics = { navController.navigate("admin_analytics") }
```

### 8. Update Admin Analytics with All Cost Types

**File:** `app/src/main/java/com/airoadtrip/ui/screens/AdminCostAnalyticsScreen.kt`

**Current State:** Only shows AI narration costs

**Needs:** Add sections for:
- Places API costs (search, details, photos)
- Navigation costs (directions, distance matrix, geocoding)
- Maps SDK costs
- Total cost breakdown by service type

**Enhancement:**

```kotlin
// Add to AdminCostAnalyticsScreen
val totalPlacesCost = tours.sumOf { tour ->
    tour.pois.sumOf { it.placesApiCost.totalCost }
}

val totalNavigationCost = tours.sumOf { it.navigationCost.totalCost }

val totalAICost = narrations.sumOf { it.totalCost }

// Add new sections:
Section("Places API Costs") {
    CostRow("POI Search", totalSearchCost)
    CostRow("Place Details", totalDetailsCost)
    CostRow("Photos", totalPhotosCost)
}

Section("Navigation Costs") {
    CostRow("Directions", totalDirectionsCost)
    CostRow("Distance Matrix", totalDistanceMatrixCost)
    CostRow("Geocoding", totalGeocodingCost)
}
```

## 📊 Cost Tracking Usage Examples

### Example 1: Tracking Places API Costs

```kotlin
// When fetching POI from Places API
val poi = placesService.searchNearby(location, radius)
    .copy(placesApiCost = PlacesAPICost().withSearchCost())

// When fetching place details
val detailedPOI = placesService.getPlaceDetails(poi.id)
    .copy(placesApiCost = poi.placesApiCost.withDetailsCost(
        includeContact = true,
        includeAtmosphere = true
    ))

// When fetching photos
val poiWithPhotos = poi.copy(
    placesApiCost = poi.placesApiCost.withPhotosCost(photoCount = 3)
)

// Total Places API cost for this POI
println("Places API cost: $${poiWithPhotos.placesApiCost.totalCost}")
```

### Example 2: Tracking Navigation Costs

```kotlin
// When calculating route
var navigationCost = NavigationCost()

// Get directions
val directions = directionsService.getDirections(origin, destination, waypoints)
navigationCost = navigationCost.withDirectionsRequest(hasWaypoints = true)

// Optimize route with distance matrix
navigationCost = navigationCost.withDistanceMatrixRequest(elements = pois.size * pois.size)

// Reverse geocode for addresses
navigationCost = navigationCost.withGeocodingRequest(count = pois.size)

// Create tour with costs
val tour = Tour(
    id = UUID.randomUUID().toString(),
    name = "My Tour",
    pois = pois,
    navigationCost = navigationCost
)

println("Navigation cost: $${tour.navigationCost.totalCost}")
println("Total tour cost: $${tour.totalCost()}")
println("Recommended price: $${tour.recommendedPrice()}")
```

### Example 3: Admin Analytics

```kotlin
// Get all narrations and tours
val narrations = narrationRepository.getAllNarrations()
val tours = tourRepository.getAllTours()

// Calculate comprehensive costs
val totalAICost = narrations.sumOf { it.totalCost }
val totalPlacesCost = tours.flatMap { it.pois }.sumOf { it.placesApiCost.totalCost }
val totalNavigationCost = tours.sumOf { it.navigationCost.totalCost }

val totalCost = totalAICost + totalPlacesCost + totalNavigationCost

println("Total AI Cost: $$totalAICost")
println("Total Places Cost: $$totalPlacesCost")
println("Total Navigation Cost: $$totalNavigationCost")
println("Grand Total: $$totalCost")
println("Recommended pricing (4x margin): $${totalCost * 4}")
```

## 💰 Pricing Strategy Based on Actual Costs

### Cost Breakdown Example (10-POI Tour)

```
Places API Costs:
- Search (10 POIs × $0.032) = $0.32
- Details (10 POIs × $0.025) = $0.25
- Photos (30 photos × $0.007) = $0.21
Subtotal: $0.78

Navigation Costs:
- Directions (1 request) = $0.01
- Distance Matrix (100 elements) = $0.50
- Geocoding (10 addresses) = $0.05
Subtotal: $0.56

AI Narration Costs:
- Summaries (10 × $0.0125) = $0.125
- Details (10 × $0.0487) = $0.487
Subtotal: $0.61

TOTAL COST: $1.95
4x MARGIN PRICE: $7.80
Recommended Retail: $9.99
```

### Pricing Tiers

**Free Tier:**
- 3 tours/month
- Avg cost: $1.95 × 3 = $5.85/month
- Acceptable loss leader for user acquisition

**Premium Tier ($14.99/month):**
- Unlimited tours
- Break-even at ~8 tours/month
- Profitable at 10+ tours/month

**Pay-Per-Tour:**
- 5-POI tour: $4.99 (cost: ~$1.00, margin: 4.99x)
- 10-POI tour: $9.99 (cost: ~$1.95, margin: 5.12x)
- 20-POI tour: $14.99 (cost: ~$3.80, margin: 3.94x)

## 📈 Success Metrics

Once fully implemented, track:

1. **Average Cost Per Tour** - Target: < $2.00
2. **Average Cost Per POI** - Target: < $0.20
3. **Cache Hit Rate** - Target: > 85%
4. **Total Monthly API Spend** - Set alerts
5. **Revenue Per User** - Target: 4x average cost

## 🎯 Next Steps Priority

1. **HIGH PRIORITY:** Implement Room database entities and DAOs
2. **HIGH PRIORITY:** Update xAI service to return token usage
3. **MEDIUM PRIORITY:** Wire navigation for admin analytics
4. **MEDIUM PRIORITY:** Enhance analytics screen with all cost types
5. **LOW PRIORITY:** Add cost alerts and monitoring

## 📝 Files Modified Summary

**Created (6 files):**
- `APIServicePricing.kt` / `.swift` (2 files)
- `AIModelPricing.kt` / `.swift` (already created - 2 files)
- `AdminCostAnalyticsScreen.kt` (already created - 1 file)
- `AdminCostAnalyticsView.swift` (already created - 1 file)

**Modified (7 files):**
- `POI.kt` - Added `PlacesAPICost` tracking
- `POINarration.kt` / `.swift` - Added cost tracking fields (2 files)
- `Tour.kt` - Added `NavigationCost` and `TourCostBreakdown`
- `AIService.kt` - Added `*WithUsage()` methods
- `CachedNarrationService.kt` / `.swift` - Updated to track costs (2 files)
- `ProfileScreen.kt` - Added admin menu item
- `UserProfile.kt` - Added `isAdmin` flag

**Pending Creation:**
- POINarrationEntity.kt
- POINarrationDao.kt
- AppDatabase migration
- XAIServiceImpl.kt updates
- NarrationRepositoryImpl updates
- AdminViewModel.kt
- Navigation route updates
