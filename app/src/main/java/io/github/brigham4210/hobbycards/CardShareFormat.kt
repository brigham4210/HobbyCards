package io.github.brigham4210.hobbycards

import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * The JSON format used to pass a card between phones. QR codes, NFC taps and
 * the text share sheet all use this same format.
 */
object CardShareFormat {
    private val gson = Gson()

    fun toJson(card: Card): String {
        val contactInfo = mutableMapOf<String, String>()
        card.contacts.forEach {
            if (it.label.isNotBlank() && it.value.isNotBlank()) {
                contactInfo[it.label.trim()] = it.value
            }
        }

        val exportData = mapOf(
            "Contacts" to listOf(contactInfo),
            "id" to card.id,
            "name" to card.name,
            "title" to card.title
        )
        return gson.toJson(exportData)
    }

    /** Returns the received card (marked as a friend), or null if [data] isn't a card. */
    fun fromJson(data: String): Card? {
        return try {
            val type = object : TypeToken<Map<String, Any>>() {}.type
            val map: Map<String, Any> = gson.fromJson(data, type) ?: return null

            val name = map["name"] as? String ?: "Unknown"
            val title = map["title"] as? String ?: ""

            val rawContactsList = map["Contacts"] as? List<*>
            val contactMap = rawContactsList?.firstOrNull() as? Map<*, *> ?: emptyMap<Any?, Any?>()

            val cardContacts = contactMap.entries.map {
                Contact(
                    label = it.key?.toString() ?: "",
                    value = it.value?.toString() ?: ""
                )
            }

            Card(
                name = name,
                title = title,
                contacts = cardContacts,
                isFriend = true
            )
        } catch (e: Exception) {
            Log.e("CardShareFormat", "Error parsing card data", e)
            null
        }
    }
}
