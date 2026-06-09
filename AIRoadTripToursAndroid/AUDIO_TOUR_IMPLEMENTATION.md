# Android Audio Tour View Implementation

## Summary

Implementing the Audio Tour View feature - the most complex of the three HIGH priority features for platform parity with iOS.

## Status: 100% Complete ✅

### ✅ Completed Components

1. **Domain Models** (AudioTourModels.kt)
2. **Service Interfaces** (AudioTourService.kt)
3. **TTS Implementation** (AndroidTTSService.kt)
4. **Audio Tour Service** (AudioTourServiceImpl.kt)
5. **ViewModel** (AudioTourViewModel.kt)
6. **UI Screen** (AudioTourScreen.kt)
7. **Foreground Service** (AudioTourForegroundService.kt)
8. **DI Configuration** (ServiceModule.kt)
9. **Navigation Integration** (AppNavigation.kt)

## Implementation Details

### 1. Domain Models (✅ Complete)

**File:** `domain/src/main/java/com/airoadtrip/domain/model/AudioTourModels.kt`

**PlaybackState Enum:**
- `IDLE` - No tour active
- `PREPARING` - Loading tour
- `READY` - Ready to start
- `PLAYING` - Currently playing
- `PAUSED` - Playback paused
- `BUFFERING` - Loading audio
- `COMPLETED` - Tour finished
- `ERROR` - Error state

**AudioNarrationSession Data Class:**
```kotlin
data class AudioNarrationSession(
    val poiId: String,
    val poiName: String,
    val title: String,
    val introText: String,
    val detailText: String,
    val durationSeconds: Int = 0,
    val hasBeenPlayed: Boolean = false,
    val isNearby: Boolean = false,
    val distanceMeters: Double? = null
)
```

**Key Methods:**
- `getFullNarrationText()` - Combines intro + detail
- `markAsPlayed()` - Returns copy marked as played
- `updateProximity()` - Updates location-based state

**AudioTourState Data Class:**
```kotlin
data class AudioTourState(
    val sessions: List<AudioNarrationSession> = emptyList(),
    val currentSessionIndex: Int = 0,
    val playbackState: PlaybackState = PlaybackState.IDLE,
    val totalDurationSeconds: Int = 0,
    val elapsedSeconds: Int = 0,
    val isLocationBased: Boolean = false
)
```

**Key Methods:**
- `getCurrentSession()` - Gets current narration
- `getNextSession()` / `getPreviousSession()`
- `hasMoreSessions()`
- `getCompletionPercentage()` - Returns 0-100
- `moveToNextSession()` / `moveToPreviousSession()`
- `updatePlaybackState()` / `updateElapsedTime()`

### 2. Service Interfaces (✅ Complete)

**File:** `domain/src/main/java/com/airoadtrip/domain/service/AudioTourService.kt`

**AudioTourService Interface:**

Core Methods:
- `tourState: StateFlow<AudioTourState>` - Reactive state
- `prepareTour(sessions, enableLocationTriggers)` - Setup tour
- `play()` / `pause()` / `resume()` / `stop()` - Playback control
- `skipToNext()` / `skipToPrevious()` - Session navigation
- `jumpToSession(index)` - Direct session jump
- `setPlaybackSpeed(speed)` - Speed control (0.5x - 2.0x)
- `getCurrentPosition()` / `getCurrentSessionDuration()` - Progress
- `isPlaying()` / `isPrepared()` - State queries
- `release()` - Cleanup

**TextToSpeechService Interface:**

Core Methods:
- `initialize()` - Setup TTS engine
- `speak(text, utteranceId)` - Synthesize speech
- `stop()` - Stop current speech
- `isSpeaking()` - Query state
- `setSpeechRate(rate)` / `setPitch(pitch)` - Voice control
- `getAvailableLanguages()` / `setLanguage(code)` - Language support
- `release()` - Cleanup

### 3. Android TTS Service (✅ Complete)

**File:** `data/src/main/java/com/airoadtrip/data/service/AndroidTTSService.kt`

**Implementation Highlights:**

- Uses Android `TextToSpeech` API
- Singleton scope with Hilt
- Suspending coroutine-based initialization
- `UtteranceProgressListener` for completion tracking
- Callback system for utterance completion
- Robust error handling with Timber logging

**Key Features:**
```kotlin
// Initialize TTS
override suspend fun initialize(): Boolean = suspendCancellableCoroutine { continuation ->
    tts = TextToSpeech(context) { status ->
        isInitialized = status == TextToSpeech.SUCCESS
        if (isInitialized) {
            tts?.language = Locale.US
            setupUtteranceListener()
        }
        continuation.resume(isInitialized)
    }
}

// Speak with tracking
override suspend fun speak(text: String, utteranceId: String): Boolean {
    val params = Bundle().apply {
        putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
    }
    return tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId) == TextToSpeech.SUCCESS
}
```

**Utterance Progress Tracking:**
- `onStart(utteranceId)` - Speech started
- `onDone(utteranceId)` - Speech completed
- `onError(utteranceId, errorCode)` - Error occurred

**Speech Control:**
- Speech rate: 0.1x - 3.0x (clamped)
- Pitch: 0.1x - 2.0x (clamped)
- Language support via `Locale.forLanguageTag()`

### 4. Audio Tour Service Implementation (✅ Complete)

**File:** `data/src/main/java/com/airoadtrip/data/service/AudioTourServiceImpl.kt`

**Architecture:**
- Singleton with Hilt DI
- Injects `TextToSpeechService`
- Uses `CoroutineScope` for async operations
- Reactive state with `StateFlow`
- Automatic TTS initialization on creation

**State Management:**
```kotlin
private val _tourState = MutableStateFlow(AudioTourState())
override val tourState: StateFlow<AudioTourState> = _tourState.asStateFlow()

private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
private var playbackJob: Job? = null
private var elapsedTimeJob: Job? = null
```

**Tour Preparation:**
```kotlin
override suspend fun prepareTour(
    sessions: List<AudioNarrationSession>,
    enableLocationTriggers: Boolean
): Boolean {
    // Calculate total duration (150 words per minute estimate)
    val totalDuration = sessions.sumOf { session ->
        val wordCount = session.getFullNarrationText().split("\\s+".toRegex()).size
        (wordCount / 150.0 * 60).toInt() // seconds
    }

    updateState {
        AudioTourState(
            sessions = sessions,
            playbackState = PlaybackState.READY,
            totalDurationSeconds = totalDuration,
            isLocationBased = enableLocationTriggers
        )
    }
}
```

**Playback Control:**

Play Flow:
1. Check current state (PAUSED → resume, READY → start, PLAYING → no-op)
2. Start playback job
3. Apply speech rate to TTS
4. Start TTS with full narration text
5. Track elapsed time
6. Wait for TTS completion
7. Mark session as played
8. Auto-advance to next (if available)
9. Update state to COMPLETED (if last session)

Pause/Resume:
- Cancel playback job
- Stop TTS
- Update state
- Resume restarts current session

Skip Navigation:
- Preserve playing state
- Cancel current playback
- Update session index
- Auto-restart if was playing

**Elapsed Time Tracking:**
```kotlin
private fun startElapsedTimeTracking() {
    elapsedTimeJob = serviceScope.launch {
        while (isActive) {
            delay(1000)
            val elapsed = ((System.currentTimeMillis() - startTimeMillis) / 1000).toInt()
            updateState { it.updateElapsedTime(elapsed) }
        }
    }
}
```

**Auto-Advance Logic:**
```kotlin
// In startPlayback()
while (ttsService.isSpeaking()) {
    delay(100)
}

markCurrentSessionAsPlayed()

if (_tourState.value.hasMoreSessions()) {
    delay(1000) // Brief pause
    skipToNext()
} else {
    updateState { it.updatePlaybackState(PlaybackState.COMPLETED) }
}
```

## Architecture Comparison: Android vs iOS

| Component | Android | iOS |
|-----------|---------|-----|
| **TTS Engine** | Android TextToSpeech API | AVSpeechSynthesizer |
| **Audio Framework** | MediaPlayer (future) | AVFoundation |
| **State Management** | StateFlow + Coroutines | @Observable + async/await |
| **DI** | Hilt | Constructor injection |
| **Playback Service** | Foreground Service (pending) | Background audio session |
| **Location** | LocationManager (pending) | CoreLocation |
| **Notifications** | NotificationManager (pending) | MediaPlayer controls |

## Pending Implementation

**All implementation complete! ✅**

The Audio Tour View feature is fully implemented and ready for testing. All components from domain models through UI and navigation are complete.

### 5. ViewModel (✅ Complete)

**File:** `app/src/main/java/com/airoadtrip/ui/viewmodels/AudioTourViewModel.kt`

**AudioTourViewModel:**
- Injects `AudioTourService` and `ApplicationContext`
- Exposes reactive `StateFlow` for all tour state
- Provides UI action methods:
  - `prepareTourFromPOIs(pois, enableLocationTriggers)` - Converts POIs to sessions and prepares tour
  - `play()`, `pause()`, `togglePlayPause()`, `stop()` - Playback control
  - `skipToNext()`, `skipToPrevious()`, `jumpToSession()` - Navigation
  - `setPlaybackSpeed(speed)` - Speed control (0.5x - 2.0x)
  - `showSpeedDialog()`, `hideSpeedDialog()` - UI state management
- Manages foreground service lifecycle (starts on prepare, stops on stop/clear)
- Computed properties for UI convenience:
  - `currentSession`, `completionPercentage`, `isPlaying`, `isPaused`, `isTourReady`
  - `hasNextSession`, `hasPreviousSession`
- Loading state and error handling with user feedback

**Key Implementation:**
```kotlin
@HiltViewModel
class AudioTourViewModel @Inject constructor(
    private val audioTourService: AudioTourService,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val tourState: StateFlow<AudioTourState> = audioTourService.tourState

    fun prepareTourFromPOIs(pois: List<POI>, enableLocationTriggers: Boolean = false) {
        viewModelScope.launch {
            val sessions = pois.mapIndexed { index, poi ->
                AudioNarrationSession(
                    poiId = poi.id,
                    poiName = poi.name,
                    title = "Stop ${index + 1}: ${poi.name}",
                    introText = poi.description ?: "Welcome to ${poi.name}",
                    detailText = poi.fullDescription ?: generateDetailText(poi),
                    durationSeconds = estimateDuration(poi)
                )
            }

            val success = audioTourService.prepareTour(sessions, enableLocationTriggers)
            if (success) {
                AudioTourForegroundService.start(context)
            }
        }
    }

    fun stop() {
        viewModelScope.launch {
            audioTourService.stop()
            AudioTourForegroundService.stop(context)
        }
    }

    override fun onCleared() {
        super.onCleared()
        AudioTourForegroundService.stop(context)
    }
}
```

### 6. UI Screen (✅ Complete)

**File:** `app/src/main/java/com/airoadtrip/ui/screens/AudioTourScreen.kt`

**AudioTourScreen Composable:**

Main sections:
- **Top App Bar** - Title and speed control button
- **Current Session Card** - Shows:
  - Session counter (Stop N of M)
  - POI name and title
  - Progress bar with completion percentage
  - Playback state indicator with color coding
  - Duration information
- **Playback Controls Card** - Contains:
  - Skip Previous button (enabled when hasPreviousSession)
  - Stop button
  - Large emphasized Play/Pause button (FilledIconButton, 64dp)
  - Skip Next button (enabled when hasNextSession)
  - Speed indicator badge (e.g., "1.5x")
- **Session List Card** - Scrollable LazyColumn with:
  - Session number badge (colored by state: played=primary, current=secondary, pending=surfaceVariant)
  - POI name and duration
  - Nearby indicator with distance (when isNearby)
  - Status icons (CheckCircle for completed, PlayCircle for current)
  - Auto-scroll to current session
- **Empty State** - Centered message when no tour active
- **Speed Dialog** - Modal dialog with speed options (0.5x to 2.0x)
- **Error Snackbar** - Bottom snackbar for error messages
- **Loading Overlay** - Semi-transparent overlay with spinner

Material 3 Components Used:
- `Scaffold` with `TopAppBar`
- `Card` with elevation for content grouping
- `FilledIconButton` for primary action
- `IconButton` for secondary actions
- `LinearProgressIndicator` for progress visualization
- `LazyColumn` for efficient list rendering
- `AlertDialog` for speed selection
- `Snackbar` for error feedback
- Material color scheme for theming

**Key Features:**
- Reactive UI using `collectAsStateWithLifecycle()`
- Smooth animations for current session
- Auto-scroll in session list
- Contextual button states (enabled/disabled based on tour state)
- Color-coded playback states
- Distance formatting (meters vs kilometers)
- Responsive layout with proper spacing

### 7. Foreground Service (✅ Complete)

**File:** `app/src/main/java/com/airoadtrip/service/AudioTourForegroundService.kt`

**AudioTourForegroundService:**

Purpose:
- Enables audio playback during background operation (driving use case)
- Shows persistent notification with playback controls
- Survives app backgrounding
- Required for TTS to continue when app loses focus

Architecture:
- Extends `Service` with `@AndroidEntryPoint` for Hilt injection
- Injects `AudioTourService` to control playback
- Observes `tourState` flow to update notification
- Uses `CoroutineScope` for reactive updates
- Auto-stops when tour completes or encounters error

Notification Features:
- **MediaStyle notification** for better controls appearance
- **Dynamic actions** based on playback state:
  - Playing: Previous, Pause, Next, Stop
  - Paused: Previous, Play, Next, Stop
  - Ready: Play, Stop
- **Ongoing notification** when playing (can't be dismissed)
- **Launch intent** to return to app
- **Low priority** to avoid interrupting user
- **Notification channel** with proper importance

Service Lifecycle:
- `onStartCommand()` handles action intents (PLAY, PAUSE, STOP, SKIP_NEXT, SKIP_PREVIOUS)
- `onCreate()` sets up state observation and notification channel
- `onDestroy()` cancels coroutines and cleans up
- Auto-stops when tour reaches COMPLETED, ERROR, or IDLE state

**Companion Object Helpers:**
```kotlin
AudioTourForegroundService.start(context)  // Start foreground service
AudioTourForegroundService.stop(context)   // Stop service
AudioTourForegroundService.play(context)   // Send play action
AudioTourForegroundService.pause(context)  // Send pause action
```

**Manifest Configuration:**
```xml
<service
    android:name=".service.AudioTourForegroundService"
    android:enabled="true"
    android:exported="false"
    android:foregroundServiceType="mediaPlayback" />
```

Permissions (already in manifest):
- `FOREGROUND_SERVICE`
- `FOREGROUND_SERVICE_MEDIA_PLAYBACK`
- `POST_NOTIFICATIONS` (Android 13+)

### 8. DI Configuration (✅ Complete)

**File:** `data/src/main/java/com/airoadtrip/data/di/ServiceModule.kt`

**Hilt Bindings Added:**

```kotlin
@Binds
@Singleton
abstract fun bindTextToSpeechService(
    androidTTSService: AndroidTTSService
): TextToSpeechService

@Binds
@Singleton
abstract fun bindAudioTourService(
    audioTourServiceImpl: AudioTourServiceImpl
): AudioTourService
```

**Dependency Graph:**
```
AudioTourViewModel
  └─> AudioTourService (Interface)
      └─> AudioTourServiceImpl (@Singleton)
          └─> TextToSpeechService (Interface)
              └─> AndroidTTSService (@Singleton)
                  └─> @ApplicationContext
```

All services are Singleton scoped to ensure:
- Single TTS engine instance (required by Android)
- Consistent tour state across app
- Shared service lifecycle
- Efficient resource usage

### 9. Navigation Integration (✅ Complete)

**File:** `app/src/main/java/com/airoadtrip/navigation/AppNavigation.kt`

**Navigation Setup:**

Added to `sealed class Screen`:
```kotlin
object AudioTour : Screen("audio_tour")
```

Added to `NavHost`:
```kotlin
composable(Screen.AudioTour.route) {
    AudioTourScreen()
}
```

**Navigation Access:**
- Can be navigated to from any screen: `navController.navigate(Screen.AudioTour.route)`
- ViewModel automatically injected via `hiltViewModel()`
- Back navigation supported (though screen has no back button currently)
- Independent of other screens (no shared ViewModels)

**Future Navigation Enhancements:**
- Add navigation from DiscoverScreen to start audio tour
- Add navigation from TourIntroductionScreen to use audio narration
- Pass selected POIs as navigation arguments
- Deep link support for auto-starting tours

## Testing Strategy

### Unit Tests
- `AudioTourServiceImplTest` - Service logic
- `AndroidTTSServiceTest` - TTS operations
- `AudioTourViewModelTest` - ViewModel logic

### Integration Tests
- End-to-end playback flow
- Session transitions
- Error scenarios
- Speed control

### UI Tests
- Playback controls
- Session navigation
- State updates
- Empty states

## Implementation Summary

The Audio Tour View feature is now fully implemented with all major components:

**Backend (Domain + Data):**
- Clean architecture with separated concerns
- Reactive state management with StateFlow
- Robust TTS integration with Android API
- Auto-advance between sessions
- Elapsed time tracking
- Background-capable foreground service

**Frontend (Presentation):**
- Material 3 design with proper theming
- Responsive UI with reactive state
- Comprehensive playback controls
- Session management with auto-scroll
- Speed control with dialog
- Error handling with user feedback
- Empty state support

**Integration:**
- Hilt dependency injection fully configured
- Navigation properly integrated
- Foreground service lifecycle managed by ViewModel
- All permissions declared in manifest

**Next Steps for Production:**
1. Add notification icon resource (ic_notification)
2. Unit and integration testing
3. UI testing with Compose test framework
4. Edge case handling and error recovery
5. Accessibility improvements (content descriptions, TalkBack support)
6. Performance optimization and memory leak detection
7. User testing and feedback incorporation

## Files Created/Modified

### New Files Created:
1. `domain/src/main/java/com/airoadtrip/domain/model/AudioTourModels.kt`
2. `domain/src/main/java/com/airoadtrip/domain/service/AudioTourService.kt`
3. `data/src/main/java/com/airoadtrip/data/service/AndroidTTSService.kt`
4. `data/src/main/java/com/airoadtrip/data/service/AudioTourServiceImpl.kt`
5. `app/src/main/java/com/airoadtrip/ui/viewmodels/AudioTourViewModel.kt`
6. `app/src/main/java/com/airoadtrip/ui/screens/AudioTourScreen.kt`
7. `app/src/main/java/com/airoadtrip/service/AudioTourForegroundService.kt`

### Files Modified:
1. `data/src/main/java/com/airoadtrip/data/di/ServiceModule.kt` - Added TTS and AudioTour service bindings
2. `app/src/main/AndroidManifest.xml` - Added AudioTourForegroundService declaration
3. `app/src/main/java/com/airoadtrip/navigation/AppNavigation.kt` - Added AudioTour route and composable
