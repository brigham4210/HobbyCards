package io.github.brigham4210.hobbycards

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileReader
import java.io.FileWriter

class CardRepository(private val context: Context) {
    private val gson = Gson()
    private val fileName = "cards.json"
    private val _cards = MutableStateFlow<List<Card>>(emptyList())
    val cards: StateFlow<List<Card>> = _cards.asStateFlow()

    init {
        loadCards()
    }

    private fun loadCards() {
        val file = File(context.filesDir, fileName)
        if (file.exists()) {
            try {
                FileReader(file).use { reader ->
                    val type = object : TypeToken<List<Card>>() {}.type
                    val loadedCards: List<Card>? = gson.fromJson(reader, type)
                    // distinctBy matches unique IDs to prevent LazyColumn crashes
                    // filter ensures we don't have null objects if the JSON was malformed
                    _cards.value = loadedCards
                        ?.filter { true }
                        ?.distinctBy { it.id } 
                        ?: emptyList()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                // If the file is corrupted, start with an empty list
                _cards.value = emptyList()
            }
        } else {
            _cards.value = emptyList()
        }
    }

    private suspend fun saveCards(cards: List<Card>) {
        withContext(Dispatchers.IO) {
            try {
                val file = File(context.filesDir, fileName)
                FileWriter(file).use { writer ->
                    gson.toJson(cards, writer)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    suspend fun addCard(card: Card) {
        val currentList = _cards.value.toMutableList()
        currentList.add(card)
        // Ensure we don't introduce duplicates when adding
        val uniqueList = currentList.distinctBy { it.id }
        _cards.value = uniqueList
        saveCards(uniqueList)
    }

    suspend fun updateCard(card: Card) {
        val currentList = _cards.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == card.id }
        if (index != -1) {
            currentList[index] = card
            _cards.value = currentList
            saveCards(currentList)
        }
    }

    /** Every saved card (yours and friends') as JSON, for a backup file. */
    fun exportJson(): String = gson.toJson(_cards.value)

    /**
     * Adds the cards from a backup made by [exportJson]. Cards already saved
     * (same id) are kept as they are. Returns how many were added, or null if
     * [json] isn't a HobbyCards backup.
     */
    suspend fun importJson(json: String): Int? {
        val imported: List<Card> = try {
            val type = object : TypeToken<List<Card>>() {}.type
            gson.fromJson<List<Card>>(json, type)
        } catch (e: Exception) {
            return null
        } ?: return null
        // Gson ignores Kotlin non-null types, so drop anything missing required fields.
        @Suppress("SENSELESS_COMPARISON")
        val valid = imported.filter { it != null && it.id != null && it.name != null }
            .map { it.copy(title = it.title ?: "", contacts = it.contacts ?: emptyList()) }
        val existingIds = _cards.value.map { it.id }.toSet()
        val added = valid.distinctBy { it.id }.filter { it.id !in existingIds }
        if (added.isNotEmpty()) {
            val newList = _cards.value + added
            _cards.value = newList
            saveCards(newList)
        }
        return added.size
    }

    suspend fun deleteFriends() {
        val newList = _cards.value.filter { !it.isFriend }
        _cards.value = newList
        saveCards(newList)
    }

    suspend fun deleteAll() {
        _cards.value = emptyList()
        saveCards(emptyList())
    }

    suspend fun deleteCard(card: Card) {
        val currentList = _cards.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == card.id }
        if (index != -1) {
            currentList.removeAt(index)
            _cards.value = currentList
            saveCards(currentList)
        }
    }
}
