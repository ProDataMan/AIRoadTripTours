# Android Architecture

## Architecture Pattern
**MVVM (Model-View-ViewModel)** with Jetpack Compose and Kotlin Coroutines

## Module Structure

```
AIRoadTripToursAndroid/
├── app/                              # Main application module
│   ├── src/main/
│   │   ├── java/com/airoadtrip/
│   │   │   ├── MainActivity.kt
│   │   │   ├── AIRoadTripApp.kt      # Application class
│   │   │   ├── di/                    # Dependency injection
│   │   │   │   ├── AppModule.kt
│   │   │   │   ├── NetworkModule.kt
│   │   │   │   └── RepositoryModule.kt
│   │   │   ├── ui/                    # Composable views
│   │   │   │   ├── screens/
│   │   │   │   │   ├── DiscoverScreen.kt
│   │   │   │   │   ├── TourScreen.kt
│   │   │   │   │   ├── MapScreen.kt
│   │   │   │   │   ├── OnboardingScreen.kt
│   │   │   │   │   └── ProfileScreen.kt
│   │   │   │   ├── components/
│   │   │   │   │   ├── POICard.kt
│   │   │   │   │   ├── CategoryFilterChip.kt
│   │   │   │   │   └── TourControls.kt
│   │   │   │   └── theme/
│   │   │   │       ├── Color.kt
│   │   │   │       ├── Theme.kt
│   │   │   │       └── Type.kt
│   │   │   ├── viewmodels/
│   │   │   │   ├── DiscoverViewModel.kt
│   │   │   │   ├── TourViewModel.kt
│   │   │   │   └── ProfileViewModel.kt
│   │   │   ├── navigation/
│   │   │   │   └── AppNavigation.kt
│   │   │   └── utils/
│   │   │       ├── LocationHelper.kt
│   │   │       └── Extensions.kt
│   │   ├── res/
│   │   └── AndroidManifest.xml
│   └── build.gradle.kts
│
├── core/                             # Shared models and utilities
│   ├── src/main/java/com/airoadtrip/core/
│   │   ├── models/
│   │   │   ├── POI.kt
│   │   │   ├── POIImage.kt
│   │   │   ├── Narration.kt
│   │   │   ├── Tour.kt
│   │   │   ├── UserProfile.kt
│   │   │   ├── UserInterest.kt
│   │   │   ├── TourHistory.kt
│   │   │   └── WeatherData.kt
│   │   ├── extensions/
│   │   │   ├── StringExtensions.kt
│   │   │   └── DateExtensions.kt
│   │   └── utils/
│   │       ├── Constants.kt
│   │       └── Result.kt
│   └── build.gradle.kts
│
├── data/                             # Data layer (repositories, API clients)
│   ├── src/main/java/com/airoadtrip/data/
│   │   ├── repository/
│   │   │   ├── POIRepository.kt
│   │   │   ├── ImageRepository.kt
│   │   │   ├── TourRepository.kt
│   │   │   └── UserRepository.kt
│   │   ├── remote/                    # API services
│   │   │   ├── YelpApiService.kt
│   │   │   ├── WikipediaApiService.kt
│   │   │   ├── WeatherApiService.kt
│   │   │   ├── NewsApiService.kt
│   │   │   └── GooglePlacesService.kt
│   │   ├── local/                     # Local storage
│   │   │   ├── dao/
│   │   │   │   ├── POIDao.kt
│   │   │   │   ├── TourDao.kt
│   │   │   │   └── CacheDao.kt
│   │   │   ├── database/
│   │   │   │   └── AppDatabase.kt
│   │   │   └── preferences/
│   │   │       └── UserPreferences.kt
│   │   └── cache/
│   │       ├── ImageDiskCache.kt
│   │       └── DataCache.kt
│   └── build.gradle.kts
│
├── domain/                           # Business logic layer
│   ├── src/main/java/com/airoadtrip/domain/
│   │   ├── usecases/
│   │   │   ├── SearchPOIsUseCase.kt
│   │   │   ├── GetPOIImagesUseCase.kt
│   │   │   ├── GenerateNarrationUseCase.kt
│   │   │   ├── StartTourUseCase.kt
│   │   │   └── TrackLocationUseCase.kt
│   │   └── service/
│   │       ├── AudioTourManager.kt
│   │       ├── ProximityMonitor.kt
│   │       ├── NarrationService.kt
│   │       └── LocationService.kt
│   └── build.gradle.kts
│
├── settings.gradle.kts
└── build.gradle.kts
```

## Key Design Patterns

### 1. Coroutine-Based Concurrency
- All async operations use Kotlin Coroutines
- Structured concurrency with proper scope management
- Flow for reactive data streams
- Examples: API calls, location updates, database operations

### 2. Repository Pattern
- Single source of truth for data access
- Abstracts data sources (network, database, cache)
- ViewModel depends on repository, not direct API

### 3. Multi-Tier Caching
```
Memory (LruCache) → Room Database → Disk (File) → Network (APIs)
```

### 4. Dependency Injection with Hilt
- Constructor injection for testability
- Scoped instances (Singleton, ViewModelScoped)
- Module-based configuration

### 5. State Management with StateFlow
- ViewModels expose StateFlow for UI state
- Compose observes StateFlow with collectAsState()
- Unidirectional data flow

## Data Flow

```
User Action (Composable)
    ↓
ViewModel.handleAction()
    ↓
UseCase (Business Logic)
    ↓
Repository (Data Access)
    ↓
Cache Check (Memory/Database)
    ↓
Network Request (if cache miss)
    ↓
Update Cache
    ↓
Emit StateFlow
    ↓
Recompose UI
```

## Technology Stack

### UI Layer
- **Jetpack Compose** - Modern declarative UI
- **Material Design 3** - Design system
- **Coil** - Image loading with caching
- **Accompanist** - Compose utilities (permissions, navigation)

### ViewModel Layer
- **Jetpack ViewModel** - Lifecycle-aware state management
- **StateFlow/SharedFlow** - Reactive state and events
- **Saved State** - Process death recovery

### Data Layer
- **Retrofit** - REST API client
- **OkHttp** - HTTP client with interceptors
- **Moshi** - JSON parsing
- **Room** - Local SQLite database
- **DataStore** - Key-value storage (replaces SharedPreferences)

### Location and Sensors
- **Google Play Services Location** - Fused location provider
- **Activity Recognition** - Detect driving vs stopped

### Audio
- **Android TextToSpeech** - Voice synthesis
- **MediaPlayer** - Audio playback (if pre-generated audio)

### Dependency Injection
- **Hilt** - Compile-time DI framework

### Testing
- **JUnit 4** - Unit testing
- **Mockk** - Mocking framework
- **Turbine** - Flow testing
- **Compose UI Test** - UI testing

### Build and Configuration
- **Gradle Kotlin DSL** - Build scripts
- **Version Catalogs** - Dependency management
- **BuildSrc** - Shared build logic

## Core Components

### 1. DiscoverViewModel

```kotlin
@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val searchPOIsUseCase: SearchPOIsUseCase,
    private val locationService: LocationService
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    fun searchPOIs(latitude: Double, longitude: Double, radius: Double) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            searchPOIsUseCase(latitude, longitude, radius)
                .onSuccess { pois ->
                    _uiState.update {
                        it.copy(pois = pois, isLoading = false)
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(error = error.message, isLoading = false)
                    }
                }
        }
    }
}

data class DiscoverUiState(
    val pois: List<POI> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val selectedCategories: Set<POICategory> = emptySet()
)
```

### 2. POIRepository

```kotlin
class POIRepository @Inject constructor(
    private val poiDao: POIDao,
    private val apiService: POIApiService,
    private val diskCache: DataCache,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    fun searchPOIs(
        latitude: Double,
        longitude: Double,
        radius: Double
    ): Flow<Result<List<POI>>> = flow {
        // Check cache first
        val cached = poiDao.searchNearby(latitude, longitude, radius)
        if (cached.isNotEmpty()) {
            emit(Result.success(cached))
        }

        // Fetch from network
        try {
            val response = apiService.searchPOIs(latitude, longitude, radius)
            val pois = response.toPOIs()

            // Update database
            poiDao.insertAll(pois)

            emit(Result.success(pois))
        } catch (e: Exception) {
            if (cached.isEmpty()) {
                emit(Result.failure(e))
            }
        }
    }.flowOn(ioDispatcher)
}
```

### 3. ImageRepository with Multi-Source Fallback

```kotlin
class ImageRepository @Inject constructor(
    private val wikiService: WikipediaApiService,
    private val yelpService: YelpApiService,
    private val googleService: GooglePlacesService,
    private val diskCache: ImageDiskCache
) {
    suspend fun getImages(poi: POI, limit: Int = 3): Result<List<POIImage>> {
        // Check disk cache
        diskCache.getImages(poi.id)?.let {
            return Result.success(it)
        }

        // Try Wikipedia (FREE)
        wikiService.fetchImages(poi.name).onSuccess { images ->
            if (images.isNotEmpty()) {
                diskCache.saveImages(poi.id, images)
                return Result.success(images)
            }
        }

        // Try Yelp (FREE, 5000/day)
        yelpService.fetchImages(poi).onSuccess { images ->
            if (images.isNotEmpty()) {
                diskCache.saveImages(poi.id, images)
                return Result.success(images)
            }
        }

        // Last resort: Google Places (PAID)
        return googleService.fetchImages(poi).also { result ->
            result.getOrNull()?.let { images ->
                diskCache.saveImages(poi.id, images)
            }
        }
    }
}
```

### 4. AudioTourManager

```kotlin
class AudioTourManager @Inject constructor(
    private val textToSpeech: TextToSpeech,
    private val narrationService: NarrationService,
    private val proximityMonitor: ProximityMonitor
) {
    private val _tourState = MutableStateFlow(TourState.Idle)
    val tourState: StateFlow<TourState> = _tourState.asStateFlow()

    fun startTour(tour: Tour) = viewModelScope.launch {
        _tourState.value = TourState.Active(tour)

        // Start proximity monitoring
        proximityMonitor.startMonitoring(tour.pois)
            .collect { event ->
                when (event) {
                    is ProximityEvent.Approaching -> playNarration(event.poi, NarrationType.TEASER)
                    is ProximityEvent.Detailed -> playNarration(event.poi, NarrationType.DETAILED)
                    is ProximityEvent.Arrival -> playNarration(event.poi, NarrationType.ARRIVAL)
                }
            }
    }

    private suspend fun playNarration(poi: POI, type: NarrationType) {
        val narration = narrationService.generateNarration(poi, type)
        textToSpeech.speak(
            narration.text,
            TextToSpeech.QUEUE_ADD,
            null,
            narration.id
        )
    }
}

sealed class TourState {
    object Idle : TourState()
    data class Active(val tour: Tour) : TourState()
    data class Paused(val tour: Tour) : TourState()
}
```

### 5. ProximityMonitor

```kotlin
@Singleton
class ProximityMonitor @Inject constructor(
    private val locationService: LocationService
) {
    fun startMonitoring(pois: List<POI>): Flow<ProximityEvent> = flow {
        locationService.locationUpdates.collect { location ->
            pois.forEach { poi ->
                val distance = calculateDistance(location, poi.location)
                val speed = location.speed // m/s
                val eta = if (speed > 0) distance / speed else 0.0

                when {
                    eta in 180.0..300.0 -> emit(ProximityEvent.Approaching(poi))
                    eta in 60.0..120.0 -> emit(ProximityEvent.Detailed(poi))
                    distance < 50.0 -> emit(ProximityEvent.Arrival(poi))
                }
            }
        }
    }
}

sealed class ProximityEvent {
    data class Approaching(val poi: POI) : ProximityEvent()
    data class Detailed(val poi: POI) : ProximityEvent()
    data class Arrival(val poi: POI) : ProximityEvent()
}
```

### 6. ImageDiskCache

```kotlin
class ImageDiskCache @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val cacheDir = File(context.cacheDir, "poi_images")
    private val maxCacheAge = 30L * 24 * 60 * 60 * 1000 // 30 days

    init {
        cacheDir.mkdirs()
    }

    fun getImages(poiId: String): List<POIImage>? {
        val metadataFile = File(cacheDir, "$poiId.json")
        if (!metadataFile.exists()) return null

        val metadata = Moshi.Builder().build()
            .adapter<List<POIImage>>()
            .fromJson(metadataFile.readText())

        // Check if expired
        val age = System.currentTimeMillis() - metadataFile.lastModified()
        if (age > maxCacheAge) {
            deleteImages(poiId)
            return null
        }

        return metadata
    }

    suspend fun saveImages(poiId: String, images: List<POIImage>) = withContext(Dispatchers.IO) {
        val metadataFile = File(cacheDir, "$poiId.json")
        val json = Moshi.Builder().build()
            .adapter<List<POIImage>>()
            .toJson(images)

        metadataFile.writeText(json)

        // Download and cache actual images
        images.forEachIndexed { index, image ->
            downloadImage(image.url, poiId, index)
        }
    }

    private suspend fun downloadImage(url: String, poiId: String, index: Int) {
        val imageFile = File(cacheDir, "${poiId}_$index.jpg")
        // Use Coil to download and save
    }
}
```

## Room Database Schema

### POI Entity

```kotlin
@Entity(tableName = "pois")
data class POIEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val description: String?,
    val tags: String, // JSON array
    val createdAt: Long,
    val updatedAt: Long
)

@Dao
interface POIDao {
    @Query("""
        SELECT * FROM pois
        WHERE (:latitude - latitude) * (:latitude - latitude) +
              (:longitude - longitude) * (:longitude - longitude) < :radiusSquared
    """)
    suspend fun searchNearby(
        latitude: Double,
        longitude: Double,
        radiusSquared: Double
    ): List<POIEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(pois: List<POIEntity>)
}
```

### Cache Entity

```kotlin
@Entity(tableName = "cache")
data class CacheEntity(
    @PrimaryKey val key: String,
    val data: String, // JSON
    val timestamp: Long,
    val expiresAt: Long
)
```

## Dependency Injection with Hilt

### AppModule

```kotlin
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "airoadtrip_db"
        ).build()
    }

    @Provides
    fun providePOIDao(database: AppDatabase): POIDao {
        return database.poiDao()
    }
}
```

### NetworkModule

```kotlin
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .addHeader("User-Agent", "AIRoadTripTours/1.0 (Android)")
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl("https://api.example.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideYelpService(): YelpApiService {
        return Retrofit.Builder()
            .baseUrl("https://api.yelp.com/v3/")
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .addHeader("Authorization", "Bearer ${BuildConfig.YELP_API_KEY}")
                    .build()
                chain.proceed(request)
            }
            .build()
            .create(YelpApiService::class.java)
    }
}
```

## Jetpack Compose UI

### DiscoverScreen

```kotlin
@Composable
fun DiscoverScreen(
    viewModel: DiscoverViewModel = hiltViewModel(),
    onPOIClick: (POI) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Discover") },
                actions = {
                    IconButton(onClick = { viewModel.refreshLocation() }) {
                        Icon(Icons.Default.MyLocation, "My Location")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Category filters
            CategoryFilterRow(
                selectedCategories = uiState.selectedCategories,
                onCategoryToggle = viewModel::toggleCategory
            )

            // POI list
            if (uiState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            } else {
                LazyColumn {
                    items(uiState.pois) { poi ->
                        POICard(
                            poi = poi,
                            onClick = { onPOIClick(poi) }
                        )
                    }
                }
            }
        }
    }
}
```

### POICard Composable

```kotlin
@Composable
fun POICard(
    poi: POI,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
            .clickable(onClick = onClick)
    ) {
        Column {
            // Image with Coil
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(poi.imageUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = poi.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                contentScale = ContentScale.Crop
            )

            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = poi.name,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "${poi.distance} miles",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
```

## Testing Strategy

### Unit Tests

```kotlin
@Test
fun `searchPOIs returns cached results first`() = runTest {
    // Given
    val cachedPOIs = listOf(testPOI1, testPOI2)
    coEvery { poiDao.searchNearby(any(), any(), any()) } returns cachedPOIs

    // When
    val result = repository.searchPOIs(37.7749, -122.4194, 25.0).first()

    // Then
    assertTrue(result.isSuccess)
    assertEquals(cachedPOIs, result.getOrNull())
    verify(exactly = 0) { apiService.searchPOIs(any(), any(), any()) }
}
```

### ViewModel Tests

```kotlin
@Test
fun `searchPOIs updates uiState with results`() = runTest {
    // Given
    val pois = listOf(testPOI1, testPOI2)
    coEvery { searchPOIsUseCase(any(), any(), any()) } returns Result.success(pois)

    // When
    viewModel.searchPOIs(37.7749, -122.4194, 25.0)

    // Then
    val state = viewModel.uiState.value
    assertEquals(pois, state.pois)
    assertFalse(state.isLoading)
    assertNull(state.error)
}
```

### UI Tests

```kotlin
@Test
fun poiCard_displaysCorrectInformation() {
    composeTestRule.setContent {
        POICard(poi = testPOI, onClick = {})
    }

    composeTestRule
        .onNodeWithText("Golden Gate Bridge")
        .assertIsDisplayed()

    composeTestRule
        .onNodeWithText("2.5 miles")
        .assertIsDisplayed()
}
```

## Build Configuration

### Version Catalog (libs.versions.toml)

```toml
[versions]
kotlin = "1.9.20"
compose = "1.5.4"
hilt = "2.48"
retrofit = "2.9.0"
room = "2.6.0"

[libraries]
androidx-core-ktx = "androidx.core:core-ktx:1.12.0"
androidx-lifecycle-runtime = "androidx.lifecycle:lifecycle-runtime-ktx:2.6.2"
androidx-lifecycle-viewmodel = "androidx.lifecycle:lifecycle-viewmodel-ktx:2.6.2"

compose-ui = { module = "androidx.compose.ui:ui", version.ref = "compose" }
compose-material3 = "androidx.compose.material3:material3:1.1.2"
compose-preview = { module = "androidx.compose.ui:ui-tooling-preview", version.ref = "compose" }

hilt-android = { module = "com.google.dagger:hilt-android", version.ref = "hilt" }
hilt-compiler = { module = "com.google.dagger:hilt-compiler", version.ref = "hilt" }

retrofit = { module = "com.squareup.retrofit2:retrofit", version.ref = "retrofit" }
retrofit-moshi = { module = "com.squareup.retrofit2:converter-moshi", version.ref = "retrofit" }

room-runtime = { module = "androidx.room:room-runtime", version.ref = "room" }
room-compiler = { module = "androidx.room:room-compiler", version.ref = "room" }
room-ktx = { module = "androidx.room:room-ktx", version.ref = "room" }

coil = "io.coil-kt:coil-compose:2.5.0"

[plugins]
android-application = "com.android.application:8.1.2"
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
hilt = { id = "com.google.dagger.hilt.android", version.ref = "hilt" }
```

## Platform Parity with iOS

All iOS features must be implemented:

1. ✅ POI Discovery and Search
2. ✅ Multi-source Image Fetching (Wikipedia → Yelp → Google)
3. ✅ Audio Tour Narration with TextToSpeech
4. ✅ Proximity-Based Triggers (GPS monitoring)
5. ✅ Multi-Tier Caching (Memory → Room → Disk → Network)
6. ✅ User Profiles and Interests
7. ✅ Tour History
8. ✅ Onboarding Flow
9. ✅ Cost Optimization (FREE APIs first)

## Key Differences from iOS

| Feature | iOS | Android |
|---------|-----|---------|
| UI Framework | SwiftUI | Jetpack Compose |
| Concurrency | async/await + Actors | Coroutines + Flow |
| Dependency Injection | @Environment | Hilt |
| Persistence | UserDefaults + FileManager | DataStore + Room |
| Image Loading | AsyncImage (built-in) | Coil |
| Location | CoreLocation | Fused Location Provider |
| Audio | AVSpeechSynthesizer | TextToSpeech |
| Thread Safety | Actor isolation | CoroutineDispatcher + Mutex |

## Next Steps

1. Set up Gradle project with multi-module structure
2. Configure Hilt dependency injection
3. Implement core models in `core` module
4. Build data layer with Room and Retrofit
5. Create ViewModels and UI components
6. Integrate location and audio services
7. Add comprehensive testing
8. Match iOS feature parity
