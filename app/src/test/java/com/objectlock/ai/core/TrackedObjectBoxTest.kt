package com.objectlock.ai.core

import org.junit.Assert.assertThrows
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackedObjectBoxTest {
    @Test
    fun containsIncludesPointsInsideAndOnEdges() {
        val box = TrackedObjectBox(
            trackingId = 7,
            left = 10f,
            top = 20f,
            right = 50f,
            bottom = 80f
        )

        assertTrue(box.contains(10f, 20f))
        assertTrue(box.contains(30f, 40f))
        assertTrue(box.contains(50f, 80f))
        assertFalse(box.contains(9.9f, 40f))
        assertFalse(box.contains(30f, 80.1f))
    }
    @Test
    fun rejectsNonFiniteCoordinates() {
        assertThrows(IllegalArgumentException::class.java) {
            TrackedObjectBox(1, Float.NaN, 0f, 10f, 10f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            TrackedObjectBox(1, 0f, 0f, Float.POSITIVE_INFINITY, 10f)
        }
    }

    @Test
    fun rejectsInvertedBounds() {
        assertThrows(IllegalArgumentException::class.java) {
            TrackedObjectBox(1, 20f, 0f, 10f, 10f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            TrackedObjectBox(1, 0f, 20f, 10f, 10f)
        }
    }

}
