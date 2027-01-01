package com.objectlock.ai.gallery

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureStorageTest {
    @Test
    fun createsPrivateCaptureDirectoryAndUniquePhotoFiles() {
        val root = Files.createTempDirectory("object-lock-captures").toFile()
        try {
            val directory = File(root, "captures")
            val storage = CaptureStorage(directory)

            val first = storage.newPhotoFile()
            val second = storage.newPhotoFile()

            assertNotNull(first)
            assertNotNull(second)
            assertTrue(directory.isDirectory)
            assertEquals(directory.canonicalFile, first!!.parentFile.canonicalFile)
            assertTrue(first.name.endsWith(".jpg"))
            assertNotEquals(first.name, second!!.name)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun returnsNullWhenCaptureDirectoryCannotBeCreated() {
        val root = Files.createTempDirectory("object-lock-captures").toFile()
        try {
            val blocker = File(root, "not-a-directory")
            assertTrue(blocker.writeText("block").let { blocker.isFile })

            val storage = CaptureStorage(File(blocker, "captures"))
            assertNull(storage.newVideoFile())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun deletesOnlyIncompleteFilesInsideCaptureDirectory() {
        val root = Files.createTempDirectory("object-lock-captures").toFile()
        try {
            val directory = File(root, "captures").apply { mkdirs() }
            val inside = File(directory, "partial.mp4").apply { writeText("partial") }
            val outside = File(root, "keep.txt").apply { writeText("keep") }
            val storage = CaptureStorage(directory)

            assertTrue(storage.deleteIncomplete(inside))
            assertFalse(inside.exists())
            assertFalse(storage.deleteIncomplete(outside))
            assertTrue(outside.exists())
        } finally {
            root.deleteRecursively()
        }
    }
}
