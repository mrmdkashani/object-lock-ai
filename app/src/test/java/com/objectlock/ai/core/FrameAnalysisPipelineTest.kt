package com.objectlock.ai.core

import java.util.ArrayDeque
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameAnalysisPipelineTest {
    private class QueuedExecutor : Executor {
        private val tasks = ArrayDeque<Runnable>()
        override fun execute(command: Runnable) {
            tasks.addLast(command)
        }
        fun runNext() {
            tasks.removeFirst().run()
        }
        fun size(): Int = tasks.size
    }

    private class TestFrame : AutoCloseable {
        var closeCount = 0
        override fun close() {
            closeCount += 1
        }
    }

    @Test
    fun enabledPipelineAnalyzesAndClosesFrame() {
        val executor = QueuedExecutor()
        val analyzed = mutableListOf<TestFrame>()
        val pipeline = FrameAnalysisPipeline<TestFrame>(executor = executor, analyzer = { analyzed += it })
        val frame = TestFrame()
        pipeline.setEnabled(true)

        pipeline.submit(frame)
        assertTrue(analyzed.isEmpty())
        assertEquals(1, executor.size())

        executor.runNext()

        assertEquals(listOf(frame), analyzed)
        assertEquals(1, frame.closeCount)
    }

    @Test
    fun dropsIncomingFrameWhileAnalysisIsBusyAndClosesIt() {
        val executor = QueuedExecutor()
        val analyzed = mutableListOf<TestFrame>()
        val pipeline = FrameAnalysisPipeline<TestFrame>(executor = executor, analyzer = { analyzed += it })
        val first = TestFrame()
        val dropped = TestFrame()
        pipeline.setEnabled(true)

        pipeline.submit(first)
        pipeline.submit(dropped)

        assertEquals(1, executor.size())
        assertEquals(1, dropped.closeCount)
        executor.runNext()
        assertEquals(listOf(first), analyzed)
        assertEquals(1, first.closeCount)
    }

    @Test
    fun disabledPipelineClosesFrameWithoutAnalyzing() {
        val executor = QueuedExecutor()
        var analyzed = false
        val pipeline = FrameAnalysisPipeline<TestFrame>(executor = executor, analyzer = { analyzed = true })
        val frame = TestFrame()

        pipeline.submit(frame)

        assertFalse(analyzed)
        assertEquals(0, executor.size())
        assertEquals(1, frame.closeCount)
    }

    @Test
    fun analyzerFailureStillClosesFrameAndReleasesPipelineForNextFrame() {
        val executor = QueuedExecutor()
        var calls = 0
        val errors = mutableListOf<Throwable>()
        val pipeline = FrameAnalysisPipeline<TestFrame>(
            executor = executor,
            analyzer = {
                calls += 1
                if (calls == 1) error("synthetic inference failure")
            },
            onError = { errors += it }
        )
        val first = TestFrame()
        val second = TestFrame()
        pipeline.setEnabled(true)

        pipeline.submit(first)
        executor.runNext()
        pipeline.submit(second)
        executor.runNext()

        assertEquals(2, calls)
        assertEquals(1, first.closeCount)
        assertEquals(1, second.closeCount)
        assertEquals(1, errors.size)
    }

    @Test
    fun disableThenReenableDoesNotRunAFrameQueuedByThePreviousGeneration() {
        val executor = QueuedExecutor()
        var analyzed = false
        val pipeline = FrameAnalysisPipeline<TestFrame>(executor = executor, analyzer = { analyzed = true })
        val staleFrame = TestFrame()
        pipeline.setEnabled(true)

        pipeline.submit(staleFrame)
        pipeline.setEnabled(false)
        pipeline.setEnabled(true)
        executor.runNext()

        assertFalse(analyzed)
        assertEquals(1, staleFrame.closeCount)
    }

    @Test
    fun closingPipelinePreventsQueuedInferenceAndClosesFrame() {
        val executor = QueuedExecutor()
        var analyzed = false
        val pipeline = FrameAnalysisPipeline<TestFrame>(
            executor = executor,
            analyzer = { analyzed = true }
        )
        val frame = TestFrame()
        pipeline.setEnabled(true)

        pipeline.submit(frame)
        pipeline.close()
        executor.runNext()

        assertFalse(analyzed)
        assertEquals(1, frame.closeCount)
    }

    @Test
    fun executorRejectionClosesFrameReportsErrorAndReleasesBusyGate() {
        var executions = 0
        val errors = mutableListOf<Throwable>()
        val executor = Executor {
            executions += 1
            throw RejectedExecutionException("executor unavailable")
        }
        val pipeline = FrameAnalysisPipeline<TestFrame>(
            executor = executor,
            analyzer = {},
            onError = { errors += it }
        )
        val first = TestFrame()
        val second = TestFrame()
        pipeline.setEnabled(true)

        pipeline.submit(first)
        pipeline.submit(second)

        assertEquals(2, executions)
        assertEquals(1, first.closeCount)
        assertEquals(1, second.closeCount)
        assertEquals(2, errors.size)
    }

    @Test
    fun throwingErrorCallbackDoesNotPreventNextFrameFromBeingAnalyzed() {
        val executor = QueuedExecutor()
        var calls = 0
        val pipeline = FrameAnalysisPipeline<TestFrame>(
            executor = executor,
            analyzer = {
                calls += 1
                if (calls == 1) error("first frame fails")
            },
            onError = { throw IllegalStateException("reporting failed") }
        )
        val first = TestFrame()
        val second = TestFrame()
        pipeline.setEnabled(true)

        pipeline.submit(first)
        executor.runNext()
        pipeline.submit(second)
        executor.runNext()

        assertEquals(2, calls)
        assertEquals(1, first.closeCount)
        assertEquals(1, second.closeCount)
    }

    @Test
    fun concurrentSubmissionsAcceptOnlyOneFrameAndCloseTheOther() {
        val taskCount = AtomicInteger(0)
        val queuedTask = AtomicReference<Runnable?>(null)
        val executor = Executor { task ->
            taskCount.incrementAndGet()
            queuedTask.set(task)
        }
        var analyzed = 0
        val pipeline = FrameAnalysisPipeline<TestFrame>(
            executor = executor,
            analyzer = { analyzed += 1 }
        )
        val first = TestFrame()
        val second = TestFrame()
        pipeline.setEnabled(true)

        val start = java.util.concurrent.CountDownLatch(1)
        val ready = java.util.concurrent.CountDownLatch(2)
        val threadA = Thread {
            ready.countDown()
            start.await()
            pipeline.submit(first)
        }
        val threadB = Thread {
            ready.countDown()
            start.await()
            pipeline.submit(second)
        }
        threadA.start()
        threadB.start()
        ready.await()
        start.countDown()
        threadA.join()
        threadB.join()

        assertEquals(1, taskCount.get())
        assertEquals(1, first.closeCount + second.closeCount)
        queuedTask.get()!!.run()
        assertEquals(1, analyzed)
        assertEquals(1, first.closeCount)
        assertEquals(1, second.closeCount)
    }

}
