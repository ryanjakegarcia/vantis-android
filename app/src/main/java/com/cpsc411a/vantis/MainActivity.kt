package com.cpsc411a.vantis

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
import com.cpsc411a.vantis.ui.common.LoadingState
import com.cpsc411a.vantis.ui.navigation.Routes
import com.cpsc411a.vantis.ui.navigation.VantisNavHost
import com.cpsc411a.vantis.ui.theme.VantisTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settingsRepository = (application as VantisApplication).container.settingsRepository
        setContent {
            // Wait for DataStore's first value so the start destination is right
            // (signed in -> fleet, otherwise -> login) rather than flashing the form.
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
            VantisTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val s = settings
                    if (s == null) {
                        LoadingState()
                    } else {
                        VantisNavHost(startDestination = if (s.signedIn) Routes.SERVICES else Routes.LOGIN)
                    }
                }
            }
        }
    }
}
