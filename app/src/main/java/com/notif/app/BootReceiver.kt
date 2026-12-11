package com.notif.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val setting = ImmersiveSetting(context)
        val before = setting.read()
        val fixed = setting.reapplyAfterBoot()
        Log.i(
            "notif",
            "Démarrage : choix=${setting.savedChoice} autorisation=${setting.hasPermission()} " +
                "valeur=$before -> ${if (fixed) "remis à OFF" else "inchangé"}"
        )
    }
}
