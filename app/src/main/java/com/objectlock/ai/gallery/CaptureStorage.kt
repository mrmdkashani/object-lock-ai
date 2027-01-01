package com.objectlock.ai.gallery

import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Creates unique capture paths in the app-private media directory and removes
 * partial outputs only when they resolve inside that directory.
 */
class CaptureStorage(private val directory: File) {

    fun newPhotoFile(): File? = newCaptureFile("IMG", ".jpg")

    fun newVideoFile(): File? = newCaptureFile("VID", ".mp4")

    fun deleteIncomplete(file: File): Boolean {
        return try {
            val rootPath = directory.canonicalFile.toPath()
            val targetPath = file.canonicalFile.toPath()
            if (targetPath == rootPath || !targetPath.startsWith(rootPath) || !file.isFile) {
                false
            } else {
                file.delete()
            }
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun newCaptureFile(prefix: String, extension: String): File? {
        return try {
            if (!directory.exists() && !directory.mkdirs()) return null
            if (!directory.isDirectory) return null
            File(directory, "${prefix}_${UUID.randomUUID()}${extension}")
        } catch (_: SecurityException) {
            null
        }
    }
}
