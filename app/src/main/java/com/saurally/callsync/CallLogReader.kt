package com.saurally.callsync

import android.content.Context
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract

data class CallRecord(
    val id: Long,
    val number: String,
    val contactName: String?,
    val type: String,
    val timestampMillis: Long,
    val durationSeconds: Long
)

class CallLogReader(private val context: Context) {

    /** Returns calls with DATE strictly greater than [sinceMillis], oldest first. */
    fun readSince(sinceMillis: Long): List<CallRecord> {
        val out = ArrayList<CallRecord>()
        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION
        )
        val selection = "${CallLog.Calls.DATE} > ?"
        val args = arrayOf(sinceMillis.toString())
        val sort = "${CallLog.Calls.DATE} ASC"

        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI, projection, selection, args, sort
        )?.use { c ->
            val idIdx = c.getColumnIndexOrThrow(CallLog.Calls._ID)
            val numIdx = c.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
            val nameIdx = c.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
            val typeIdx = c.getColumnIndexOrThrow(CallLog.Calls.TYPE)
            val dateIdx = c.getColumnIndexOrThrow(CallLog.Calls.DATE)
            val durIdx = c.getColumnIndexOrThrow(CallLog.Calls.DURATION)

            while (c.moveToNext()) {
                val number = c.getString(numIdx) ?: ""
                var name = c.getString(nameIdx)
                if (name.isNullOrBlank() && number.isNotBlank()) {
                    name = lookupContactName(number)
                }
                out.add(
                    CallRecord(
                        id = c.getLong(idIdx),
                        number = number,
                        contactName = name?.takeIf { it.isNotBlank() },
                        type = typeToString(c.getInt(typeIdx)),
                        timestampMillis = c.getLong(dateIdx),
                        durationSeconds = c.getLong(durIdx)
                    )
                )
            }
        }
        return out
    }

    private fun lookupContactName(number: String): String? {
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun typeToString(type: Int): String = when (type) {
        CallLog.Calls.INCOMING_TYPE -> "incoming"
        CallLog.Calls.OUTGOING_TYPE -> "outgoing"
        CallLog.Calls.MISSED_TYPE -> "missed"
        CallLog.Calls.VOICEMAIL_TYPE -> "voicemail"
        CallLog.Calls.REJECTED_TYPE -> "rejected"
        CallLog.Calls.BLOCKED_TYPE -> "blocked"
        CallLog.Calls.ANSWERED_EXTERNALLY_TYPE -> "answered_externally"
        else -> "unknown"
    }
}
