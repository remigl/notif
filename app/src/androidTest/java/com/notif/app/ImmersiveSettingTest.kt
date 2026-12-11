package com.notif.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Tests 1 à 4 + persistance : nécessite l'autorisation (accordée par le script). */
@RunWith(AndroidJUnit4::class)
class ImmersiveSettingTest {
    private var before: String? = null

    @Before fun setUp() {
        Shell.grant()
        before = Shell.get()
    }

    @After fun tearDown() {
        Shell.put(before)
        freshSetting()
    }

    @Test fun permissionAccordee() {
        assertTrue(ImmersiveSetting(target).hasPermission())
    }

    @Test fun lectureDuParametre() {
        Shell.put(ImmersiveSetting.CONFIRMED)
        assertEquals("confirmed", ImmersiveSetting(target).read())
        Shell.put(null)
        assertNull(ImmersiveSetting(target).read())
        report("lecture OK")
    }

    @Test fun offEcritConfirmed() {
        Shell.put(null)
        val s = freshSetting()
        val r = s.setMessageAllowed(false)
        assertTrue("résultat = $r", r is ImmersiveSetting.Result.Ok)
        assertEquals("confirmed", Shell.get())
        assertFalse(s.isMessageAllowed())
        assertEquals(false, s.savedChoice)
        report("OFF -> ${Shell.get()}")
    }

    @Test fun onRestaureValeurAbsente() {
        Shell.put(null)
        val s = freshSetting()
        s.setMessageAllowed(false)
        val r = s.setMessageAllowed(true)
        assertTrue("résultat = $r", r is ImmersiveSetting.Result.Ok)
        assertNull(Shell.get())
        assertTrue(s.isMessageAllowed())
        report("ON (origine absente) -> ${Shell.get()}")
    }

    @Test fun onRestaureValeurExacte() {
        Shell.put("com.exemple.video")
        val s = freshSetting()
        s.setMessageAllowed(false)
        assertEquals("confirmed", Shell.get())
        s.setMessageAllowed(true)
        assertEquals("com.exemple.video", Shell.get())
        report("ON (origine com.exemple.video) -> ${Shell.get()}")
    }

    @Test fun origineDejaConfirmedDonneVraimentOn() {
        Shell.put(ImmersiveSetting.CONFIRMED)
        val s = freshSetting()
        s.setMessageAllowed(false)
        s.setMessageAllowed(true)
        assertNull(Shell.get())
        assertTrue(s.isMessageAllowed())
    }

    @Test fun valeurOriginaleConserveeEntreDeuxLancements() {
        Shell.put("abc")
        freshSetting().setMessageAllowed(false)
        // Nouvel objet = app relancée : la valeur d'origine vient du stockage.
        val relance = ImmersiveSetting(target)
        assertTrue(relance.hasSavedOriginal)
        assertEquals("abc", relance.savedOriginal)
        relance.setMessageAllowed(true)
        assertEquals("abc", Shell.get())
    }

    @Test fun receiverDemarrageRemetOff() {
        Shell.put(null)
        freshSetting().setMessageAllowed(false)
        Shell.put(null) // le téléphone a « perdu » le réglage
        BootReceiver().onReceive(target, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals("confirmed", Shell.get())
    }

    @Test fun receiverDemarrageNeForcePasOn() {
        Shell.put(null)
        val s = freshSetting()
        s.setMessageAllowed(false)
        s.setMessageAllowed(true)
        Shell.put(ImmersiveSetting.CONFIRMED) // l'utilisateur a appuyé sur « OK » dans le message
        BootReceiver().onReceive(target, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals("confirmed", Shell.get())
    }
}
