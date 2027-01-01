package com.objectlock.ai.gallery

import java.io.File
import java.util.Locale

enum class MediaKind { PHOTO, VIDEO }

data class MediaItem(
    val file: File,
    val kind: MediaKind,
    val modifiedAtMillis: Long,
    val sizeBytes: Long
)

class LocalMediaRepository(private val directory: File) {
    fun list(): List<MediaItem> {
        if (!directory.isDirectory) return emptyList()
        return directory.listFiles()
            .orEmpty()
            .filter { it.isFile && kindFor(it) != null }
            .map { file ->
                MediaItem(
                    file = file,
                    kind = requireNotNull(kindFor(file)),
                    modifiedAtMillis = file.lastModified(),
                    sizeBytes = file.length()
                )
            }
            .sortedByDescending { it.modifiedAtMillis }
    }

    fun delete(item: MediaItem): Boolean {
        val rootPath = directory.canonicalFile.toPath()
        val targetPath = item.file.canonicalFile.toPath()
        if (targetPath == rootPath || !targetPath.startsWith(rootPath)) return false
        if (!item.file.isFile || kindFor(item.file) == null) return false
        return item.file.delete()
    }

    private fun kindFor(file: File): MediaKind? =
        when (file.extension.lowercase(Locale.ROOT)) {
            "jpg", "jpeg", "png" -> MediaKind.PHOTO
            "mp4" -> MediaKind.VIDEO
            else -> null
        }
}
