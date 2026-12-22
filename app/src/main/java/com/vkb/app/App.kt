package com.vkb.app

import android.app.Application
import org.lsposed.hiddenapibypass.HiddenApiBypass

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        try { HiddenApiBypass.addHiddenApiExemptions("L") } catch (_: Throwable) { }
        Settings.init(this)
        Backend.init(this)
    }
}
