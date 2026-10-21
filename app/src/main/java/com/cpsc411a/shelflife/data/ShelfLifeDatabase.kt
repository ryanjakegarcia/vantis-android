package com.cpsc411a.shelflife.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [PantryItem::class], version = 1, exportSchema = false)
abstract class ShelfLifeDatabase : RoomDatabase() {

    abstract fun pantryDao(): PantryDao

    companion object {
        @Volatile
        private var INSTANCE: ShelfLifeDatabase? = null

        fun getInstance(context: Context): ShelfLifeDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ShelfLifeDatabase::class.java,
                    "shelflife.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
