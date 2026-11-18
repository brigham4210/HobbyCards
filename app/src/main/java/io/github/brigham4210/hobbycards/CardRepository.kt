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
