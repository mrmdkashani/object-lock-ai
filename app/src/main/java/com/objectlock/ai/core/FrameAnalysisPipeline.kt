package com.objectlock.ai.core

import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException

/**
 * A single-flight analysis gate for camera frames.
 *
 * At most one frame is queued or being analyzed. Incoming frames are dropped
 * while busy, and every accepted or rejected frame is closed exactly once.
 * The executor is owned by the caller and is never shut down by this class.
 */
class FrameAnalysisPipeline<T : AutoCloseable>(
    private val executor: Executor,
    private val analyzer: (T) -> Unit,
    private val onError: (Throwable) -> Unit = {}
) : AutoCloseable {
    private val stateLock = Any()
    private var enabled = false
    private var closed = false
    private var busy = false
    private var generation = 0L

    fun setEnabled(isEnabled: Boolean) {
        synchronized(stateLock) {
            if (!closed && enabled != isEnabled) {
                enabled = isEnabled
                generation += 1L
            }
        }
    }

    fun isEnabled(): Boolean = synchronized(stateLock) {
        enabled && !closed
    }

    fun submit(frame: T) {
        val submittedGeneration = synchronized(stateLock) {
            if (!enabled || closed || busy) {
                null
            } else {
                busy = true
                generation
            }
        }

        if (submittedGeneration == null) {
            closeFrame(frame)
            return
        }

        try {
            executor.execute {
                try {
                    val shouldAnalyze = synchronized(stateLock) {
                        enabled && !closed && generation == submittedGeneration
                    }
                    if (shouldAnalyze) {
                        analyzer(frame)
                    }
                } catch (error: Exception) {
                    reportError(error)
                } finally {
                    closeFrame(frame)
                    synchronized(stateLock) {
                        busy = false
                    }
                }
            }
        } catch (error: RejectedExecutionException) {
            synchronized(stateLock) {
                busy = false
            }
            closeFrame(frame)
            reportError(error)
        } catch (error: RuntimeException) {
            synchronized(stateLock) {
                busy = false
            }
            closeFrame(frame)
            reportError(error)
        }
    }

    override fun close() {
        synchronized(stateLock) {
            if (!closed) {
                closed = true
                enabled = false
                generation += 1L
            }
        }
    }

    private fun closeFrame(frame: T) {
        try {
            frame.close()
        } catch (error: Exception) {
            reportError(error)
        }
    }

    private fun reportError(error: Throwable) {
        try {
            onError(error)
        } catch (_: Exception) {
            // Error reporting must not break frame ownership or pipeline state.
        }
    }
}
