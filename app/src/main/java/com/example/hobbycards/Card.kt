package com.example.hobbycards

import java.util.UUID

data class Card(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val title: String,
    val email: String,
    val phone: String,
    val customContacts: List<CustomContact> = emptyList(),
    val isFavorite: Boolean = false
)

data class CustomContact(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val value: String
)
