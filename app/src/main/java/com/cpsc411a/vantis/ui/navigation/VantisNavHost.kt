package com.cpsc411a.vantis.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cpsc411a.vantis.ui.detail.ServiceDetailScreen
import com.cpsc411a.vantis.ui.host.HostScreen
import com.cpsc411a.vantis.ui.login.LoginScreen
import com.cpsc411a.vantis.ui.services.ServicesScreen
import com.cpsc411a.vantis.ui.settings.SettingsScreen

object Routes {
    const val LOGIN = "login"
    const val SERVICES = "services"
    const val HOST = "host"
    const val SETTINGS = "settings"

    const val NAME_ARG = "name"
    const val SERVICE = "service/{$NAME_ARG}"
    fun service(name: String) = "service/$name"
}

@Composable
fun VantisNavHost(
    startDestination: String,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    // Login replaces the whole back stack: Back from the fleet never returns to the form.
    val goToServices: () -> Unit = {
        navController.navigate(Routes.SERVICES) { popUpTo(0) { inclusive = true } }
    }
    val goToLogin: () -> Unit = {
        navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
    }

    NavHost(navController = navController, startDestination = startDestination, modifier = modifier) {
        composable(Routes.LOGIN) {
            LoginScreen(onSignedIn = goToServices)
        }
        composable(Routes.SERVICES) {
            ServicesScreen(
                onServiceClick = { navController.navigate(Routes.service(it)) },
                onHostClick = { navController.navigate(Routes.HOST) },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) },
                onSignInAgain = goToLogin
            )
        }
        composable(
            route = Routes.SERVICE,
            arguments = listOf(navArgument(Routes.NAME_ARG) { type = NavType.StringType })
        ) {
            ServiceDetailScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.HOST) {
            HostScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() }, onSignedOut = goToLogin)
        }
    }
}
