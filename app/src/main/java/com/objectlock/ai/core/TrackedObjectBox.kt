package com.objectlock.ai.core

/**
 * A detected object's bounds in PreviewView pixel coordinates.
 *
 * A tracking ID is supplied by the detector when temporal tracking is available.
 */
data class TrackedObjectBox(
    val trackingId: Int?,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    init {
        require(left <= right) { "left must not exceed right" }
        require(top <= bottom) { "top must not exceed bottom" }
    }

    fun contains(x: Float, y: Float): Boolean =
        x >= left && x <= right && y >= top && y <= bottom
}
