package com.saurally.callsync

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.saurally.callsync.databinding.ActivityMainBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private lateinit var prefs: Prefs
    private val io = Executors.newSingleThreadExecutor()
    private val ts = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.filterValues { it }.keys
        log("Permissions updated: ${if (granted.isEmpty()) "none granted" else granted.joinToString()}")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        prefs = Prefs(this)

        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: Exception) {
            "?"
        }
        b.title.text = "Saurally Call Sync  v$version"

        b.serverUrl.setText(prefs.serverUrl)
        b.authToken.setText(prefs.authToken)
        b.autoSync.isChecked = prefs.autoSync

        b.saveButton.setOnClickListener { saveSettings() }
        b.permButton.setOnClickListener { requestPermissions() }
        b.syncButton.setOnClickListener { runSync() }
        b.resetButton.setOnClickListener {
            prefs.lastCallMillis = 0L
            log("Sync cursor reset. Next sync will send the full call log.")
        }

        log("Device id: ${prefs.deviceId}")
    }

    private fun saveSettings() {
        prefs.serverUrl = b.serverUrl.text.toString()
        prefs.authToken = b.authToken.text.toString()
        prefs.autoSync = b.autoSync.isChecked
        if (prefs.autoSync) SyncWorker.enable(this) else SyncWorker.disable(this)
        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        log("Settings saved. Auto-sync ${if (prefs.autoSync) "ON" else "OFF"}.")
    }

    private fun requestPermissions() {
        val perms = mutableListOf(
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_PHONE_STATE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permLauncher.launch(perms.toTypedArray())
    }

    private fun hasCallLogPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED

    private fun runSync() {
        if (!prefs.isConfigured()) {
            log("Set the server URL first, then Save.")
            return
        }
        if (!hasCallLogPermission()) {
            log("Call log permission missing. Tap 'Grant permissions'.")
            return
        }
        log("Syncing…")
        io.execute {
            val result = Syncer(this).sync()
            runOnUiThread {
                when (result) {
                    is SyncResult.Success ->
                        log("OK — ${result.synced} new call(s) sent.")
                    is SyncResult.Failure ->
                        log("Failed: ${result.message}")
                }
            }
        }
    }

    private fun log(msg: String) {
        val line = "[${ts.format(Date())}] $msg"
        b.status.text = "$line\n${b.status.text}"
    }
}
