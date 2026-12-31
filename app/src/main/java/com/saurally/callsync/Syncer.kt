package com.saurally.callsync

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

sealed class SyncResult {
    data class Success(val synced: Int) : SyncResult()
    data class Failure(val message: String) : SyncResult()
}

class Syncer(private val context: Context) {

    private val prefs = Prefs(context)
    private val reader = CallLogReader(context)
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    private val BATCH = 200

    fun sync(): SyncResult {
        if (!prefs.isConfigured()) return SyncResult.Failure("Server URL not set.")

        val calls = try {
            reader.readSince(prefs.lastCallMillis)
        } catch (e: SecurityException) {
            return SyncResult.Failure("Call log / contacts permission not granted.")
        }

        if (calls.isEmpty()) return sendHeartbeat()

        var sent = 0
        for (batch in calls.chunked(BATCH)) {
            val body = buildBody(batch)
            val req = Request.Builder()
                .url(prefs.serverUrl)
                .addHeader("Content-Type", "application/json")
                .apply {
                    if (prefs.authToken.isNotBlank()) {
                        addHeader("Authorization", "Bearer ${prefs.authToken}")
                    }
                }
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()

            try {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return SyncResult.Failure("HTTP ${resp.code} after $sent sent.")
                    }
                }
            } catch (e: Exception) {
                return SyncResult.Failure("${e.message} (after $sent sent)")
            }

            // Advance cursor only after a batch is confirmed delivered.
            prefs.lastCallMillis = batch.last().timestampMillis
            sent += batch.size
        }
        return SyncResult.Success(sent)
    }

    /**
     * Best-effort check-in when there are no new calls: posts an empty batch so
     * the server can record a "last seen" time and show the phone is alive.
     * Never fails the sync — there is nothing critical to deliver.
     */
    private fun sendHeartbeat(): SyncResult {
        val body = buildBody(emptyList())
            .put("heartbeat", true)
        val req = Request.Builder()
            .url(prefs.serverUrl)
            .addHeader("Content-Type", "application/json")
            .apply {
                if (prefs.authToken.isNotBlank()) {
                    addHeader("Authorization", "Bearer ${prefs.authToken}")
                }
            }
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        try {
            client.newCall(req).execute().use { resp ->
                // Surface auth problems even on an idle heartbeat; a wrong or
                // revoked token should show up on the phone, not stay hidden.
                if (resp.code == 401 || resp.code == 403) {
                    return SyncResult.Failure("HTTP ${resp.code} — auth token rejected.")
                }
            }
        } catch (e: Exception) {
            // Swallow network errors: a missed heartbeat is otherwise harmless.
        }
        return SyncResult.Success(0)
    }

    private fun buildBody(batch: List<CallRecord>): JSONObject {
        val arr = JSONArray()
        for (r in batch) {
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("number", r.number)
                    .put("contact_name", r.contactName ?: JSONObject.NULL)
                    .put("type", r.type)
                    .put("timestamp", iso.format(Date(r.timestampMillis)))
                    .put("timestamp_ms", r.timestampMillis)
                    .put("duration_seconds", r.durationSeconds)
            )
        }
        return JSONObject()
            .put("device_id", prefs.deviceId)
            .put("calls", arr)
    }
}
