package io.github.brigham4210.hobbycards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class CardViewModel(private val repository: CardRepository) : ViewModel() {
    val cards: StateFlow<List<Card>> = repository.cards

    fun addCard(card: Card) {
        viewModelScope.launch {
            repository.addCard(card)
        }
    }

    fun updateCard(card: Card) {
        viewModelScope.launch {
            repository.updateCard(card)
        }
    }

    fun deleteCard(card: Card) {
        viewModelScope.launch {
            repository.deleteCard(card)
        }
    }

    fun exportJson(): String = repository.exportJson()

    /** Calls [onDone] with the number of cards added, or null if the file wasn't a backup. */
    fun importJson(json: String, onDone: (Int?) -> Unit) {
        viewModelScope.launch {
            onDone(repository.importJson(json))
        }
    }

    fun deleteFriends() {
        viewModelScope.launch { repository.deleteFriends() }
    }

    fun deleteAll() {
        viewModelScope.launch { repository.deleteAll() }
    }
}

class CardViewModelFactory(private val repository: CardRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CardViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return CardViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
