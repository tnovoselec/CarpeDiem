package com.carpediem.data

import com.carpediem.AndroidPlatformContext
import java.io.File

private const val STORAGE_FILE_NAME = "carpediem_v1.json"

class AndroidFilePlatformStorage(
    private val targetFile: File,
) : PlatformStorage {

    override fun read(): String? {
        if (!targetFile.exists()) return null
        return runCatching { targetFile.readText(Charsets.UTF_8) }.getOrNull()
    }

    override fun write(value: String) {
        val parent = targetFile.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tempFile = File(parent, "${targetFile.name}.tmp")
        tempFile.writeText(value, Charsets.UTF_8)
        if (!tempFile.renameTo(targetFile)) {
            targetFile.writeText(value, Charsets.UTF_8)
            tempFile.delete()
        }
    }

    override fun clear() {
        if (targetFile.exists()) {
            targetFile.delete()
        }
    }
}

actual fun createPlatformStorage(): PlatformStorage {
    val context = AndroidPlatformContext.requireContext()
    return AndroidFilePlatformStorage(File(context.filesDir, STORAGE_FILE_NAME))
}
