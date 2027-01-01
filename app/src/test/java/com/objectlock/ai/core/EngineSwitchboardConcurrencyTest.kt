package com.objectlock.ai.core

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineSwitchboardConcurrencyTest {
    @Test
    fun disablingEngineDoesNotWaitForInFlightHandlerToReturn() {
        val handlerStarted = CountDownLatch(1)
        val releaseHandler = CountDownLatch(1)
        val toggleCompleted = CountDownLatch(1)
        val board = EngineSwitchboard(
            mapOf(
                AnalysisEngine.OBJECT_TRACKING to { _: String ->
                    handlerStarted.countDown()
                    releaseHandler.await(5, TimeUnit.SECONDS)
                }
            )
        )
        board.setEnabled(AnalysisEngine.OBJECT_TRACKING, true)

        val dispatchThread = Thread { board.dispatch("frame-1") }.apply {
            isDaemon = true
            start()
        }
        assertTrue(handlerStarted.await(2, TimeUnit.SECONDS))

        val toggleThread = Thread {
            board.setEnabled(AnalysisEngine.OBJECT_TRACKING, false)
            toggleCompleted.countDown()
        }.apply {
            isDaemon = true
            start()
        }

        val toggledWithoutWaiting = try {
            toggleCompleted.await(1, TimeUnit.SECONDS)
        } finally {
            releaseHandler.countDown()
            dispatchThread.join(2_000)
            toggleThread.join(2_000)
        }

        assertTrue(
            "Engine state changes must not block behind a running analysis handler",
            toggledWithoutWaiting
        )
    }
}
