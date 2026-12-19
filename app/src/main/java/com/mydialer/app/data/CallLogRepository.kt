package com.mydialer.app.data

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.CallLog
import android.telecom.PhoneAccountHandle
import androidx.core.content.ContextCompat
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
    /** 1-based SIM slot the call used, 0 if unknown. */
    val simSlot: Int,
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

/** One call with a given number, for the details page. */
data class CallHistory(
    val id: Long,
    val type: Int,
    val date: Long,
    val durationSec: Long,
    val simSlot: Int,
)

object CallLogRepository {

    /** Every call with [number] (matched on the normalised number), newest first. */
    fun historyFor(context: Context, number: String, accounts: List<PhoneAccountHandle>): List<CallHistory> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return emptyList()
        }
        val target = PhoneUtils.normalize(number)
        val digits = PhoneUtils.digits(number)
        val selection: String
        val args: Array<String>
        if (digits.isEmpty()) {
            selection = "${CallLog.Calls.NUMBER} = ? OR ${CallLog.Calls.NUMBER} IS NULL"
            args = arrayOf("")
        } else {
            selection = "${CallLog.Calls.NUMBER} LIKE ?"
            args = arrayOf("%" + digits.takeLast(9))
        }
        val out = ArrayList<CallHistory>()
        try {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(
                    CallLog.Calls._ID,
                    CallLog.Calls.NUMBER,
                    CallLog.Calls.TYPE,
                    CallLog.Calls.DATE,
                    CallLog.Calls.DURATION,
                    CallLog.Calls.PHONE_ACCOUNT_ID,
                    CallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME,
                ),
                selection,
                args,
                "${CallLog.Calls.DATE} DESC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val n = c.getString(1).orEmpty()
                    if (PhoneUtils.normalize(n) != target) continue
                    val accId = c.getString(5)
                    val comp = c.getString(6)
                    val slot = accounts.indexOfFirst {
                        it.id == accId && it.componentName.flattenToString() == comp
                    } + 1
                    out.add(CallHistory(c.getLong(0), c.getInt(2), c.getLong(3), c.getLong(4), slot))
                }
            }
        } catch (e: SecurityException) {
            return emptyList()
        }
        return out
    }

    /** Needs WRITE_CALL_LOG, which the default phone app gets automatically. */
    fun delete(context: Context, ids: List<Long>): Boolean {
        if (ids.isEmpty()) return true
        return try {
            context.contentResolver.delete(
                CallLog.Calls.CONTENT_URI,
                "${CallLog.Calls._ID} IN (${ids.joinToString(",")})",
                null,
            )
            true
        } catch (e: SecurityException) {
            false
        }
    }

    fun load(
        context: Context,
        byNumber: Map<String, Contact>,
        accounts: List<PhoneAccountHandle>,
        group: Boolean,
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
            CallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME,
        )
        try {
            context.contentResolver.query(CallLog.Calls.CONTENT_URI, projection, args, null)
                ?.use { c ->
                    val iId = c.getColumnIndexOrThrow(CallLog.Calls._ID)
                    val iNum = c.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
                    val iType = c.getColumnIndexOrThrow(CallLog.Calls.TYPE)
                    val iDate = c.getColumnIndexOrThrow(CallLog.Calls.DATE)
                    val iName = c.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
                    val iAcc = c.getColumnIndexOrThrow(CallLog.Calls.PHONE_ACCOUNT_ID)
                    val iComp = c.getColumnIndexOrThrow(CallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME)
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
                            val accId = c.getString(iAcc)
                            val comp = c.getString(iComp)
                            val slot = accounts.indexOfFirst {
                                it.id == accId && it.componentName.flattenToString() == comp
                            } + 1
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
                                    simSlot = slot,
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
