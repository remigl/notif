package com.notif.shell

import android.app.Application
import com.google.android.material.color.DynamicColors

class ShellApp : Application() {
    override fun onCreate() {
        super.onCreate()
        DynamicColors.applyToActivitiesIfAvailable(this)
    }
}
