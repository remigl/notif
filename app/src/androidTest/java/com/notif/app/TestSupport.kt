package com.notif.app

import android.content.Context
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry

/** Accès « shell » (comme adb) pour lire / écrire le réglage indépendamment de l'app. */
object Shell {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    fun run(cmd: String): String {
        val pfd = instrumentation.uiAutomation.executeShellCommand(cmd)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().use { it.readText() }.trim()
    }

    fun get(): String? = run("settings get secure ${ImmersiveSetting.KEY}").takeUnless { it == "null" || it.isEmpty() }

    fun put(value: String?) {
        if (value == null) run("settings delete secure ${ImmersiveSetting.KEY}")
        else run("settings put secure ${ImmersiveSetting.KEY} $value")
    }

    /** Accorder ne tue pas le processus (contrairement à révoquer, fait par le script CI). */
    fun grant() = run("pm grant com.notif.app ${ImmersiveSetting.PERMISSION}")
}

val target: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

/** Nouvel objet avec des préférences vides (comme une app fraîchement installée). */
fun freshSetting(): ImmersiveSetting {
    target.getSharedPreferences(ImmersiveSetting.PREFS, Context.MODE_PRIVATE).edit().clear().commit()
    return ImmersiveSetting(target)
}

fun report(msg: String) = Log.i("NotifTest", msg)
