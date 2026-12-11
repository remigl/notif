package com.notif.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Étapes du test de redémarrage réel, orchestré par ci/emulator-tests.sh. */
@RunWith(AndroidJUnit4::class)
class RebootScenario {
    @Test fun avantRedemarrage() {
        Shell.grant()
        Shell.put(null)
        val r = freshSetting().setMessageAllowed(false)
        assertTrue("résultat = $r", r is ImmersiveSetting.Result.Ok)
        assertEquals("confirmed", Shell.get())
        report("avant redémarrage : choix OFF enregistré")
    }

    @Test fun apresRedemarrage() {
        val s = ImmersiveSetting(target)
        assertEquals(false, s.savedChoice)
        assertEquals("confirmed", Shell.get())
        report("après redémarrage : valeur = ${Shell.get()}, choix = ${s.savedChoice}")
    }
}
