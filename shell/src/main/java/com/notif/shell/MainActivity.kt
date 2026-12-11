package com.notif.shell

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.snackbar.Snackbar
import com.notif.shell.databinding.ActivityMainBinding
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private val worker = Executors.newSingleThreadExecutor()

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        startPairing()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        ViewCompat.setOnApplyWindowInsetsListener(b.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.updatePadding(top = bars.top, bottom = bars.bottom)
            insets
        }

        b.openDevSettings.setOnClickListener { openWirelessDebugging() }

        b.startPairing.setOnClickListener {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else startPairing()
        }
        b.manualPair.setOnClickListener { manualPair() }

        b.grantNotif.setOnClickListener { setNotif(true) }
        b.revokeNotif.setOnClickListener { setNotif(false) }

        b.runCommand.setOnClickListener { runCommand() }
        b.commandInput.setOnEditorActionListener { _, id, _ ->
            if (id == EditorInfo.IME_ACTION_GO) { runCommand(); true } else false
        }
        b.copyOutput.setOnClickListener {
            getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("sortie", b.output.text))
            snack(getString(R.string.copied))
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        b.wifiState.setText(if (wifiConnected()) R.string.wifi_ok else R.string.wifi_missing)
        b.pairState.setText(if (Adb.isPaired(this)) R.string.pair_state_done else R.string.pair_state_todo)
        b.notifState.text = when {
            !Adb.isNotifInstalled(this) -> getString(R.string.notif_missing)
            Adb.notifHasPermission(this) -> getString(R.string.notif_granted)
            else -> getString(R.string.notif_not_granted)
        }
    }

    private fun wifiConnected(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java)
        return cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }

    private fun openWirelessDebugging() {
        val i = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            .putExtra(":settings:fragment_args_key", "toggle_adb_wireless")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { startActivity(i) } catch (e: ActivityNotFoundException) {
            snack(getString(R.string.dev_options_missing))
        }
    }

    private fun startPairing() {
        PairingService.start(this)
        snack(getString(R.string.pairing_started))
        b.root.postDelayed({ openWirelessDebugging() }, 600)
    }

    private fun manualPair() {
        val port = b.pairPort.text.toString().trim().toIntOrNull()
        val code = b.pairCode.text.toString()
        if (port == null) { b.pairPort.error = getString(R.string.port_invalid); return }
        busy(true)
        worker.execute {
            val msg = runCatching { Adb.pair(this, port, code) }
                .fold({ getString(R.string.pair_ok) }, { it.message ?: it.toString() })
            runOnUiThread { busy(false); snack(msg); refresh() }
        }
    }

    private fun setNotif(grant: Boolean) {
        busy(true)
        val cmd = if (grant) Adb.GRANT else Adb.REVOKE
        show("$ $cmd\n…")
        worker.execute {
            val res = runCatching { Adb.setNotifPermission(this, grant) }
            runOnUiThread {
                busy(false)
                res.fold(
                    { out -> show("$ $cmd\n${out.ifEmpty { getString(R.string.no_output) }}\n\n" +
                            getString(if (grant) R.string.grant_ok else R.string.revoke_ok)) },
                    { e -> show("$ $cmd\n${getString(R.string.error_prefix)} ${e.message}") }
                )
                refresh()
            }
        }
    }

    private fun runCommand() {
        val cmd = b.commandInput.text.toString().trim()
        if (cmd.isEmpty()) return
        busy(true)
        show("$ $cmd\n…")
        worker.execute {
            val res = runCatching { Adb.run(this, cmd) }
            runOnUiThread {
                busy(false)
                show("$ $cmd\n" + res.fold(
                    { r ->
                        r.output.trimEnd().ifEmpty { getString(R.string.no_output) } +
                            if (r.exitCode != null && r.exitCode != 0) "\n" + getString(R.string.exit_code, r.exitCode) else ""
                    },
                    { "${getString(R.string.error_prefix)} ${it.message}" }))
                refresh()
            }
        }
    }

    private fun show(text: String) {
        b.outputCard.visibility = View.VISIBLE
        b.output.text = text.trimEnd()
    }

    private fun busy(on: Boolean) {
        b.progress.visibility = if (on) View.VISIBLE else View.GONE
        listOf(b.grantNotif, b.revokeNotif, b.runCommand, b.manualPair).forEach { it.isEnabled = !on }
    }

    private fun snack(msg: String) = Snackbar.make(b.root, msg, Snackbar.LENGTH_LONG).show()

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
