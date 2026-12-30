package com.airoadtrip.domain.manager

/**
 * What to say next for a POI.
 */
enum class NarrationAction {
    /** Short hook while approaching (cached summary text). */
    TEASER,

    /** Full narration as the POI gets close (cached detail text). */
    DETAIL,

    /** Spoken arrival prompt (local template, no AI cost). */
    ARRIVAL
}

/**
 * Narration progress for one POI.
 */
enum class PoiPhase {
    PENDING,
    TEASER_DONE,
    DETAIL_DONE,
    ARRIVED,
    PASSED
}

/**
 * Per-POI narration state tracked during a tour.
 */
data class PoiProgress(
    val poiId: String,
    val phase: PoiPhase = PoiPhase.PENDING,
    val closestDistanceMiles: Double = Double.MAX_VALUE,
    val narrated: Boolean = false,
    val detailDeclined: Boolean = false,
    val detailRequested: Boolean = false
) {
    /** No more narration will play for this POI. */
    val isFinished: Boolean
        get() = phase == PoiPhase.ARRIVED || phase == PoiPhase.PASSED
}

/**
 * Pure decision logic for proximity-triggered narration (no Android, no I/O).
 *
 * Phases are triggered by whichever comes first: estimated time of arrival (speed
 * aware, for highway driving) or straight-line distance (for slow traffic, parking,
 * or missing GPS speed). A phase only advances when its narration finishes, so a
 * paused or interrupted narration replays when the tour resumes.
 */
class NarrationPlanner(
    private val teaserEtaSeconds: Double = 300.0,   // ~5 minutes out
    private val teaserDistanceMiles: Double = 1.0,
    private val detailEtaSeconds: Double = 120.0,   // ~2 minutes out
    private val detailDistanceMiles: Double = 0.5,
    private val arrivalDistanceMiles: Double = 0.1, // ~500 feet
    private val passProximityMiles: Double = 1.0,
    private val passMarginMiles: Double = 0.5
) {

    /**
     * Records a new distance reading and marks the POI passed once the driver has come
     * near it and is now clearly moving away.
     */
    fun withDistance(progress: PoiProgress, distanceMiles: Double): PoiProgress {
        if (progress.isFinished) return progress

        val closest = minOf(progress.closestDistanceMiles, distanceMiles)
        val passed = closest <= passProximityMiles && distanceMiles >= closest + passMarginMiles
        return progress.copy(
            closestDistanceMiles = closest,
            phase = if (passed) PoiPhase.PASSED else progress.phase
        )
    }

    /**
     * Returns the narration that should play now for this POI, or null.
     */
    fun nextAction(progress: PoiProgress, distanceMiles: Double, etaSeconds: Double): NarrationAction? {
        return when (progress.phase) {
            PoiPhase.PENDING -> {
                if (etaSeconds <= teaserEtaSeconds || distanceMiles <= teaserDistanceMiles) {
                    NarrationAction.TEASER
                } else null
            }
            PoiPhase.TEASER_DONE -> when {
                !progress.detailDeclined &&
                    (progress.detailRequested ||
                        etaSeconds <= detailEtaSeconds ||
                        distanceMiles <= detailDistanceMiles) -> NarrationAction.DETAIL
                progress.detailDeclined && distanceMiles <= arrivalDistanceMiles -> NarrationAction.ARRIVAL
                else -> null
            }
            PoiPhase.DETAIL_DONE -> {
                if (distanceMiles <= arrivalDistanceMiles) NarrationAction.ARRIVAL else null
            }
            PoiPhase.ARRIVED, PoiPhase.PASSED -> null
        }
    }

    /**
     * Advances the POI after a narration finished playing.
     */
    fun onCompleted(progress: PoiProgress, action: NarrationAction): PoiProgress {
        return when (action) {
            NarrationAction.TEASER -> progress.copy(phase = PoiPhase.TEASER_DONE, narrated = true)
            NarrationAction.DETAIL -> progress.copy(phase = PoiPhase.DETAIL_DONE, narrated = true)
            NarrationAction.ARRIVAL -> progress.copy(phase = PoiPhase.ARRIVED)
        }
    }

    /**
     * Advances the POI when the user skipped a narration (skipping the teaser also
     * declines the detail).
     */
    fun onSkipped(progress: PoiProgress, action: NarrationAction): PoiProgress {
        return when (action) {
            NarrationAction.TEASER -> progress.copy(phase = PoiPhase.TEASER_DONE, detailDeclined = true)
            NarrationAction.DETAIL -> progress.copy(phase = PoiPhase.DETAIL_DONE)
            NarrationAction.ARRIVAL -> progress.copy(phase = PoiPhase.ARRIVED)
        }
    }

    /**
     * Applies the user's answer to "want to hear more?".
     */
    fun onWantsMore(progress: PoiProgress, wantsMore: Boolean): PoiProgress {
        return progress.copy(detailRequested = wantsMore, detailDeclined = !wantsMore)
    }
}
