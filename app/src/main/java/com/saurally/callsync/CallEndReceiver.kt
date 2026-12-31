package com.saurally.callsync

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Fires a sync shortly after a call ends, so new calls reach the server within
 * seconds instead of waiting on the (OS-throttled) periodic timer.
 *
 * The call-log row is written by the system a few seconds AFTER the call goes
 * idle, so we delay the sync briefly to make sure the new row is readable.
 */
class CallEndReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        if (state == TelephonyManager.EXTRA_STATE_IDLE) {
            val req = OneTimeWorkRequestBuilder<SyncWorker>()
                .setInitialDelay(12, TimeUnit.SECONDS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            // REPLACE collapses the RINGING->OFFHOOK->IDLE churn into one sync.
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork("call_sync_oneshot", ExistingWorkPolicy.REPLACE, req)
        }
    }
}
