package io.github.brigham4210.hobbycards

import java.util.UUID

data class Card(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val title: String,
    val contacts: List<Contact> = emptyList(),
    val isFavorite: Boolean = false,
    val isFriend: Boolean = false
)

data class Contact(
    val label: String,
    val value: String
)
