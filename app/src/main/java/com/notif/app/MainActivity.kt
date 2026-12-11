package com.notif.app

import android.content.ClipData
import android.content.ClipboardManager
import android.database.ContentObserver
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.snackbar.Snackbar
import com.notif.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private lateinit var setting: ImmersiveSetting
    private var updatingUi = false

    // Met l'écran à jour si le réglage change ailleurs (ex. « OK » dans le message).
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        setting = ImmersiveSetting(this)

        ViewCompat.setOnApplyWindowInsetsListener(b.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(top = bars.top, bottom = bars.bottom)
            insets
        }

        val adb = getString(R.string.adb_command, packageName)
        b.adbCommand.text = adb

        b.toggle.setOnCheckedChangeListener { _, checked ->
            if (!updatingUi) apply(checked)
        }
        b.toggleRow.setOnClickListener { if (b.toggle.isEnabled) b.toggle.toggle() }

        b.copyButton.setOnClickListener {
            getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("adb", adb))
            snack(R.string.copied)
        }
        b.recheckButton.setOnClickListener {
            refresh()
            snack(if (setting.hasPermission()) R.string.permission_ok else R.string.permission_still_missing)
        }
    }

    override fun onStart() {
        super.onStart()
        contentResolver.registerContentObserver(
            Settings.Secure.getUriFor(ImmersiveSetting.KEY), false, observer
        )
        refresh()
    }

    override fun onStop() {
        contentResolver.unregisterContentObserver(observer)
        super.onStop()
    }

    private fun apply(allow: Boolean) {
        when (val r = setting.setMessageAllowed(allow)) {
            is ImmersiveSetting.Result.Ok ->
                snack(if (allow) R.string.done_on else R.string.done_off)
            ImmersiveSetting.Result.NoPermission ->
                snack(R.string.error_permission)
            is ImmersiveSetting.Result.NotApplied ->
                snack(getString(R.string.error_not_applied, r.value ?: getString(R.string.value_absent)))
            is ImmersiveSetting.Result.Failed ->
                snack(getString(R.string.error_generic, r.error.message ?: r.error.javaClass.simpleName))
        }
        // L'écran reflète toujours la valeur réellement relue, jamais l'intention.
        refresh()
    }

    private fun refresh() {
        val perm = setting.hasPermission()
        val value = setting.read()
        val allowed = setting.isMessageAllowed(value)

        updatingUi = true
        b.toggle.isChecked = allowed
        b.toggle.isEnabled = perm
        b.toggleRow.isEnabled = perm
        updatingUi = false

        b.stateTitle.setText(if (allowed) R.string.state_on else R.string.state_off)
        b.stateText.setText(if (allowed) R.string.state_on_desc else R.string.state_off_desc)
        b.valueText.text = getString(R.string.system_value, value ?: getString(R.string.value_absent))
        b.permissionCard.visibility = if (perm) View.GONE else View.VISIBLE
    }

    private fun snack(res: Int) = snack(getString(res))
    private fun snack(msg: String) = Snackbar.make(b.root, msg, Snackbar.LENGTH_SHORT).show()
}
