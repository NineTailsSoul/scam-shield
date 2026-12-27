package com.scamshield.app.db

import android.content.Context
import android.provider.ContactsContract
import androidx.core.content.edit
import com.scamshield.app.util.Permission
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class TrustedContact(
    val key: String,
    val name: String,
    val number: String,
    val photoUri: String? = null,
)

/**
 * Stores user-selected trusted contacts (e.g. family members) for whom AI
 * does NOT auto-start on call pickup. Never stores call audio or transcripts.
 */
object TrustedContactsStore {
    private const val PREF_NAME = "scam_shield_trusted_contacts"
    private const val KEY_ITEMS = "trusted_json"

    private val json = Json { ignoreUnknownKeys = true }

    fun normalizeKey(rawNumber: String): String {
        val digits = rawNumber.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return if (digits.length > 10) digits.takeLast(10) else digits
    }

    fun matchesAny(trusted: List<TrustedContact>, rawNumber: String): Boolean {
        val target = normalizeKey(rawNumber)
        if (target.length < 4) return false
        return trusted.any { it.key == target }
    }

    fun list(ctx: Context): List<TrustedContact> {
        val raw = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ITEMS, null) ?: return emptyList()
        return try {
            json.decodeFromString<List<TrustedContact>>(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun isTrusted(ctx: Context, rawNumber: String): Boolean {
        if (rawNumber.isBlank()) return false
        return matchesAny(list(ctx), rawNumber)
    }

    fun add(ctx: Context, name: String, number: String, photoUri: String? = null): Boolean {
        val key = normalizeKey(number)
        if (key.length < 4) return false
        val current = list(ctx)
        if (current.any { it.key == key }) return false
        val cleanName = name.trim().ifBlank { number.trim() }
        val item = TrustedContact(
            key = key,
            name = cleanName,
            number = number.trim(),
            photoUri = photoUri,
        )
        save(ctx, (listOf(item) + current).sortedBy { it.name.lowercase() })
        return true
    }

    fun remove(ctx: Context, key: String) {
        val updated = list(ctx).filterNot { it.key == key }
        save(ctx, updated)
    }

    fun loadPhoneContacts(ctx: Context): List<TrustedContact> {
        if (!Permission.contacts.check(ctx)) return emptyList()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
        )
        val seenKeys = HashSet<String>()
        val result = mutableListOf<TrustedContact>()
        try {
            ctx.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                while (cursor.moveToNext()) {
                    val rawNum = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    val key = normalizeKey(rawNum)
                    if (key.length < 4 || !seenKeys.add(key)) continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val photo = if (photoIdx >= 0) cursor.getString(photoIdx) else null
                    result += TrustedContact(
                        key = key,
                        name = name.trim().ifBlank { rawNum.trim() },
                        number = rawNum.trim(),
                        photoUri = photo,
                    )
                }
            }
        } catch (_: Exception) {
        }
        return result
    }

    private fun save(ctx: Context, items: List<TrustedContact>) {
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_ITEMS, json.encodeToString(items))
        }
    }
}
