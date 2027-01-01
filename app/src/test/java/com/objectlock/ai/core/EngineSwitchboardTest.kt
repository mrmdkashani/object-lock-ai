package com.objectlock.ai.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineSwitchboardTest {
    @Test
    fun disabledEngineDoesNotReceiveFrames() {
        val received = mutableListOf<String>()
        val board = EngineSwitchboard(
            handlers = mapOf(
                AnalysisEngine.OBJECT_TRACKING to { frame: String -> received += "object:$frame" },
                AnalysisEngine.HAND_TRACKING to { frame: String -> received += "hand:$frame" }
            )
        )

        board.setEnabled(AnalysisEngine.OBJECT_TRACKING, true)
        board.setEnabled(AnalysisEngine.HAND_TRACKING, false)
        board.dispatch("frame-1")

        assertEquals(listOf("object:frame-1"), received)
        assertTrue(board.isEnabled(AnalysisEngine.OBJECT_TRACKING))
        assertFalse(board.isEnabled(AnalysisEngine.HAND_TRACKING))
    }

    @Test
    fun togglingOneEngineDoesNotChangeAnother() {
        val board = EngineSwitchboard(emptyMap())
        board.setEnabled(AnalysisEngine.HAND_TRACKING, true)
        board.setEnabled(AnalysisEngine.OBJECT_TRACKING, true)
        board.setEnabled(AnalysisEngine.HAND_TRACKING, false)

        assertTrue(board.isEnabled(AnalysisEngine.OBJECT_TRACKING))
        assertFalse(board.isEnabled(AnalysisEngine.HAND_TRACKING))
    }
}
