package com.notif.shell

import android.content.Context
import android.content.pm.PackageManager
import io.github.muntashirakon.adb.AdbPairingRequiredException
import android.util.Log
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** Opérations haut niveau. Toutes bloquantes : à appeler hors du thread principal. */
object Adb {
    const val LOCALHOST = "127.0.0.1"
    const val NOTIF_PKG = "com.notif.app"
    const val PERMISSION = "android.permission.WRITE_SECURE_SETTINGS"
    const val GRANT = "pm grant $NOTIF_PKG $PERMISSION"
    const val REVOKE = "pm revoke $NOTIF_PKG $PERMISSION"

    private const val PREFS = "shell"
    private const val TAG = "notif-shell"
    private val pool = Executors.newCachedThreadPool()

    /** Aucune opération réseau ne doit pouvoir bloquer l'app indéfiniment. */
    private fun <T> limited(ctx: Context, seconds: Long, what: String, block: () -> T): T {
        val f = pool.submit(Callable(block))
        try {
            return f.get(seconds, TimeUnit.SECONDS)
        } catch (e: TimeoutException) {
            f.cancel(true)
            // En arrière-plan : la connexion bloquée peut encore tenir le verrou du client.
            pool.execute { disconnect(ctx) }
            Log.w(TAG, "$what : délai dépassé ($seconds s)")
            throw IOException("$what : pas de réponse après $seconds s")
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
    }

    fun isPaired(ctx: Context) = prefs(ctx).getBoolean("paired", false)

    /** Appairage avec le code à 6 chiffres affiché par « Associer l'appareil avec un code ». */
    fun pair(ctx: Context, port: Int, code: String, host: String = LOCALHOST) {
        val clean = code.filter { it.isDigit() }
        require(clean.length == 6) { "Le code d'appairage doit faire 6 chiffres" }
        try {
            Log.i(TAG, "Appairage sur $host:$port…")
            limited(ctx, 30, "Appairage") { AdbManager.get(ctx).pair(host, port, clean) }
        } catch (e: Exception) {
            Log.w(TAG, "Appairage échoué", e)
            throw IOException("Appairage refusé (code ou port incorrect, ou fenêtre d'appairage fermée) : ${e.message}", e)
        }
        prefs(ctx).edit().putBoolean("paired", true).apply()
    }

    /**
     * Se connecte au débogage sans fil. Sans port, le port est trouvé automatiquement (mDNS),
     * comme le fait « adb connect » sur un ordinateur.
     */
    fun connect(ctx: Context, port: Int? = null) = limited(ctx, 30, "Connexion") { connectNow(ctx, port) }

    private fun connectNow(ctx: Context, port: Int?) {
        val m = AdbManager.get(ctx)
        if (m.isConnected) return
        Log.i(TAG, "Connexion ${port?.let { "sur $LOCALHOST:$it" } ?: "automatique (mDNS)"}…")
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

    data class ShellResult(val output: String, val exitCode: Int?)

    private const val END = "__NOTIF_SHELL_FIN__"

    /**
     * Exécute une commande comme « adb shell ».
     *
     * libadb ne signale pas toujours la fin du flux quand la commande se termine juste après
     * sa sortie (la lecture attendrait sans fin) : on ajoute donc un marqueur de fin portant
     * le code de sortie, et on arrête de lire dès qu'il arrive.
     */
    fun run(ctx: Context, command: String, port: Int? = null, timeoutSeconds: Long = 60): ShellResult {
        connect(ctx, port)
        Log.i(TAG, "Exécution : $command")
        return limited(ctx, timeoutSeconds, "Commande") {
            val stream = AdbManager.get(ctx).openStream("shell:$command\necho $END\$?")
            try {
                val acc = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var text = ""
                while (true) {
                    val n = try { stream.read(buf, 0, buf.size) } catch (e: IOException) { -1 }
                    if (n < 0) break
                    acc.write(buf, 0, n)
                    text = acc.toString("UTF-8")
                    val i = text.lastIndexOf(END)
                    if (i >= 0 && text.indexOf('\n', i) >= 0) break
                }
                val i = text.lastIndexOf(END)
                if (i < 0) ShellResult(text, null)
                else ShellResult(
                    text.substring(0, i),
                    text.substring(i + END.length).trim().takeWhile { it.isDigit() }.toIntOrNull()
                )
            } finally {
                runCatching { stream.close() }
            }
        }
    }

    /** Sortie seule de la commande. */
    fun exec(ctx: Context, command: String, port: Int? = null, timeoutSeconds: Long = 60): String =
        run(ctx, command, port, timeoutSeconds).output

    fun disconnect(ctx: Context) = runCatching { AdbManager.get(ctx).disconnect() }

    fun isNotifInstalled(ctx: Context) = try {
        ctx.packageManager.getPackageInfo(NOTIF_PKG, 0); true
    } catch (e: PackageManager.NameNotFoundException) { false }

    fun notifHasPermission(ctx: Context) =
        ctx.packageManager.checkPermission(PERMISSION, NOTIF_PKG) == PackageManager.PERMISSION_GRANTED

    /** Accorde (ou retire) l'autorisation à notif puis vérifie le résultat réel. */
    fun setNotifPermission(ctx: Context, grant: Boolean, port: Int? = null): String {
        if (!isNotifInstalled(ctx)) throw IOException("L'app notif n'est pas installée")
        val res = run(ctx, if (grant) GRANT else REVOKE, port)
        val out = res.output.trim()
        val now = notifHasPermission(ctx)
        if (now != grant) {
            throw IOException("La commande n'a pas pris effet (code ${res.exitCode})" +
                if (out.isNotEmpty()) " : $out" else "")
        }
        return out
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
