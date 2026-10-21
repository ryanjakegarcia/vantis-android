package com.cpsc411a.shelflife

import android.content.Context
import com.cpsc411a.shelflife.data.PantryRepository
import com.cpsc411a.shelflife.data.SettingsRepository
import com.cpsc411a.shelflife.data.ShelfLifeDatabase

/**
 * Hand-rolled dependency container (no Hilt needed for an app this size).
 * Created once in [ShelfLifeApplication] and handed to ViewModels through
 * [com.cpsc411a.shelflife.ui.AppViewModelProvider].
 */
class AppContainer(context: Context) {
    private val database: ShelfLifeDatabase by lazy { ShelfLifeDatabase.getInstance(context) }

    val pantryRepository: PantryRepository by lazy { PantryRepository(database.pantryDao()) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(context) }
}
