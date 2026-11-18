package io.github.brigham4210.hobbycards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun FavoriteScreen(
    cards: List<Card>,
    onUpdateCard: (Card) -> Unit,
    onDeleteCard: (Card) -> Unit,
    onShareCard: (Card) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }
    var cardToEdit by remember { mutableStateOf<Card?>(null) }
    var cardToShowQR by remember { mutableStateOf<Card?>(null) }

    Scaffold(
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            contentPadding = innerPadding,
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(cards, key = { it.id }) { card ->
                CardItem(
                    card = card,
                    onEdit = if (!card.isFriend) {
                        {
                            cardToEdit = card
                            showDialog = true
                        }
                    } else null,
                    onDelete = { onDeleteCard(card) },
                    onToggleFavorite = {
                        onUpdateCard(card.copy(isFavorite = !card.isFavorite))
                    },
                    onShare = if (!card.isFriend) {
                        { cardToShowQR = card }
                    } else null
                )
            }
        }

        if (showDialog) {
            CardDialog(
                card = cardToEdit,
                onDismiss = { showDialog = false },
                onSave = { card ->
                    onUpdateCard(card)
                    showDialog = false
                }
            )
        }

        cardToShowQR?.let { card ->
            QRCodeDialog(
                card = card,
                onDismiss = { cardToShowQR = null },
                onShareImage = { onShareCard(card) }
            )
        }
    }
}
