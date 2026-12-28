package com.saurally.callsync

import android.content.Context
import java.util.UUID

/** Simple persistent settings + sync cursor. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("call_sync", Context.MODE_PRIVATE)

    var serverUrl: String
        get() = sp.getString("server_url", "") ?: ""
        set(v) = sp.edit().putString("server_url", v.trim()).apply()

    var authToken: String
        get() = sp.getString("auth_token", "") ?: ""
        set(v) = sp.edit().putString("auth_token", v.trim()).apply()

    var autoSync: Boolean
        get() = sp.getBoolean("auto_sync", false)
        set(v) = sp.edit().putBoolean("auto_sync", v).apply()

    /** Date (epoch millis) of the most recent call already pushed. 0 = none yet. */
    var lastCallMillis: Long
        get() = sp.getLong("last_call_millis", 0L)
        set(v) = sp.edit().putLong("last_call_millis", v).apply()

    /** Stable id for this device, generated once. */
    val deviceId: String
        get() {
            var id = sp.getString("device_id", null)
            if (id == null) {
                id = UUID.randomUUID().toString()
                sp.edit().putString("device_id", id).apply()
            }
            return id
        }

    fun isConfigured(): Boolean = serverUrl.isNotBlank()
}
