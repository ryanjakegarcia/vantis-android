package com.cpsc411a.shelflife.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One row in the `pantry_items` table: a single food item the user is tracking.
 *
 * Dates are stored as epoch days (days since 1970-01-01) so Room can keep them
 * as plain INTEGER columns without any type converters.
 */
@Entity(tableName = "pantry_items")
data class PantryItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val quantity: Int,
    val category: String,
    val location: String,
    val expiresOnEpochDay: Long,
    val addedOnEpochDay: Long,
    val notes: String = ""
)

enum class Category(val label: String, val emoji: String) {
    PRODUCE("Produce", "🥬"),
    DAIRY("Dairy", "🧀"),
    MEAT("Meat & Fish", "🍗"),
    GRAINS("Grains & Bread", "🍞"),
    FROZEN("Frozen", "🧊"),
    SNACKS("Snacks", "🍪"),
    BEVERAGES("Beverages", "🧃"),
    CONDIMENTS("Condiments", "🧂"),
    OTHER("Other", "📦");

    companion object {
        fun fromName(name: String): Category =
            entries.firstOrNull { it.name == name } ?: OTHER
    }
}

enum class StorageLocation(val label: String) {
    FRIDGE("Fridge"),
    FREEZER("Freezer"),
    PANTRY("Pantry");

    companion object {
        fun fromName(name: String): StorageLocation =
            entries.firstOrNull { it.name == name } ?: PANTRY
    }
}
