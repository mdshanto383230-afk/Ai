package com.example.automation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.util.Log
import androidx.core.content.ContextCompat

data class DeviceContact(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val photoUri: String? = null
)

class PhoneContactsManager(private val context: Context) {
    private val tag = "PhoneContactsManager"

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Reads contacts from device ContentResolver.
     * Searches by matching name or phone number.
     * Avoids SQL LIMIT inside sortOrder for strict Android 11-15+ ContentProvider compatibility.
     */
    fun searchContacts(query: String, limit: Int = 25): List<DeviceContact> {
        if (!hasContactsPermission()) {
            Log.w(tag, "READ_CONTACTS permission not granted")
            return emptyList()
        }

        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return emptyList()

        val contactList = mutableListOf<DeviceContact>()
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_URI
        )

        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? OR ${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
        val selectionArgs = arrayOf("%$cleanQuery%", "%$cleanQuery%")
        val sortOrder = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"

        try {
            context.contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val idIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val photoIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)

                val seen = mutableSetOf<String>()
                while (cursor.moveToNext() && contactList.size < limit) {
                    val id = if (idIndex != -1) cursor.getString(idIndex) ?: "" else ""
                    val name = if (nameIndex != -1) cursor.getString(nameIndex) ?: "Unknown" else "Unknown"
                    val number = if (numberIndex != -1) cursor.getString(numberIndex) ?: "" else ""
                    val photoUri = if (photoIndex != -1) cursor.getString(photoIndex) else null

                    val normalized = number.replace(Regex("[^0-9+]"), "")
                    if (normalized.isNotBlank() && seen.add("$id:$normalized")) {
                        contactList.add(DeviceContact(id, name, number, photoUri))
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(tag, "Error reading device contacts", e)
        }

        return contactList
    }

    /**
     * Retrieves all contacts up to a given limit safely on Android 15+.
     */
    fun getAllContacts(limit: Int = 100): List<DeviceContact> {
        if (!hasContactsPermission()) {
            return emptyList()
        }

        val contactList = mutableListOf<DeviceContact>()
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_URI
        )

        val sortOrder = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"

        try {
            context.contentResolver.query(uri, projection, null, null, sortOrder)?.use { cursor ->
                val idIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val photoIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)

                val seenNumbers = mutableSetOf<String>()
                while (cursor.moveToNext() && contactList.size < limit) {
                    val id = if (idIndex != -1) cursor.getString(idIndex) ?: "" else ""
                    val name = if (nameIndex != -1) cursor.getString(nameIndex) ?: "Unknown" else "Unknown"
                    val number = if (numberIndex != -1) cursor.getString(numberIndex) ?: "" else ""
                    val photoUri = if (photoIndex != -1) cursor.getString(photoIndex) else null

                    val normalized = number.replace(Regex("[^0-9+]"), "")
                    if (normalized.isNotBlank() && seenNumbers.add(normalized)) {
                        contactList.add(DeviceContact(id, name, number, photoUri))
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(tag, "Error loading all contacts", e)
        }

        return contactList
    }
}
