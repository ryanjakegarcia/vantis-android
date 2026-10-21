package com.cpsc411a.shelflife.data

import kotlinx.coroutines.flow.Flow

/**
 * Single entry point the ViewModels use for pantry data.
 * Hides Room behind a small API so the UI layer never touches the DAO directly.
 */
class PantryRepository(private val dao: PantryDao) {

    fun observeAll(): Flow<List<PantryItem>> = dao.observeAll()

    fun observeItem(id: Long): Flow<PantryItem?> = dao.observeById(id)

    suspend fun getItem(id: Long): PantryItem? = dao.getById(id)

    suspend fun save(item: PantryItem): Long =
        if (item.id == 0L) dao.insert(item) else { dao.update(item); item.id }

    suspend fun delete(item: PantryItem) = dao.delete(item)

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun isEmpty(): Boolean = dao.count() == 0
}
