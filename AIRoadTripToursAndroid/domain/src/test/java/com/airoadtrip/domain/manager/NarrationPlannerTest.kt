package com.airoadtrip.domain.manager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NarrationPlannerTest {

    private val planner = NarrationPlanner()
    private val far = Double.POSITIVE_INFINITY

    @Test
    fun `teaser triggers within five minutes ETA`() {
        val progress = PoiProgress("poi")
        assertNull(planner.nextAction(progress, distanceMiles = 10.0, etaSeconds = 600.0))
        assertEquals(NarrationAction.TEASER, planner.nextAction(progress, distanceMiles = 4.0, etaSeconds = 290.0))
    }

    @Test
    fun `teaser triggers by distance when parked or speed unknown`() {
        val progress = PoiProgress("poi")
        assertEquals(NarrationAction.TEASER, planner.nextAction(progress, distanceMiles = 0.8, etaSeconds = far))
    }

    @Test
    fun `detail follows teaser when close and not declined`() {
        val afterTeaser = planner.onCompleted(PoiProgress("poi"), NarrationAction.TEASER)
        assertNull(planner.nextAction(afterTeaser, distanceMiles = 3.0, etaSeconds = 240.0))
        assertEquals(NarrationAction.DETAIL, planner.nextAction(afterTeaser, distanceMiles = 1.5, etaSeconds = 110.0))
    }

    @Test
    fun `tell me more plays detail immediately`() {
        val afterTeaser = planner.onCompleted(PoiProgress("poi"), NarrationAction.TEASER)
        val wantsMore = planner.onWantsMore(afterTeaser, wantsMore = true)
        assertEquals(NarrationAction.DETAIL, planner.nextAction(wantsMore, distanceMiles = 3.0, etaSeconds = 240.0))
    }

    @Test
    fun `declined detail is skipped but arrival still plays`() {
        val afterTeaser = planner.onCompleted(PoiProgress("poi"), NarrationAction.TEASER)
        val declined = planner.onWantsMore(afterTeaser, wantsMore = false)
        assertNull(planner.nextAction(declined, distanceMiles = 0.3, etaSeconds = 30.0))
        assertEquals(NarrationAction.ARRIVAL, planner.nextAction(declined, distanceMiles = 0.05, etaSeconds = 5.0))
    }

    @Test
    fun `skipping the teaser declines the detail`() {
        val skipped = planner.onSkipped(PoiProgress("poi"), NarrationAction.TEASER)
        assertTrue(skipped.detailDeclined)
        assertNull(planner.nextAction(skipped, distanceMiles = 0.4, etaSeconds = 60.0))
    }

    @Test
    fun `interrupted narration replays because phase only advances on completion`() {
        val pending = PoiProgress("poi")
        // Teaser was cancelled (pause) - progress unchanged, so it triggers again on resume
        assertEquals(NarrationAction.TEASER, planner.nextAction(pending, distanceMiles = 0.9, etaSeconds = 200.0))
    }

    @Test
    fun `poi is passed once driver moves clearly away after getting close`() {
        var progress = PoiProgress("poi")
        progress = planner.withDistance(progress, 0.3)
        assertEquals(PoiPhase.PENDING, progress.phase)
        progress = planner.withDistance(progress, 0.6)
        assertEquals(PoiPhase.PENDING, progress.phase)
        progress = planner.withDistance(progress, 0.9)
        assertEquals(PoiPhase.PASSED, progress.phase)
        assertTrue(progress.isFinished)
        assertNull(planner.nextAction(progress, distanceMiles = 0.9, etaSeconds = 60.0))
    }

    @Test
    fun `distant poi is never marked passed`() {
        var progress = PoiProgress("poi")
        progress = planner.withDistance(progress, 5.0)
        progress = planner.withDistance(progress, 8.0)
        assertEquals(PoiPhase.PENDING, progress.phase)
    }

    @Test
    fun `arrival finishes the poi`() {
        val detailDone = PoiProgress("poi", phase = PoiPhase.DETAIL_DONE, narrated = true)
        assertEquals(NarrationAction.ARRIVAL, planner.nextAction(detailDone, distanceMiles = 0.05, etaSeconds = 3.0))
        val arrived = planner.onCompleted(detailDone, NarrationAction.ARRIVAL)
        assertTrue(arrived.isFinished)
        assertTrue(arrived.narrated)
    }
}
