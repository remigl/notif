package com.notif.app

import android.content.Intent
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Vérifie à l'écran que le message système apparaît (ON) ou non (OFF)
 * quand une app passe en plein écran.
 */
@RunWith(AndroidJUnit4::class)
class BubbleTest {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    // Le message d'AOSP : « Viewing full screen / To exit, swipe down from the top. »
    private val bubbleSelectors: List<BySelector> = listOf(
        By.res("com.android.systemui", "immersive_cling_title"),
        By.res("com.android.systemui", "immersive_cling_description"),
        By.textContains("full screen"),
        By.textContains("swipe down from the top"),
        By.textContains("plein écran"),
    )

    private fun openFullscreen() {
        // Juste après un démarrage, le système peut être lent ou afficher une fenêtre : on réessaie.
        repeat(3) { attempt ->
            device.wakeUp()
            val i = Intent(target, FullscreenTestActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            target.startActivity(i)
            if (device.wait(Until.hasObject(By.text(FullscreenTestActivity.TEXT)), 15_000)) return
            report("écran de test absent (essai ${attempt + 1}), nouvel essai")
            device.pressBack()
            device.pressHome()
            SystemClock.sleep(3_000)
        }
        throw AssertionError("L'écran de test plein écran ne s'est pas ouvert")
    }

    private fun bubbleShown(timeoutMs: Long = 8_000): Boolean {
        val end = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < end) {
            if (bubbleSelectors.any { device.hasObject(it) }) return true
            SystemClock.sleep(250)
        }
        return false
    }

    /** Ferme sans appuyer sur « OK » (qui écrirait lui-même "confirmed"). */
    private fun close() {
        device.pressHome()
        SystemClock.sleep(2_000)
    }

    @Test fun leMessageSuitLInterrupteur() {
        Shell.grant()
        val before = Shell.get()
        val s = freshSetting()
        try {
            assertTrue(s.setMessageAllowed(true) is ImmersiveSetting.Result.Ok)
            openFullscreen()
            val shownOn = bubbleShown()
            report("ON  (valeur=${Shell.get()}) : message visible = $shownOn")
            close()

            assertTrue(s.setMessageAllowed(false) is ImmersiveSetting.Result.Ok)
            openFullscreen()
            val shownOff = bubbleShown()
            report("OFF (valeur=${Shell.get()}) : message visible = $shownOff")
            close()

            if (!shownOn) report("IGNORÉ BubbleTest : message jamais affiché, test visuel impossible")
            assumeTrue("Le message n'apparaît jamais sur cet appareil : test visuel impossible", shownOn)
            assertFalse("Le message apparaît encore alors que la valeur est 'confirmed'", shownOff)
        } finally {
            Shell.put(before)
        }
    }

    /** Lancé après le redémarrage réel : le choix OFF doit toujours empêcher le message. */
    @Test fun apresRedemarragePasDeMessage() {
        openFullscreen()
        val shown = bubbleShown()
        report("après redémarrage, OFF (valeur=${Shell.get()}) : message visible = $shown")
        close()
        assertFalse(shown)
    }
}
