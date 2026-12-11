package com.notif.shell

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import io.github.muntashirakon.adb.android.AdbMdns
import java.util.concurrent.Executors

/**
 * Pendant que l'utilisateur est dans Paramètres > Débogage sans fil > « Associer avec un code »,
 * ce service trouve tout seul le port d'appairage (mDNS) et affiche une notification
 * où taper le code, sans quitter les Paramètres (sinon la fenêtre du code se ferme).
 */
class PairingService : Service() {

    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var mdns: AdbMdns? = null
    @Volatile private var port = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_REPLY -> onCode(RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_CODE)?.toString())
            ACTION_STOP -> finish()
            else -> begin()
        }
        return START_NOT_STICKY
    }

    private fun begin() {
        createChannel(this)
        startForeground(
            NOTIF_ID,
            notification(getString(R.string.pair_notif_searching), getString(R.string.pair_notif_searching_text), withReply = false),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )
        if (mdns == null) {
            mdns = AdbMdns(this, AdbMdns.SERVICE_TYPE_TLS_PAIRING) { _, p ->
                if (p > 0 && p != port) {
                    port = p
                    Log.i(TAG, "Port d'appairage trouvé : $p")
                    main.post { show(getString(R.string.pair_notif_ready), getString(R.string.pair_notif_ready_text), true) }
                }
            }.also { it.start() }
        }
        main.removeCallbacksAndMessages(null)
        main.postDelayed({ finish() }, 10 * 60 * 1000L) // abandon après 10 min
    }

    private fun onCode(code: String?) {
        val p = port
        if (code.isNullOrBlank() || p <= 0) {
            show(getString(R.string.pair_notif_ready), getString(R.string.pair_notif_no_port), p > 0)
            return
        }
        show(getString(R.string.pair_notif_pairing), getString(R.string.pair_notif_pairing_text), false)
        worker.execute {
            try {
                Adb.pair(this, p, code)
                Log.i(TAG, "Appairage réussi")
                main.post {
                    stopMdns()
                    show(getString(R.string.pair_notif_done), getString(R.string.pair_notif_done_text), false, ongoing = false)
                    stopForeground(STOP_FOREGROUND_DETACH)
                    stopSelf()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Appairage échoué", e)
                main.post {
                    show(getString(R.string.pair_notif_failed), e.message ?: e.javaClass.simpleName, true)
                }
            }
        }
    }

    private fun show(title: String, text: String, withReply: Boolean, ongoing: Boolean = true) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIF_ID, notification(title, text, withReply, ongoing))
    }

    private fun notification(title: String, text: String, withReply: Boolean, ongoing: Boolean = true): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val b = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_shell)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(false)
            .setCategory(Notification.CATEGORY_SERVICE)
        if (withReply) {
            val reply = PendingIntent.getService(
                this, 1, Intent(this, PairingService::class.java).setAction(ACTION_REPLY),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            val input = RemoteInput.Builder(KEY_CODE).setLabel(getString(R.string.pair_notif_input)).build()
            b.addAction(
                Notification.Action.Builder(null, getString(R.string.pair_notif_action), reply)
                    .addRemoteInput(input).build()
            )
        }
        val stop = PendingIntent.getService(
            this, 2, Intent(this, PairingService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE
        )
        b.addAction(Notification.Action.Builder(null, getString(R.string.cancel), stop).build())
        return b.build()
    }

    private fun stopMdns() {
        mdns?.stop(); mdns = null
    }

    private fun finish() {
        stopMdns()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopMdns()
        main.removeCallbacksAndMessages(null)
        worker.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "notif-shell"
        private const val CHANNEL = "pairing"
        private const val NOTIF_ID = 1
        private const val KEY_CODE = "code"
        private const val ACTION_REPLY = "com.notif.shell.REPLY"
        private const val ACTION_STOP = "com.notif.shell.STOP"

        fun start(ctx: Context) {
            ctx.startForegroundService(Intent(ctx, PairingService::class.java))
        }

        fun createChannel(ctx: Context) {
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, ctx.getString(R.string.pair_channel), NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }
}
