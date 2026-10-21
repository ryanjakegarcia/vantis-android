package com.cpsc411a.shelflife

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cpsc411a.shelflife.data.UserSettings
import com.cpsc411a.shelflife.ui.navigation.ShelfLifeNavHost
import com.cpsc411a.shelflife.ui.theme.ShelfLifeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settingsRepository = (application as ShelfLifeApplication).container.settingsRepository
        setContent {
            // Theme choice is app-scoped state: read straight from DataStore here.
            val settings by settingsRepository.settings
                .collectAsStateWithLifecycle(initialValue = UserSettings())
            ShelfLifeTheme(themeMode = settings.themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ShelfLifeNavHost()
                }
            }
        }
    }
}
