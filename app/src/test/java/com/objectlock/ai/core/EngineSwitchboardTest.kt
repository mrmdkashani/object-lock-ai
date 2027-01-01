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
    fun handlerCanDisableAnotherEngineDuringDispatch() {
        val received = mutableListOf<String>()
        lateinit var board: EngineSwitchboard
        board = EngineSwitchboard(
            handlers = mapOf(
                AnalysisEngine.OBJECT_TRACKING to {
                    board.setEnabled(AnalysisEngine.HAND_TRACKING, false)
                    received += "object"
                },
                AnalysisEngine.HAND_TRACKING to { received += "hand" }
            )
        )
        board.setEnabled(AnalysisEngine.OBJECT_TRACKING, true)
        board.setEnabled(AnalysisEngine.HAND_TRACKING, true)

        board.dispatch("frame-2")

        assertEquals(listOf("object"), received)
    }

    @Test
    fun togglingOneEngineDoesNotChangeAnother() {
        val board = EngineSwitchboard(
            mapOf(
                AnalysisEngine.OBJECT_TRACKING to { _: String -> Unit },
                AnalysisEngine.HAND_TRACKING to { _: String -> Unit }
            )
        )
        board.setEnabled(AnalysisEngine.HAND_TRACKING, true)
        board.setEnabled(AnalysisEngine.OBJECT_TRACKING, true)
        board.setEnabled(AnalysisEngine.HAND_TRACKING, false)

        assertTrue(board.isEnabled(AnalysisEngine.OBJECT_TRACKING))
        assertFalse(board.isEnabled(AnalysisEngine.HAND_TRACKING))
    }
}
