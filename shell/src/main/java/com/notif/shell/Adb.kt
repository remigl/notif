package com.notif.shell

import android.content.Context
import android.content.pm.PackageManager
import io.github.muntashirakon.adb.AdbPairingRequiredException
import java.io.IOException

/** Opérations haut niveau. Toutes bloquantes : à appeler hors du thread principal. */
object Adb {
    const val LOCALHOST = "127.0.0.1"
    const val NOTIF_PKG = "com.notif.app"
    const val PERMISSION = "android.permission.WRITE_SECURE_SETTINGS"
    const val GRANT = "pm grant $NOTIF_PKG $PERMISSION"
    const val REVOKE = "pm revoke $NOTIF_PKG $PERMISSION"

    private const val PREFS = "shell"

    fun isPaired(ctx: Context) = prefs(ctx).getBoolean("paired", false)

    /** Appairage avec le code à 6 chiffres affiché par « Associer l'appareil avec un code ». */
    fun pair(ctx: Context, port: Int, code: String, host: String = LOCALHOST) {
        val clean = code.filter { it.isDigit() }
        require(clean.length == 6) { "Le code d'appairage doit faire 6 chiffres" }
        try {
            AdbManager.get(ctx).pair(host, port, clean)
        } catch (e: Exception) {
            throw IOException("Appairage refusé (code ou port incorrect, ou fenêtre d'appairage fermée)", e)
        }
        prefs(ctx).edit().putBoolean("paired", true).apply()
    }

    /**
     * Se connecte au débogage sans fil. Sans port, le port est trouvé automatiquement (mDNS),
     * comme le fait « adb connect » sur un ordinateur.
     */
    fun connect(ctx: Context, port: Int? = null) {
        val m = AdbManager.get(ctx)
        if (m.isConnected) return
        val ok = try {
            if (port != null) m.connect(LOCALHOST, port) else m.connectTls(ctx, 10_000)
        } catch (e: AdbPairingRequiredException) {
            prefs(ctx).edit().putBoolean("paired", false).apply()
            throw IOException("Appairage nécessaire : fais l'étape 2", e)
        } catch (e: InterruptedException) {
            throw IOException("Débogage sans fil introuvable : est-il activé, avec le Wi-Fi connecté ?", e)
        }
        if (!ok && !m.isConnected) throw IOException("Connexion au débogage sans fil impossible")
        prefs(ctx).edit().putBoolean("paired", true).apply()
    }

    /** Exécute une commande comme « adb shell » et renvoie sa sortie. */
    fun exec(ctx: Context, command: String, port: Int? = null): String {
        connect(ctx, port)
        return AdbManager.get(ctx).openStream("shell:$command").use { stream ->
            stream.openInputStream().bufferedReader().readText()
        }
    }

    fun disconnect(ctx: Context) = runCatching { AdbManager.get(ctx).disconnect() }

    fun isNotifInstalled(ctx: Context) = try {
        ctx.packageManager.getPackageInfo(NOTIF_PKG, 0); true
    } catch (e: PackageManager.NameNotFoundException) { false }

    fun notifHasPermission(ctx: Context) =
        ctx.packageManager.checkPermission(PERMISSION, NOTIF_PKG) == PackageManager.PERMISSION_GRANTED

    /** Accorde (ou retire) l'autorisation à notif puis vérifie le résultat réel. */
    fun setNotifPermission(ctx: Context, grant: Boolean, port: Int? = null): String {
        if (!isNotifInstalled(ctx)) throw IOException("L'app notif n'est pas installée")
        val out = exec(ctx, if (grant) GRANT else REVOKE, port).trim()
        val now = notifHasPermission(ctx)
        if (now != grant) {
            throw IOException("La commande n'a pas pris effet" + if (out.isNotEmpty()) " : $out" else "")
        }
        return out
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
