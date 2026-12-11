package com.notif.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val fixed = ImmersiveSetting(context).reapplyAfterBoot()
        Log.i("notif", "Démarrage : réglage ${if (fixed) "remis à OFF" else "inchangé"}")
    }
}
