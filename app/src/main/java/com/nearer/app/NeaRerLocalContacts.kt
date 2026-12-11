package com.nearer.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

/** A matched local address-book row; phone numbers are deliberately not returned. */
internal data class NeaRerLocalContactMatch(
    val contactId: Long,
    val displayName: String,
    val peerId: String
)

/** Pure matching policy: exact normalized phone match, and only one verified peer may match. */
internal object NeaRerLocalContactMatchPolicy {
    data class LocalPhone(val contactId: Long, val displayName: String, val number: String)

    fun match(
        contacts: List<LocalPhone>,
        verifiedPeerPhones: Map<String, String>
    ): List<NeaRerLocalContactMatch> {
        val results = contacts.mapNotNull { contact ->
            val peerId = ContactIdentityDisclosureCodec.findMatchingPeerId(
                contact.number, verifiedPeerPhones
            ) ?: return@mapNotNull null
            val name = contact.displayName.trim().take(80).ifBlank { "Phone contact" }
            NeaRerLocalContactMatch(contact.contactId, name, peerId)
        }
        // Multiple phone rows for one contact/peer should not create duplicate people.
        return results.distinctBy { it.contactId to it.peerId }
    }
}

/**
 * Reads contacts only after the user grants Android's READ_CONTACTS permission.
 * Matching stays on-device; neither contact rows nor phone numbers are transmitted
 * or persisted by this helper.
 */
internal object NeaRerLocalContacts {
    fun findMatches(
        context: Context,
        verifiedPeerPhones: Map<String, String>
    ): List<NeaRerLocalContactMatch> {
        if (ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_CONTACTS
            ) != PackageManager.PERMISSION_GRANTED
        ) return emptyList()

        val rows = mutableListOf<NeaRerLocalContactMatchPolicy.LocalPhone>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        return try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE NOCASE ASC"
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameColumn = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberColumn = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                if (idColumn < 0 || nameColumn < 0 || numberColumn < 0) return emptyList()
                while (cursor.moveToNext()) {
                    val number = cursor.getString(numberColumn).orEmpty()
                    if (ContactIdentityDisclosureCodec.normalizePhoneNumber(number) == null) continue
                    rows += NeaRerLocalContactMatchPolicy.LocalPhone(
                        cursor.getLong(idColumn),
                        cursor.getString(nameColumn).orEmpty(),
                        number
                    )
                }
            }
            NeaRerLocalContactMatchPolicy.match(rows, verifiedPeerPhones)
        } catch (_: SecurityException) {
            // Permission can be revoked between the permission check and query.
            emptyList()
        } catch (_: RuntimeException) {
            // A provider failure must not crash Chats or block nearby messaging.
            emptyList()
        }
    }
}
