package com.airoadtrip.domain.manager

import android.util.Log
import com.airoadtrip.core.models.Location
import com.airoadtrip.core.models.POI
import com.airoadtrip.core.models.POINarration
import com.airoadtrip.core.models.Tour
import com.airoadtrip.core.utils.Result
import com.airoadtrip.domain.model.ActiveTour
import com.airoadtrip.domain.model.Narration
import com.airoadtrip.domain.model.NarrationSession
import com.airoadtrip.domain.model.PlaybackState
import com.airoadtrip.domain.model.TourProgress
import com.airoadtrip.domain.monitor.ProximityMonitor
import com.airoadtrip.domain.repository.TourRepository
import com.airoadtrip.domain.service.CachedNarrationService
import com.airoadtrip.domain.service.TextToSpeechService
import com.airoadtrip.domain.service.UsageTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Drives proximity-triggered narration for the active tour.
 *
 * Flow per POI: teaser (~5 min out) -> detail (~2 min out, unless declined) -> arrival
 * prompt (on site) -> finished when arrived or driven past. Location comes from
 * [updateProximity] (TourAudioService, every 5 s) and geofence events.
 *
 * Narration text comes from [CachedNarrationService], so each POI costs at most one
 * AI call ever; narrations for the whole tour are prefetched when the tour starts,
 * and arrival prompts are local templates. All state is confined to the main thread.
 */
@Singleton
class AudioTourManagerImpl @Inject constructor(
    private val narrationService: CachedNarrationService,
    private val ttsService: TextToSpeechService,
    private val proximityMonitor: ProximityMonitor,
    private val tourRepository: TourRepository,
    private val usageTracker: UsageTracker
) : AudioTourManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val planner = NarrationPlanner()

    private val _currentPOI = MutableStateFlow<POI?>(null)
    override val currentPOI: Flow<POI?> = _currentPOI.asStateFlow()

    private val _playbackState = MutableStateFlow(PlaybackState.IDLE)
    override val playbackState: Flow<PlaybackState> = _playbackState.asStateFlow()

    private val _sessions = MutableStateFlow<List<NarrationSession>>(emptyList())
    override val sessions: Flow<List<NarrationSession>> = _sessions.asStateFlow()

    private val _currentSessionIndex = MutableStateFlow(0)
    override val currentSessionIndex: Flow<Int> = _currentSessionIndex.asStateFlow()

    private val _currentNarration = MutableStateFlow<Narration?>(null)
    override val currentNarration: Flow<Narration?> = _currentNarration.asStateFlow()

    private val _isMonitoring = MutableStateFlow(false)
    override val isMonitoring: Flow<Boolean> = _isMonitoring.asStateFlow()

    private val _currentLocation = MutableStateFlow<Location?>(null)
    override val currentLocation: Flow<Location?> = _currentLocation.asStateFlow()

    private val _currentSpeedMph = MutableStateFlow<Double?>(null)
    override val currentSpeedMph: Flow<Double?> = _currentSpeedMph.asStateFlow()

    private val _tourProgress = MutableStateFlow(TourProgress())
    override val tourProgress: Flow<TourProgress> = _tourProgress.asStateFlow()

    private var activeTour: ActiveTour? = null
    private var pois: List<POI> = emptyList()
    private val progress = mutableMapOf<String, PoiProgress>()

    // Narration fetches live in [scope], not in the speech job, so cancelling speech
    // (pause/skip) never cancels a paid AI call midway.
    private val narrationRequests = mutableMapOf<String, Deferred<POINarration>>()
    private val resolvedNarrations = mutableMapOf<String, POINarration>()
    private var prefetchJob: Job? = null

    private var speechJob: Job? = null
    private var speaking: Pair<POI, NarrationAction>? = null
    private var paused = false
    private var lastSpeedMph: Double? = null
    private var lastLocationAt = 0L

    // Tour run (history entry) and spend attribution
    private var tourRunId: String? = null
    private var distanceTraveledMiles = 0.0

    // MARK: - Tour lifecycle

    override suspend fun initialize(tour: Tour): Result<Unit> {
        return prepareTour(
            ActiveTour(
                tourId = tour.id,
                tourName = tour.name,
                pois = tour.pois,
                currentPOI = tour.pois.firstOrNull(),
                currentPOIIndex = 0,
                startLocation = null
            )
        )
    }

    override suspend fun prepareTour(activeTour: ActiveTour): Result<Unit> {
        resetState()
        this.activeTour = activeTour
        pois = activeTour.pois
        pois.forEach { progress[it.id] = PoiProgress(it.id) }

        // Start a history entry and attribute all spend from here on to this run
        tourRunId = (tourRepository.startTourRun(activeTour.tourId, activeTour.tourName, pois.size)
            as? Result.Success)?.data
        usageTracker.setActiveTour(activeTour.tourId, tourRunId)

        _sessions.value = pois.map { poi ->
            NarrationSession(poi = poi, poiId = poi.id, narrationText = "")
        }
        _currentPOI.value = pois.firstOrNull()
        _playbackState.value = PlaybackState.READY
        publishProgress()

        // Initialize the shared TTS engine early so the first narration starts promptly
        scope.launch { ttsService.initialize() }

        // Prefetch narrations in tour order (cached ones cost nothing)
        prefetchJob = scope.launch {
            pois.forEach { poi -> narrationFor(poi).await() }
            Log.d(TAG, "Prefetched narrations for ${pois.size} POIs")
        }

        return Result.Success(Unit)
    }

    override fun startTour(tourId: String) {
        _isMonitoring.value = activeTour?.tourId == tourId
        evaluate()
    }

    override suspend fun startMonitoring(pois: List<POI>): Result<Unit> {
        _isMonitoring.value = true
        evaluate()
        return Result.Success(Unit)
    }

    override fun stopMonitoring() {
        _isMonitoring.value = false
    }

    override fun stopTour() {
        resetState()
        _playbackState.value = PlaybackState.IDLE
    }

    override fun isTourActive(): Boolean = activeTour != null

    override fun activeTourId(): String? = activeTour?.tourId

    override fun shutdown() {
        stopTour()
    }

    // MARK: - Location input

    override fun updateProximity(currentLocation: Location, currentSpeed: Double?) {
        _currentLocation.value?.let { previous ->
            val step = previous.distanceTo(currentLocation)
            if (activeTour != null && step < MAX_PLAUSIBLE_STEP_MILES) distanceTraveledMiles += step
        }
        _currentLocation.value = currentLocation
        _currentSpeedMph.value = currentSpeed
        lastSpeedMph = currentSpeed
        lastLocationAt = System.currentTimeMillis()

        // Track distances (and passed POIs) even while speaking
        pois.forEach { poi ->
            val current = progress[poi.id] ?: return@forEach
            progress[poi.id] = planner.withDistance(current, currentLocation.distanceTo(poi.location))
        }
        updateSessionDistances(currentLocation)
        publishProgress()

        evaluate()
    }

    override fun updateLocation(location: Location) {
        updateProximity(location, lastSpeedMph)
    }

    override fun onGeofenceEvent(poiId: String, zone: String, transition: String) {
        val poi = pois.firstOrNull { it.id == poiId } ?: return
        val current = progress[poiId] ?: return

        // Fresh GPS readings are more precise than geofence zones; only fall back to
        // geofences when location updates have stopped (e.g. the service was throttled).
        val locationIsFresh = System.currentTimeMillis() - lastLocationAt < LOCATION_FRESH_MILLIS
        if (locationIsFresh && zone != "exit") return

        progress[poiId] = when {
            zone == "exit" && transition == "exit" && current.phase != PoiPhase.PENDING ->
                current.copy(phase = PoiPhase.PASSED)
            else -> planner.withDistance(current, approximateDistanceForZone(zone))
        }
        Log.d(TAG, "Geofence $zone/$transition for ${poi.name}")
        publishProgress()
        evaluate(distanceOverride = poiId to approximateDistanceForZone(zone))
    }

    // MARK: - Playback controls

    override fun pauseNarration() {
        paused = true
        cancelSpeech()
        if (activeTour != null) _playbackState.value = PlaybackState.PAUSED
    }

    override fun resumeNarration() {
        paused = false
        if (activeTour != null) _playbackState.value = PlaybackState.READY
        evaluate()
    }

    override fun pause() = pauseNarration()

    override fun resume() = resumeNarration()

    override fun skipNarration() {
        val item = speaking ?: return
        cancelSpeech()
        val (poi, action) = item
        progress[poi.id]?.let { progress[poi.id] = planner.onSkipped(it, action) }
        _currentNarration.value = null
        if (!paused) _playbackState.value = PlaybackState.READY
        publishProgress()
        evaluate()
    }

    override fun setUserWantsMore(wantsMore: Boolean) {
        val poi = _currentNarration.value?.poi ?: _currentPOI.value ?: return
        val current = progress[poi.id] ?: return
        progress[poi.id] = planner.onWantsMore(current, wantsMore)
        _currentNarration.value = _currentNarration.value?.copy(userWantsMore = wantsMore, isTeaser = false)

        // "No thanks" while the detail is already playing stops it
        val playing = speaking
        if (!wantsMore && playing != null && playing.first.id == poi.id && playing.second == NarrationAction.DETAIL) {
            skipNarration()
        } else {
            evaluate()
        }
    }

    override suspend fun playNarration(poi: POI) {
        cancelSpeech()
        play(poi, NarrationAction.DETAIL)
    }

    override suspend fun playNarration(narration: Narration) {
        cancelSpeech()
        _currentNarration.value = narration
        _currentPOI.value = narration.poi
        speechJob = scope.launch {
            _playbackState.value = PlaybackState.PLAYING
            ttsService.speakAndAwait(narration.text, "manual_${narration.poi.id}_${System.currentTimeMillis()}")
            speechJob = null
            if (activeTour != null && !paused) _playbackState.value = PlaybackState.READY
            evaluate()
        }
    }

    override fun stopNarration() {
        cancelSpeech()
        if (activeTour != null && !paused) _playbackState.value = PlaybackState.READY
    }

    override fun stopPlayback() = stopNarration()

    // MARK: - Narration engine

    /**
     * Picks the next narration to play based on the latest location, if nothing is
     * playing. The nearest POI with something to say wins.
     */
    private fun evaluate(distanceOverride: Pair<String, Double>? = null) {
        if (!_isMonitoring.value || paused || speechJob?.isActive == true || activeTour == null) return

        val location = _currentLocation.value
        val candidates = pois.mapNotNull { poi ->
            val state = progress[poi.id] ?: return@mapNotNull null
            if (state.isFinished) return@mapNotNull null
            val distance = when {
                distanceOverride != null && distanceOverride.first == poi.id -> distanceOverride.second
                location != null -> location.distanceTo(poi.location)
                else -> return@mapNotNull null
            }
            val eta = if (location != null) {
                proximityMonitor.estimatedTimeToArrival(location, poi, lastSpeedMph)
            } else {
                Double.POSITIVE_INFINITY
            }
            Triple(poi, distance, eta)
        }.sortedBy { it.second }

        for ((poi, distance, eta) in candidates) {
            val state = progress[poi.id] ?: continue
            val action = planner.nextAction(state, distance, eta) ?: continue
            play(poi, action)
            return
        }

        checkCompletion()
    }

    private fun play(poi: POI, action: NarrationAction) {
        speaking = poi to action
        _currentPOI.value = poi
        _currentSessionIndex.value = pois.indexOfFirst { it.id == poi.id }.coerceAtLeast(0)

        speechJob = scope.launch {
            val request = narrationFor(poi)
            if (!request.isCompleted) _playbackState.value = PlaybackState.BUFFERING
            val narration = request.await()

            val text = when (action) {
                NarrationAction.TEASER -> "Coming up: ${poi.name}. ${narration.summaryText}"
                NarrationAction.DETAIL -> narration.detailText
                NarrationAction.ARRIVAL -> "You've arrived at ${poi.name}. Enjoy your visit."
            }

            _currentNarration.value = Narration(
                poi = poi,
                text = text,
                teaserPlayed = action != NarrationAction.TEASER,
                isTeaser = action == NarrationAction.TEASER
            )
            _playbackState.value = PlaybackState.PLAYING

            val finished = ttsService.speakAndAwait(text, "tour_${poi.id}_${action.name}_${System.currentTimeMillis()}")

            speaking = null
            speechJob = null
            if (finished) {
                progress[poi.id]?.let { progress[poi.id] = planner.onCompleted(it, action) }
            }
            if (action != NarrationAction.TEASER) {
                _currentNarration.value = _currentNarration.value?.copy(isTeaser = false)
            }
            if (!paused) _playbackState.value = PlaybackState.READY
            publishProgress()
            evaluate()
        }
    }

    /**
     * Returns the (shared, deduplicated) narration request for a POI.
     */
    private fun narrationFor(poi: POI): Deferred<POINarration> {
        narrationRequests[poi.id]?.let { return it }
        val request = scope.async {
            val narration = when (val result = narrationService.getNarration(poi)) {
                is Result.Success -> result.data
                else -> narrationService.localNarration(poi)
            }
            resolvedNarrations[poi.id] = narration
            narration
        }
        narrationRequests[poi.id] = request
        return request
    }

    private fun checkCompletion() {
        if (pois.isEmpty() || _playbackState.value == PlaybackState.COMPLETED) return
        if (pois.all { progress[it.id]?.isFinished == true }) {
            Log.d(TAG, "Tour complete: all ${pois.size} POIs finished")
            _isMonitoring.value = false
            _playbackState.value = PlaybackState.COMPLETED
            publishProgress()
            finishRun(completed = true)
        }
    }

    private fun publishProgress() {
        val states = pois.mapNotNull { progress[it.id] }
        _tourProgress.value = TourProgress(
            totalPois = pois.size,
            narratedPois = states.count { it.narrated },
            finishedPois = states.count { it.isFinished },
            isComplete = states.isNotEmpty() && states.all { it.isFinished }
        )
    }

    private fun updateSessionDistances(location: Location) {
        _sessions.value = _sessions.value.map { session ->
            val cachedText = resolvedNarrations[session.poiId]?.summaryText
            session.copy(
                distanceToPOI = location.distanceTo(session.poi.location),
                narrationText = cachedText ?: session.narrationText,
                isPlaying = speaking?.first?.id == session.poiId
            )
        }
    }

    private fun approximateDistanceForZone(zone: String): Double = when (zone) {
        "teaser" -> 1.0
        "detailed" -> 0.4
        "arrival" -> 0.05
        else -> 2.0
    }

    /**
     * Closes the current tour run (once) and stops attributing spend to it.
     */
    private fun finishRun(completed: Boolean) {
        val runId = tourRunId ?: return
        tourRunId = null
        val narrated = progress.values.count { it.narrated }
        val distance = distanceTraveledMiles
        usageTracker.setActiveTour(null, null)
        scope.launch {
            tourRepository.finishTourRun(runId, completed, narrated, distance)
        }
    }

    private fun cancelSpeech() {
        speechJob?.cancel() // Cancellation stops the TTS utterance
        speechJob = null
        speaking = null
    }

    private fun resetState() {
        finishRun(completed = false)
        distanceTraveledMiles = 0.0
        cancelSpeech()
        prefetchJob?.cancel()
        prefetchJob = null
        narrationRequests.clear()
        resolvedNarrations.clear()
        progress.clear()
        pois = emptyList()
        activeTour = null
        paused = false
        _isMonitoring.value = false
        _currentPOI.value = null
        _currentNarration.value = null
        _sessions.value = emptyList()
        _currentSessionIndex.value = 0
        _tourProgress.value = TourProgress()
    }

    companion object {
        private const val TAG = "AudioTourManager"
        private const val LOCATION_FRESH_MILLIS = 30_000L
        private const val MAX_PLAUSIBLE_STEP_MILES = 2.0 // ignore GPS jumps between 5 s updates
    }
}
