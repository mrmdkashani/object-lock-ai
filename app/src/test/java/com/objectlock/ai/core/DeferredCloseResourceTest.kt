package com.objectlock.ai.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

class DeferredCloseResourceTest {
    @Test
    fun closeWaitsUntilActiveLeaseIsReleased() {
        var releases = 0
        val resource = DeferredCloseResource { releases++ }
        val lease = resource.acquire()

        assertNotNull(lease)
        resource.close()
        assertEquals(0, releases)

        lease!!.close()
        assertEquals(1, releases)
    }

    @Test
    fun closeRejectsNewLeasesAndReleasesAfterAllExistingLeasesFinish() {
        var releases = 0
        val resource = DeferredCloseResource { releases++ }
        val first = resource.acquire()
        val second = resource.acquire()

        resource.close()

        assertNull(resource.acquire())
        assertEquals(0, releases)

        first!!.close()
        assertEquals(0, releases)

        second!!.close()
        assertEquals(1, releases)
    }

    @Test
    fun repeatedCloseAndLeaseCloseReleaseResourceExactlyOnce() {
        var releases = 0
        val resource = DeferredCloseResource { releases++ }
        val lease = resource.acquire()

        resource.close()
        resource.close()
        lease!!.close()
        lease.close()

        assertEquals(1, releases)
    }

    @Test
    fun closeWithoutActiveLeasesReleasesImmediately() {
        var releases = 0
        val resource = DeferredCloseResource { releases++ }

        resource.close()

        assertEquals(1, releases)
        assertNull(resource.acquire())
    }
    @Test
    fun concurrentOwnerCloseAndLastLeaseReleaseStillReleaseExactlyOnce() {
        repeat(50) {
            val releases = AtomicInteger(0)
            val resource = DeferredCloseResource { releases.incrementAndGet() }
            val lease = resource.acquire()!!
            val start = CountDownLatch(1)

            val ownerCloser = Thread {
                start.await()
                resource.close()
            }
            val leaseCloser = Thread {
                start.await()
                lease.close()
            }

            ownerCloser.start()
            leaseCloser.start()
            start.countDown()
            ownerCloser.join()
            leaseCloser.join()

            assertEquals(1, releases.get())
            assertNull(resource.acquire())
        }
    }

}
