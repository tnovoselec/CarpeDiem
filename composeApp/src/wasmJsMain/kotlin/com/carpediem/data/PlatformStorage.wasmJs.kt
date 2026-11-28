package com.carpediem.data

import kotlinx.browser.window

private const val STORAGE_KEY = "carpediem_v1_snapshot"

class WasmLocalStoragePlatformStorage : PlatformStorage {

    override fun read(): String? =
        runCatching { window.localStorage.getItem(STORAGE_KEY) }.getOrNull()

    override fun write(value: String) {
        runCatching { window.localStorage.setItem(STORAGE_KEY, value) }
    }

    override fun clear() {
        runCatching { window.localStorage.removeItem(STORAGE_KEY) }
    }
}

actual fun createPlatformStorage(): PlatformStorage = WasmLocalStoragePlatformStorage()
