package com.saiful.vipremote

import android.content.Context

object AppContextHolder {
    @Volatile
    private var appContext: Context? = null

    val context: Context
        get() = checkNotNull(appContext) { "AppContextHolder must be initialized before use." }

    fun init(context: Context) {
        appContext = context.applicationContext
    }
}
