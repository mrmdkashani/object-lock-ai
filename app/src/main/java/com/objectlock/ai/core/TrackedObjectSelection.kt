package com.objectlock.ai.core

/**
 * Retains a user's selected tracking ID across short detector dropouts.
 * A fresh detection resets the miss counter; a sustained loss clears selection.
 */
data class TrackedObjectSelection(
    val trackingId: Int? = null,
    val missedFrames: Int = 0
) {
    fun select(id: Int?): TrackedObjectSelection =
        TrackedObjectSelection(trackingId = id, missedFrames = 0)

    fun update(boxes: List<TrackedObjectBox>): TrackedObjectSelection {
        val selectedId = trackingId ?: return this
        if (boxes.any { it.trackingId == selectedId }) {
            return copy(missedFrames = 0)
        }

        val nextMissedFrames = missedFrames + 1
        return if (nextMissedFrames >= DEFAULT_MISSED_FRAME_GRACE) {
            TrackedObjectSelection()
        } else {
            copy(missedFrames = nextMissedFrames)
        }
    }

    companion object {
        const val DEFAULT_MISSED_FRAME_GRACE = 8
    }
}
