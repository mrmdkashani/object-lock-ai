package com.objectlock.ai.core

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Defers releasing a resource until every active operation has finished.
 *
 * Closing the owner prevents new leases. Existing leases remain valid and
 * the release callback runs exactly once after the final lease is closed.
 */
internal class DeferredCloseResource(
    private val releaseResource: () -> Unit
) : AutoCloseable {
    private val lock = Any()
    private var closeRequested = false
    private var activeLeases = 0
    private var released = false

    fun acquire(): Lease? = synchronized(lock) {
        if (closeRequested || released) {
            null
        } else {
            activeLeases += 1
            Lease(this)
        }
    }

    override fun close() {
        val shouldRelease = synchronized(lock) {
            closeRequested = true
            markReleasedIfIdle()
        }
        if (shouldRelease) releaseResource()
    }

    private fun releaseLease() {
        val shouldRelease = synchronized(lock) {
            check(activeLeases > 0) { "No active resource lease to release." }
            activeLeases -= 1
            markReleasedIfIdle()
        }
        if (shouldRelease) releaseResource()
    }

    private fun markReleasedIfIdle(): Boolean {
        if (closeRequested && activeLeases == 0 && !released) {
            released = true
            return true
        }
        return false
    }

    class Lease internal constructor(
        private val owner: DeferredCloseResource
    ) : AutoCloseable {
        private val closed = AtomicBoolean(false)

        override fun close() {
            if (closed.compareAndSet(false, true)) {
                owner.releaseLease()
            }
        }
    }
}
