package com.example

import android.app.Application

class WebForgeApplication : Application() {
    override fun onCreate() {
        CrashReporter.install(this)
        super.onCreate()
    }
}
