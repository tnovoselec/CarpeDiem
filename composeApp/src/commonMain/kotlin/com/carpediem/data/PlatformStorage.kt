package com.carpediem.data

interface PlatformStorage {
    fun read(): String?
    fun write(value: String)
    fun clear()
}

expect fun createPlatformStorage(): PlatformStorage
