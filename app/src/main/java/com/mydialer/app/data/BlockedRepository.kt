package com.mydialer.app.data

import android.content.ContentValues
import android.content.Context
import android.provider.BlockedNumberContract
import android.provider.BlockedNumberContract.BlockedNumbers

/**
 * The system block list. Only the default phone app can read or change it; once a number is in it,
 * Android itself rejects calls from that number before they reach this app.
 */
object BlockedRepository {

    fun canBlock(context: Context): Boolean = try {
        BlockedNumberContract.canCurrentUserBlockNumbers(context)
    } catch (e: Exception) {
        false
    }

    fun list(context: Context): List<String> {
        if (!canBlock(context)) return emptyList()
        val out = ArrayList<String>()
        try {
            context.contentResolver.query(
                BlockedNumbers.CONTENT_URI,
                arrayOf(BlockedNumbers.COLUMN_ORIGINAL_NUMBER),
                null,
                null,
                null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val n = c.getString(0)
                    if (!n.isNullOrBlank()) out.add(n)
                }
            }
        } catch (e: Exception) {
            return emptyList()
        }
        return out
    }

    fun isBlocked(context: Context, number: String): Boolean {
        if (number.isBlank() || !canBlock(context)) return false
        return try {
            BlockedNumberContract.isBlocked(context, number)
        } catch (e: Exception) {
            false
        }
    }

    fun block(context: Context, number: String): Boolean {
        if (number.isBlank() || !canBlock(context)) return false
        return try {
            val values = ContentValues().apply { put(BlockedNumbers.COLUMN_ORIGINAL_NUMBER, number) }
            context.contentResolver.insert(BlockedNumbers.CONTENT_URI, values) != null
        } catch (e: Exception) {
            false
        }
    }

    fun unblock(context: Context, number: String): Boolean {
        if (number.isBlank() || !canBlock(context)) return false
        return try {
            BlockedNumberContract.unblock(context, number) > 0
        } catch (e: Exception) {
            false
        }
    }
}
