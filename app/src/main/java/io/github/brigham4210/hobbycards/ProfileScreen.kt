package io.github.brigham4210.hobbycards

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card as MaterialCard
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.UUID

@Composable
fun ProfileScreen(
    cards: List<Card>,
    onAddCard: (Card) -> Unit,
    onUpdateCard: (Card) -> Unit,
    onDeleteCard: (Card) -> Unit,
    onShareCard: (Card) -> Unit,
    modifier: Modifier = Modifier,
    showAddButton: Boolean = true
) {
    var showDialog by remember { mutableStateOf(false) }
    var cardToEdit by remember { mutableStateOf<Card?>(null) }
    var cardToShowQR by remember { mutableStateOf<Card?>(null) }

    Scaffold(
        floatingActionButton = {
            if (showAddButton) {
                FloatingActionButton(onClick = {
                    cardToEdit = null
                    showDialog = true
                }) {
                    Icon(Icons.Default.Add, contentDescription = "Add Card")
                }
            }
        },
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
                    if (cardToEdit == null) {
                        onAddCard(card)
                    } else {
                        onUpdateCard(card)
                    }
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

@Composable
fun QRCodeDialog(
    card: Card,
    onDismiss: () -> Unit,
    onShareImage: () -> Unit
) {
    val qrText = CardShareFormat.toJson(card)

    // While this dialog is open, a friend's phone on the Home screen can tap ours to get the card.
    DisposableEffect(qrText) {
        CardHceService.payload = qrText.toByteArray(Charsets.UTF_8)
        onDispose { CardHceService.payload = null }
    }

    val qrBitmap = remember(qrText) { QRCodeGenerator.generateQRCode(qrText) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(text = "Share ${card.name}", style = MaterialTheme.typography.titleLarge)
                
                qrBitmap?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = "QR Code",
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                    )
                }

                Text(
                    text = "Or tap the back of your phone to a friend's. They need HobbyCards open on the Home tab.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onShareImage) {
                        Text("Share Text")
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
fun CardItem(
    card: Card,
    onEdit: (() -> Unit)?,
    onDelete: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: (() -> Unit)?
) {
    MaterialCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = card.name, style = MaterialTheme.typography.titleMedium)
                Text(text = card.title, style = MaterialTheme.typography.bodyMedium)
                
                card.contacts.forEach { contact ->
                    if (contact.label.isNotBlank() && contact.value.isNotBlank()) {
                        Text(text = "${contact.label}: ${contact.value}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            
            Column {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (card.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (card.isFavorite) "Remove from favorites" else "Add to favorites"
                    )
                }
                if (onShare != null) {
                    IconButton(onClick = onShare) {
                        Icon(Icons.Default.Share, contentDescription = "Share")
                    }
                }
                if (onEdit != null) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit")
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardDialog(
    card: Card?,
    onDismiss: () -> Unit,
    onSave: (Card) -> Unit
) {
    var name by remember { mutableStateOf(card?.name ?: "") }
    var title by remember { mutableStateOf(card?.title ?: "") }
    var customContacts by remember { mutableStateOf(card?.contacts ?: emptyList()) }
    
    var isAddingContact by remember { mutableStateOf(false) }
    var newContactLabel by remember { mutableStateOf("") }

    val commonLabels = listOf(
        "Email", "Phone", "LinkedIn", "Instagram", "Facebook", 
        "X (Twitter)", "Threads", "Snapchat", "TikTok", 
        "YouTube", "Website", "GitHub", "Discord", "Other"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(0.8f)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (card == null) "Add Card" else "Edit Card",
                    style = MaterialTheme.typography.titleLarge
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Contacts", style = MaterialTheme.typography.titleMedium)

                customContacts.forEachIndexed { index, contact ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = contact.value,
                            onValueChange = { newValue ->
                                customContacts = customContacts.toMutableList().apply {
                                    this[index] = contact.copy(value = newValue)
                                }
                            },
                            label = { Text(contact.label) },
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            customContacts = customContacts.toMutableList().apply { removeAt(index) }
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove")
                        }
                    }
                }

                if (isAddingContact) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        var expanded by remember { mutableStateOf(false) }
                        
                        ExposedDropdownMenuBox(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = newContactLabel,
                                onValueChange = { newContactLabel = it },
                                label = { Text("Select or Type Label") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryEditable, true)
                                    .fillMaxWidth(),
                                singleLine = true
                            )
                            
                            ExposedDropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false }
                            ) {
                                commonLabels.forEach { label ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            if (label != "Other") {
                                                newContactLabel = label
                                            }
                                            expanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                if (newContactLabel.isNotBlank()) {
                                    customContacts = customContacts + Contact(label = newContactLabel, value = "")
                                    newContactLabel = ""
                                    isAddingContact = false
                                }
                            }) {
                                Icon(Icons.Default.Check, contentDescription = "Confirm")
                            }
                            IconButton(onClick = {
                                newContactLabel = ""
                                isAddingContact = false
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Cancel")
                            }
                        }
                    }
                } else {
                    IconButton(
                        onClick = { isAddingContact = true },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Contact Field")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    TextButton(onClick = {
                        onSave(
                            Card(
                                id = card?.id ?: UUID.randomUUID().toString(),
                                name = name,
                                title = title,
                                contacts = customContacts,
                                isFavorite = card?.isFavorite ?: false,
                                isFriend = card?.isFriend ?: false
                            )
                        )
                    }) { Text("Save") }
                }
            }
        }
    }
}
