package com.carpediem.data

import platform.Foundation.NSUserDefaults

private const val STORAGE_KEY = "carpediem_v1_snapshot"

class IosUserDefaultsPlatformStorage(
    private val defaults: NSUserDefaults = NSUserDefaults.standardUserDefaults,
) : PlatformStorage {

    override fun read(): String? = defaults.stringForKey(STORAGE_KEY)

    override fun write(value: String) {
        defaults.setObject(value, forKey = STORAGE_KEY)
    }

    override fun clear() {
        defaults.removeObjectForKey(STORAGE_KEY)
    }
}

actual fun createPlatformStorage(): PlatformStorage = IosUserDefaultsPlatformStorage()
