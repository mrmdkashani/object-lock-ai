package com.objectlock.ai.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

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
}
