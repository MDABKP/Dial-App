package com.mydialer.app.data

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.CallLog
import androidx.core.content.ContextCompat
import com.mydialer.app.telecom.CallPlacer
import com.mydialer.app.util.PhoneUtils

data class CallEntry(
    val id: Long,
    val number: String,
    val displayNumber: String,
    val cachedName: String?,
    val contact: Contact?,
    val type: Int,
    val date: Long,
    val count: Int,
    val simSlot: Int = 0,
    val hd: Boolean = false,
) {
    val name: String? get() = contact?.name ?: cachedName
    val isMissed: Boolean get() = type == CallLog.Calls.MISSED_TYPE

    fun matches(query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        if (name?.contains(q, ignoreCase = true) == true) return true
        val qd = PhoneUtils.digits(q)
        return qd.isNotEmpty() && PhoneUtils.digits(number).contains(qd)
    }
}

object CallLogRepository {

    fun load(
        context: Context,
        byNumber: Map<String, Contact>,
        group: Boolean = true,
        limit: Int = 500,
    ): List<CallEntry> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return emptyList()
        }
        val out = ArrayList<CallEntry>()
        val args = Bundle().apply {
            putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
            putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(CallLog.Calls.DATE))
            putInt(
                ContentResolver.QUERY_ARG_SORT_DIRECTION,
                ContentResolver.QUERY_SORT_DIRECTION_DESCENDING,
            )
        }
        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.PHONE_ACCOUNT_ID,
            CallLog.Calls.FEATURES,
        )
        val slots = CallPlacer.slotMap(context)
        try {
            context.contentResolver.query(CallLog.Calls.CONTENT_URI, projection, args, null)
                ?.use { c ->
                    val iId = c.getColumnIndexOrThrow(CallLog.Calls._ID)
                    val iNum = c.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
                    val iType = c.getColumnIndexOrThrow(CallLog.Calls.TYPE)
                    val iDate = c.getColumnIndexOrThrow(CallLog.Calls.DATE)
                    val iName = c.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
                    val iAcc = c.getColumnIndexOrThrow(CallLog.Calls.PHONE_ACCOUNT_ID)
                    val iFeat = c.getColumnIndexOrThrow(CallLog.Calls.FEATURES)
                    var lastKey: String? = null
                    var lastType = -1
                    while (c.moveToNext()) {
                        val number = c.getString(iNum).orEmpty()
                        val type = c.getInt(iType)
                        val key = PhoneUtils.normalize(number)
                        if (group && out.isNotEmpty() && key == lastKey && type == lastType) {
                            // Collapse consecutive calls with the same number and type: "Name (3)"
                            val last = out.last()
                            out[out.lastIndex] = last.copy(count = last.count + 1)
                        } else {
                            out.add(
                                CallEntry(
                                    id = c.getLong(iId),
                                    number = number,
                                    displayNumber = PhoneUtils.display(number),
                                    cachedName = c.getString(iName)?.takeIf { it.isNotBlank() },
                                    contact = byNumber[key],
                                    type = type,
                                    date = c.getLong(iDate),
                                    count = 1,
                                    simSlot = slots[c.getString(iAcc).orEmpty()] ?: 0,
                                    hd = (c.getInt(iFeat) and CallLog.Calls.FEATURES_HD_CALL) != 0,
                                ),
                            )
                            lastKey = key
                            lastType = type
                        }
                    }
                }
        } catch (e: SecurityException) {
            return emptyList()
        }
        return out
    }
}
