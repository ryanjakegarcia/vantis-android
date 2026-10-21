package com.cpsc411a.vantis

import android.content.Context
import androidx.room.Room
import com.cpsc411a.vantis.data.FleetRepository
import com.cpsc411a.vantis.data.SettingsRepository
import com.cpsc411a.vantis.data.local.VantisDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Hand-rolled dependency graph; one instance lives on [VantisApplication]. */
class AppContainer(context: Context) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val database: VantisDatabase by lazy {
        Room.databaseBuilder(context, VantisDatabase::class.java, "vantis.db")
            .fallbackToDestructiveMigration()
            .build()
    }

    val settingsRepository: SettingsRepository by lazy { SettingsRepository(context) }
    val fleetRepository: FleetRepository by lazy {
        FleetRepository(settingsRepository, database.serviceDao(), appScope)
    }
}
