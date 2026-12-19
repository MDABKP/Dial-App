package com.mydialer.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.core.content.ContextCompat
import com.mydialer.app.util.PhoneUtils

data class Contact(
    val id: Long,
    val lookupKey: String,
    val name: String,
    val numbers: List<String>,
    val photoUri: String?,
    val starred: Boolean,
) {
    val lookupUri: Uri get() = ContactsContract.Contacts.getLookupUri(id, lookupKey)
}

data class CallerInfo(val name: String?, val photoUri: String?)

/**
 * Reads contacts through the system ContactsContract provider. If the phone has a Google account
 * with contact sync turned on, Google Contacts already live in this provider and edits made
 * through the system contact editor sync back to Google automatically.
 */
object ContactsRepository {

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    private class Acc(
        val id: Long,
        val lookupKey: String,
        val name: String,
        val photo: String?,
        val starred: Boolean,
    ) {
        // normalised number -> number as stored
        val numbers = LinkedHashMap<String, String>()
    }

    fun load(context: Context, sortByLast: Boolean = false): List<Contact> {
        if (!hasPermission(context)) return emptyList()
        val accs = LinkedHashMap<Long, Acc>()
        val projection = arrayOf(
            Phone.CONTACT_ID,
            Phone.LOOKUP_KEY,
            Phone.DISPLAY_NAME_PRIMARY,
            Phone.NUMBER,
            Phone.PHOTO_THUMBNAIL_URI,
            Phone.STARRED,
        )
        try {
            context.contentResolver.query(
                Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${if (sortByLast) Phone.SORT_KEY_ALTERNATIVE else Phone.SORT_KEY_PRIMARY} COLLATE LOCALIZED ASC",
            )?.use { c ->
                val iId = c.getColumnIndexOrThrow(Phone.CONTACT_ID)
                val iKey = c.getColumnIndexOrThrow(Phone.LOOKUP_KEY)
                val iName = c.getColumnIndexOrThrow(Phone.DISPLAY_NAME_PRIMARY)
                val iNum = c.getColumnIndexOrThrow(Phone.NUMBER)
                val iPhoto = c.getColumnIndexOrThrow(Phone.PHOTO_THUMBNAIL_URI)
                val iStar = c.getColumnIndexOrThrow(Phone.STARRED)
                while (c.moveToNext()) {
                    val number = c.getString(iNum) ?: continue
                    val id = c.getLong(iId)
                    val acc = accs.getOrPut(id) {
                        Acc(
                            id = id,
                            lookupKey = c.getString(iKey).orEmpty(),
                            name = c.getString(iName)?.takeIf { it.isNotBlank() } ?: number,
                            photo = c.getString(iPhoto),
                            starred = c.getInt(iStar) == 1,
                        )
                    }
                    acc.numbers.putIfAbsent(PhoneUtils.normalize(number), number)
                }
            }
        } catch (e: SecurityException) {
            return emptyList()
        }
        return accs.values.map {
            Contact(it.id, it.lookupKey, it.name, it.numbers.values.toList(), it.photo, it.starred)
        }
    }

    /** normalised number -> contact, for naming call-log entries. */
    fun indexByNumber(contacts: List<Contact>): Map<String, Contact> {
        val map = HashMap<String, Contact>(contacts.size * 2)
        for (contact in contacts) {
            for (n in contact.numbers) map.putIfAbsent(PhoneUtils.normalize(n), contact)
        }
        return map
    }

    /** Single-number lookup used by the in-call screen. Blocking; call off the main thread. */
    fun lookup(context: Context, number: String): CallerInfo? {
        if (number.isBlank() || !hasPermission(context)) return null
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number),
            )
            context.contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.PhoneLookup.DISPLAY_NAME,
                    ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI,
                ),
                null,
                null,
                null,
            )?.use { c ->
                if (c.moveToFirst()) CallerInfo(c.getString(0), c.getString(1)) else null
            }
        } catch (e: Exception) {
            null
        }
    }
}
