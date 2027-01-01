package com.objectlock.ai.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackedObjectSelectionTest {
    private val box = TrackedObjectBox(7, 10f, 10f, 40f, 40f)

    @Test
    fun keepsSelectedTrackDuringBriefDetectionLoss() {
        var selection = TrackedObjectSelection().select(7)

        repeat(TrackedObjectSelection.DEFAULT_MISSED_FRAME_GRACE - 1) {
            selection = selection.update(emptyList())
        }

        assertEquals(7, selection.trackingId)
    }

    @Test
    fun clearsSelectionAfterGraceWindowIsExceeded() {
        var selection = TrackedObjectSelection().select(7)

        repeat(TrackedObjectSelection.DEFAULT_MISSED_FRAME_GRACE) {
            selection = selection.update(emptyList())
        }

        assertEquals(null, selection.trackingId)
        assertEquals(0, selection.missedFrames)
    }

    @Test
    fun detectionOfSelectedTrackResetsMissCounter() {
        var selection = TrackedObjectSelection().select(7)
        selection = selection.update(emptyList()).update(emptyList())

        selection = selection.update(listOf(box))
        repeat(TrackedObjectSelection.DEFAULT_MISSED_FRAME_GRACE - 1) {
            selection = selection.update(emptyList())
        }

        assertEquals(7, selection.trackingId)
    }

    @Test
    fun selectingEmptySpaceClearsCurrentSelection() {
        val selection = TrackedObjectSelection().select(7).select(null)

        assertEquals(null, selection.trackingId)
        assertEquals(0, selection.missedFrames)
    }
}
