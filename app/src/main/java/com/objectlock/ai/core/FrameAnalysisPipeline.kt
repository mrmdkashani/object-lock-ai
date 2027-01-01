package com.objectlock.ai.core

import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean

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
    private val enabled = AtomicBoolean(false)
    private val closed = AtomicBoolean(false)
    private val busy = AtomicBoolean(false)

    fun setEnabled(isEnabled: Boolean) {
        if (!closed.get()) {
            enabled.set(isEnabled)
        }
    }

    fun isEnabled(): Boolean = enabled.get() && !closed.get()

    fun submit(frame: T) {
        if (!isEnabled() || !busy.compareAndSet(false, true)) {
            closeFrame(frame)
            return
        }

        try {
            executor.execute {
                try {
                    if (isEnabled()) {
                        analyzer(frame)
                    }
                } catch (error: Exception) {
                    reportError(error)
                } finally {
                    closeFrame(frame)
                    busy.set(false)
                }
            }
        } catch (error: RejectedExecutionException) {
            busy.set(false)
            closeFrame(frame)
            reportError(error)
        } catch (error: RuntimeException) {
            busy.set(false)
            closeFrame(frame)
            reportError(error)
        }
    }

    override fun close() {
        closed.set(true)
        enabled.set(false)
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
