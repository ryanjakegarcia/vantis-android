package com.cpsc411a.shelflife.data

import java.time.LocalDate

/** A handful of demo rows so a fresh install is not an empty screen. */
object SeedData {
    fun items(today: LocalDate = LocalDate.now()): List<PantryItem> {
        val t = today.toEpochDay()
        fun item(name: String, qty: Int, cat: Category, loc: StorageLocation, daysOut: Long, notes: String = "") =
            PantryItem(
                name = name, quantity = qty, category = cat.name, location = loc.name,
                expiresOnEpochDay = t + daysOut, addedOnEpochDay = t, notes = notes
            )
        return listOf(
            item("Whole milk", 1, Category.DAIRY, StorageLocation.FRIDGE, 2, "Half gallon"),
            item("Spinach", 1, Category.PRODUCE, StorageLocation.FRIDGE, 1),
            item("Chicken thighs", 4, Category.MEAT, StorageLocation.FRIDGE, -1, "Cook or freeze!"),
            item("Sourdough loaf", 1, Category.GRAINS, StorageLocation.PANTRY, 4),
            item("Greek yogurt", 6, Category.DAIRY, StorageLocation.FRIDGE, 9),
            item("Frozen peas", 2, Category.FROZEN, StorageLocation.FREEZER, 180),
            item("Tortilla chips", 1, Category.SNACKS, StorageLocation.PANTRY, 30),
            item("Oat milk", 2, Category.BEVERAGES, StorageLocation.PANTRY, 45),
            item("Sriracha", 1, Category.CONDIMENTS, StorageLocation.FRIDGE, 200)
        )
    }
}
