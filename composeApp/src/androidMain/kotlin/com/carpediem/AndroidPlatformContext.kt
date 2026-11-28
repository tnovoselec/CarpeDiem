package com.carpediem

import android.content.Context

object AndroidPlatformContext {
    private var context: Context? = null

    fun init(appContext: Context) {
        context = appContext.applicationContext
    }

    fun requireContext(): Context =
        requireNotNull(context) {
            "AndroidPlatformContext.init(context) must be called before accessing platform services."
        }
}
