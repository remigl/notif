package com.notif.app

import android.app.Application
import com.google.android.material.color.DynamicColors

class NotifApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Couleurs Material You (fond d'écran) sur Android 12+.
        DynamicColors.applyToActivitiesIfAvailable(this)
    }
}
