package com.cpsc411a.shelflife

import android.app.Application
import com.cpsc411a.shelflife.data.SeedData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ShelfLifeApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Seed demo data on first launch only.
        appScope.launch {
            val repo = container.pantryRepository
            if (repo.isEmpty()) SeedData.items().forEach { repo.save(it) }
        }
    }
}
