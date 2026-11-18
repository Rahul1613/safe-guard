package com.safeguard.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SafeGuardApp : Application() {
    override fun onCreate() {
        super.onCreate()
    }
}
