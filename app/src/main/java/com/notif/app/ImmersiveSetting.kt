package com.notif.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * Pilote Settings.Secure.IMMERSIVE_MODE_CONFIRMATIONS.
 *
 * La constante est cachée (@hide) dans le SDK, on utilise donc sa clé texte.
 * - "confirmed"     → Android considère le message comme déjà lu : il ne s'affiche plus (OFF).
 * - toute autre valeur ou absente → le message peut s'afficher (ON).
 *
 * Chaque écriture est relue : le résultat n'est un succès que si le système
 * renvoie bien la valeur attendue.
 */
class ImmersiveSetting(context: Context) {

    sealed interface Result {
        /** Écrit et vérifié. [value] = valeur relue après l'écriture. */
        data class Ok(val value: String?) : Result
        /** WRITE_SECURE_SETTINGS n'est pas accordée. */
        data object NoPermission : Result
        /** L'écriture n'a pas pris : la valeur relue n'est pas celle attendue. */
        data class NotApplied(val value: String?) : Result
        data class Failed(val error: Throwable) : Result
    }

    private val app = context.applicationContext
    private val resolver = app.contentResolver
    private val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun hasPermission(): Boolean =
        app.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    /** Valeur actuelle du réglage, null s'il est absent. */
    fun read(): String? = Settings.Secure.getString(resolver, KEY)

    /** true = le message plein écran peut s'afficher (interrupteur ON). */
    fun isMessageAllowed(value: String? = read()): Boolean = value != CONFIRMED

    /** Dernier choix fait dans l'app, null si aucun. */
    val savedChoice: Boolean?
        get() = if (prefs.contains(P_CHOICE)) prefs.getBoolean(P_CHOICE, true) else null

    val hasSavedOriginal: Boolean get() = prefs.getBoolean(P_HAS_ORIGINAL, false)
    val savedOriginal: String? get() = prefs.getString(P_ORIGINAL, null)

    fun setMessageAllowed(allow: Boolean): Result {
        if (!hasPermission()) return Result.NoPermission
        return try {
            if (allow) {
                // Restaure la valeur d'avant le passage à OFF. Si elle était absente,
                // ou si c'était déjà "confirmed" (message déjà masqué), on supprime
                // le réglage : sinon ON n'autoriserait pas le message.
                val original = if (hasSavedOriginal) savedOriginal else null
                write(original?.takeIf { it != CONFIRMED })
            } else {
                if (!hasSavedOriginal) {
                    prefs.edit()
                        .putBoolean(P_HAS_ORIGINAL, true)
                        .putString(P_ORIGINAL, read())
                        .commit()
                }
                write(CONFIRMED)
            }

            val now = read()
            if (isMessageAllowed(now) != allow) return Result.NotApplied(now)

            prefs.edit().apply {
                putBoolean(P_CHOICE, allow)
                if (allow) { remove(P_HAS_ORIGINAL); remove(P_ORIGINAL) }
            }.commit()
            Result.Ok(now)
        } catch (e: SecurityException) {
            Result.NoPermission
        } catch (e: Exception) {
            Result.Failed(e)
        }
    }

    /**
     * Au démarrage : si le dernier choix était OFF et que le réglage a été perdu,
     * on le remet. Le choix ON n'est pas forcé : si l'utilisateur appuie sur « OK »
     * dans le message, Android écrit lui-même "confirmed" et l'app l'affiche honnêtement.
     * @return true si une correction a été faite et vérifiée.
     */
    fun reapplyAfterBoot(): Boolean {
        if (savedChoice != false || !hasPermission()) return false
        if (!isMessageAllowed()) return false
        return setMessageAllowed(false) is Result.Ok
    }

    private fun write(value: String?) {
        if (value == null) {
            // Équivalent de « settings delete ». Repli sur une valeur nulle si la
            // suppression n'est pas prise en charge.
            val deleted = runCatching {
                resolver.delete(Settings.Secure.getUriFor(KEY), null, null)
            }.getOrDefault(0)
            if (deleted > 0 || read() == null) return
        }
        check(Settings.Secure.putString(resolver, KEY, value)) {
            "Le système a refusé l'écriture du réglage"
        }
    }

    companion object {
        const val KEY = "immersive_mode_confirmations"
        const val CONFIRMED = "confirmed"
        const val PERMISSION = "android.permission.WRITE_SECURE_SETTINGS"
        internal const val PREFS = "notif"
        private const val P_CHOICE = "message_allowed"
        private const val P_HAS_ORIGINAL = "has_original"
        private const val P_ORIGINAL = "original_value"
    }
}
