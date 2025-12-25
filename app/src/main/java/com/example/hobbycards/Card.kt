package com.example.hobbycards

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import java.util.UUID

@Entity(tableName = "cards")
@TypeConverters(CustomContactConverter::class)
data class Card(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val title: String,
    val email: String,
    val phone: String,
    val customContacts: List<CustomContact> = emptyList()
)

data class CustomContact(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val value: String
)

class CustomContactConverter {
    @TypeConverter
    fun fromString(value: String): List<CustomContact> {
        if (value.isBlank()) return emptyList()
        return value.split("|||").map {
            val parts = it.split(":::")
            if (parts.size == 3) {
                CustomContact(parts[0], parts[1], parts[2])
            } else {
                CustomContact(UUID.randomUUID().toString(), "Unknown", "Error")
            }
        }
    }

    @TypeConverter
    fun fromList(list: List<CustomContact>): String {
        return list.joinToString("|||") { "${it.id}:::${it.label}:::${it.value}" }
    }
}
