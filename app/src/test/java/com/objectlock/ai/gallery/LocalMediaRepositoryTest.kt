package com.objectlock.ai.gallery

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LocalMediaRepositoryTest {
    private lateinit var root: File
    private lateinit var repository: LocalMediaRepository

    @Before
    fun setUp() {
        root = Files.createTempDirectory("object-lock-media").toFile()
        repository = LocalMediaRepository(root)
    }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun listsSupportedMediaNewestFirstAndIgnoresOtherFiles() {
        val photo = File(root, "IMG_1.jpg").apply { writeText("photo") }
        val video = File(root, "VID_2.mp4").apply { writeText("video") }
        File(root, "notes.txt").writeText("ignore")
        photo.setLastModified(1_000L)
        video.setLastModified(2_000L)

        val items = repository.list()

        assertEquals(listOf("VID_2.mp4", "IMG_1.jpg"), items.map { it.file.name })
        assertEquals(MediaKind.VIDEO, items.first().kind)
        assertEquals(MediaKind.PHOTO, items.last().kind)
    }

    @Test
    fun deletesOnlyMediaInsideManagedDirectory() {
        val photo = File(root, "IMG_delete.jpg").apply { writeText("photo") }
        val item = repository.list().single()

        assertTrue(repository.delete(item))
        assertFalse(photo.exists())
    }

    @Test
    fun refusesToDeleteFileOutsideManagedDirectory() {
        val outside = File(root.parentFile, "outside-${root.name}.jpg").apply { writeText("keep") }
        val item = MediaItem(outside, MediaKind.PHOTO, outside.lastModified(), outside.length())

        assertFalse(repository.delete(item))
        assertTrue(outside.exists())
        outside.delete()
    }
}
