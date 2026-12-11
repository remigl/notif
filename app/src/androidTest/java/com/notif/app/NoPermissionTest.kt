package com.notif.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** Lancé par le script CI APRÈS avoir révoqué l'autorisation. */
@RunWith(AndroidJUnit4::class)
class NoPermissionTest {
    @Test fun sansAutorisationRienNeChange() {
        val before = Shell.get()
        val s = freshSetting()
        assertFalse(s.hasPermission())
        assertEquals(ImmersiveSetting.Result.NoPermission, s.setMessageAllowed(false))
        assertEquals(ImmersiveSetting.Result.NoPermission, s.setMessageAllowed(true))
        assertEquals(before, Shell.get())
        assertEquals(null, s.savedChoice)
        report("sans autorisation : valeur inchangée ($before)")
    }
}
