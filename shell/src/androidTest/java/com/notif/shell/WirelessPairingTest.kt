package com.notif.shell

import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiScrollable
import androidx.test.uiautomator.UiSelector
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Parcours complet, comme un utilisateur sans ordinateur :
 * Paramètres > Débogage sans fil > « Associer avec un code » → l'app appaire avec ce code,
 * se connecte au débogage sans fil du téléphone, lance pm grant pour notif et vérifie.
 */
@RunWith(AndroidJUnit4::class)
class WirelessPairingTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(inst)
    private val ctx get() = inst.targetContext
    private val ipPort = Regex("""(\d{1,3}(?:\.\d{1,3}){3}):(\d{2,5})""")

    private fun shell(cmd: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand(cmd))
            .bufferedReader().use { it.readText() }.trim()

    private fun report(msg: String) = Log.i("ShellTest", msg)

    private fun findIpPort(): Pair<String, Int>? {
        for (o in device.findObjects(By.textContains(":"))) {
            val m = ipPort.find(o.text ?: continue) ?: continue
            return m.groupValues[1] to m.groupValues[2].toInt()
        }
        return null
    }

    private fun openWirelessDebugging() {
        shell("am start -a android.settings.APPLICATION_DEVELOPMENT_SETTINGS")
        assertTrue("Options de développement non ouvertes",
            device.wait(Until.hasObject(By.pkg("com.android.settings")), 10_000))
        SystemClock.sleep(1_500)
        UiScrollable(UiSelector().scrollable(true)).scrollTextIntoView("Wireless debugging")
        device.findObject(By.text("Wireless debugging")).click()
        assertTrue("Écran Débogage sans fil non ouvert",
            device.wait(Until.hasObject(By.text("Use wireless debugging")), 10_000))

        // Comme l'utilisateur : activer l'interrupteur puis « Autoriser » sur ce réseau.
        if (!device.wait(Until.hasObject(By.textContains("Pair device with pairing code")), 2_000)) {
            device.findObject(By.text("Use wireless debugging")).click()
            val allow = device.wait(Until.findObject(By.res("android", "button1")), 10_000)
                ?: device.wait(Until.findObject(By.text("Allow")), 2_000)
            assertNotNull("Fenêtre « Autoriser le débogage sans fil » absente", allow)
            report("Fenêtre d'autorisation : « ${allow.text} »")
            allow.click()
        }
        assertTrue("Débogage sans fil non activé",
            device.wait(Until.hasObject(By.textContains("Pair device with pairing code")), 15_000))
        report("Débogage sans fil activé (adb_wifi_enabled = ${shell("settings get global adb_wifi_enabled")})")
    }

    @Test fun appairerConnecterAutoriserNotif() {
        shell("settings put global development_settings_enabled 1")
        shell("settings put global adb_wifi_enabled 1")
        SystemClock.sleep(3_000)
        report("adb_wifi_enabled = ${shell("settings get global adb_wifi_enabled")}")

        openWirelessDebugging()
        var connect: Pair<String, Int>? = null
        for (i in 0 until 20) { connect = findIpPort(); if (connect != null) break; SystemClock.sleep(500) }
        assertNotNull("Adresse IP et port du débogage sans fil introuvables à l'écran", connect)
        report("Débogage sans fil actif sur ${connect!!.first}:${connect.second}")

        // Fenêtre « Associer avec un code » : on lit le code comme le ferait l'utilisateur.
        device.findObject(By.textContains("Pair device with pairing code")).click()
        val codeView = device.wait(Until.findObject(By.res("com.android.settings", "pairing_code")), 10_000)
        assertNotNull("Code d'appairage non affiché", codeView)
        val code = codeView.text
        val pairPort = ipPort.find(device.findObject(By.res("com.android.settings", "ip_addr")).text)!!
            .groupValues[2].toInt()
        report("Fenêtre d'appairage : code à ${code.length} chiffres, port $pairPort")

        // 1. Appairage par l'app
        val t0 = SystemClock.elapsedRealtime()
        Adb.pair(ctx, pairPort, code)
        report("Appairage réussi en ${SystemClock.elapsedRealtime() - t0} ms")
        assertTrue(Adb.isPaired(ctx))

        // 2. Connexion + commande shell
        val idRes = Adb.run(ctx, "id", connect.second)
        val id = idRes.output
        report("adb shell id -> ${id.trim()} (code ${idRes.exitCode})")
        assertEquals(0, idRes.exitCode)
        val bad = Adb.run(ctx, "ls /dossier-inexistant", connect.second)
        report("commande en erreur -> code ${bad.exitCode}")
        assertTrue(bad.exitCode != null && bad.exitCode != 0)
        assertTrue("La commande ne tourne pas en tant que shell : $id", id.contains("uid=2000(shell)"))

        // 3. L'autorisation de notif, exactement comme le bouton « Autoriser notif »
        assertTrue("notif doit être installée pour ce test", Adb.isNotifInstalled(ctx))
        Adb.setNotifPermission(ctx, false, connect.second)
        assertFalse(Adb.notifHasPermission(ctx))
        Adb.setNotifPermission(ctx, true, connect.second)
        assertTrue(Adb.notifHasPermission(ctx))
        assertEquals(
            "granted=true",
            shell("dumpsys package ${Adb.NOTIF_PKG}").lineSequence()
                .first { "WRITE_SECURE_SETTINGS:" in it }.substringAfter(": ").substringBefore(",").trim()
        )
        report("pm grant WRITE_SECURE_SETTINGS pour notif : accordée et vérifiée")

        // 4. Reconnexion sans port, découverte automatique (mDNS) comme dans l'app
        Adb.disconnect(ctx)
        val mdns = runCatching { Adb.exec(ctx, "echo mdns-ok").trim() }
        report("Connexion automatique (mDNS) : ${mdns.getOrElse { "échec — ${it.message}" }}")
        Adb.disconnect(ctx)
        device.pressHome()
    }
}
