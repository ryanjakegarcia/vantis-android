package com.cpsc411a.shelflife.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cpsc411a.shelflife.ui.detail.ItemDetailScreen
import com.cpsc411a.shelflife.ui.edit.EditItemScreen
import com.cpsc411a.shelflife.ui.pantry.PantryScreen
import com.cpsc411a.shelflife.ui.settings.SettingsScreen

/** All routes in one place so screens never hard-code strings. */
object Routes {
    const val PANTRY = "pantry"
    const val SETTINGS = "settings"

    const val ITEM_ID_ARG = "itemId"
    const val DETAIL = "item/{$ITEM_ID_ARG}"
    fun detail(itemId: Long) = "item/$itemId"

    /** itemId = -1 means "create a new item". */
    const val EDIT = "edit/{$ITEM_ID_ARG}"
    fun edit(itemId: Long = NEW_ITEM_ID) = "edit/$itemId"

    const val NEW_ITEM_ID = -1L
}

@Composable
fun ShelfLifeNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = Routes.PANTRY,
        modifier = modifier
    ) {
        composable(Routes.PANTRY) {
            PantryScreen(
                onItemClick = { id -> navController.navigate(Routes.detail(id)) },
                onAddClick = { navController.navigate(Routes.edit()) },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) }
            )
        }
        composable(
            route = Routes.DETAIL,
            arguments = listOf(navArgument(Routes.ITEM_ID_ARG) { type = NavType.LongType })
        ) {
            ItemDetailScreen(
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate(Routes.edit(id)) }
            )
        }
        composable(
            route = Routes.EDIT,
            arguments = listOf(navArgument(Routes.ITEM_ID_ARG) { type = NavType.LongType })
        ) {
            EditItemScreen(onDone = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
