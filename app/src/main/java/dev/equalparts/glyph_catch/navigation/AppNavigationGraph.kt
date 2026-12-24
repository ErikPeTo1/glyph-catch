package dev.equalparts.glyph_catch.navigation

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import dev.equalparts.glyph_catch.data.Item
import dev.equalparts.glyph_catch.data.PokemonDatabase
import dev.equalparts.glyph_catch.data.PreferencesManager
import dev.equalparts.glyph_catch.gameplay.WeatherProviderFactory
import dev.equalparts.glyph_catch.screens.CaughtPokemonDetailScreen
import dev.equalparts.glyph_catch.screens.CaughtScreen
import dev.equalparts.glyph_catch.screens.HomeScreen
import dev.equalparts.glyph_catch.screens.InventoryScreen
import dev.equalparts.glyph_catch.screens.MissionsScreen
import dev.equalparts.glyph_catch.screens.PokedexEntryScreen
import dev.equalparts.glyph_catch.screens.PokedexScreen
import dev.equalparts.glyph_catch.screens.PokemonSelectionScreen
import dev.equalparts.glyph_catch.screens.SettingsScreen
import dev.equalparts.glyph_catch.screens.StatsScreen
import dev.equalparts.glyph_catch.screens.inventory.InventoryItemDetailScreen
import dev.equalparts.glyph_catch.screens.inventory.ItemBrowse
import dev.equalparts.glyph_catch.screens.professor.MiningScreen
import dev.equalparts.glyph_catch.screens.professor.PokegearScreen
import dev.equalparts.glyph_catch.util.TrainerTipsProvider

@Composable
fun AppNavigationGraph(navController: NavHostController, db: PokemonDatabase) {
    val context = LocalContext.current
    val preferencesManager = remember { PreferencesManager(context) }
    val weatherConfigFlow = remember(preferencesManager) { preferencesManager.watchWeatherConfig() }
    val weatherConfig by weatherConfigFlow.collectAsStateWithLifecycle(preferencesManager.getWeatherConfig())
    val weatherProvider = remember(weatherConfig) {
        WeatherProviderFactory.create(preferencesManager, weatherConfig)
    }
    DisposableEffect(weatherProvider) {
        onDispose { weatherProvider.close() }
    }
    val tipsProvider = remember { TrainerTipsProvider(context, preferencesManager) }

    NavHost(
        navController = navController,
        startDestination = AppScreen.Home.route
    ) {
        screen(AppScreen.Home.route) {
            HomeScreen(
                db = db,
                weatherProvider = weatherProvider,
                tipsProvider = tipsProvider,
                preferencesManager = preferencesManager,
                onSettingsClick = {
                    navController.navigate(AppScreen.Settings.route)
                },
                onPokemonClick = { caughtPokemon ->
                    navController.navigateToCaughtDetail(caughtPokemon.id, fromHome = true)
                },
                onPokedexClick = {
                    navController.navigate(AppScreen.Pokedex.route)
                },
                onBagClick = {
                    navController.navigate(AppScreen.Inventory.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onWeatherSettingsClick = {
                    navController.navigate(AppScreen.Settings.route)
                },
                onStatsClick = { navController.navigate("home/stats") },
                onMissionsClick = { navController.navigate("home/missions") },
                onPokegearClick = { navController.navigate("home/pokegear") },
                onSpeciesClick = { navController.navigate("pokedex/entry/$it") }
            )
        }
        screen("home/pokegear") {
            PokegearScreen(
                db = db,
                preferencesManager = preferencesManager,
                onBackClick = { navController.navigateUp() },
                onMine = { navController.navigate("home/pokegear/mine") }
            )
        }
        screen("home/pokegear/mine") {
            MiningScreen(db = db, preferencesManager = preferencesManager, onBackClick = { navController.navigateUp() })
        }
        screen("home/stats") {
            StatsScreen(db = db, preferencesManager = preferencesManager, onBackClick = { navController.navigateUp() })
        }
        screen("home/missions") {
            MissionsScreen(db = db, preferencesManager = preferencesManager, onBackClick = {
                navController.navigateUp()
            })
        }
        screen(AppScreen.Pokedex.route) {
            PokedexScreen(
                db = db,
                onPokemonClick = { speciesId -> navController.navigate("pokedex/entry/$speciesId") }
            )
        }
        screen(
            route = "pokedex/entry/{speciesId}",
            arguments = listOf(navArgument("speciesId") { type = NavType.IntType })
        ) { backStackEntry ->
            PokedexEntryScreen(
                db = db,
                speciesId = backStackEntry.arguments?.getInt("speciesId") ?: 1,
                onSeeInPc = { navController.navigateToPokemon(it) },
                onNavigateUp = { navController.navigateUp() }
            )
        }
        screen(
            route = AppScreen.Caught.route,
            arguments = listOf(
                navArgument("search") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val search = backStackEntry.arguments?.getString("search") ?: ""
            CaughtScreen(
                db = db,
                initialSearchQuery = search,
                onPokemonClick = { caughtPokemon ->
                    navController.navigateToCaughtDetail(caughtPokemon.id)
                }
            )
        }
        listOf("caught/detail/{pokemonId}", "home/detail/{pokemonId}").forEach { route ->
            screen(
                route = route,
                arguments = listOf(
                    navArgument("pokemonId") {
                        type = NavType.StringType
                    }
                )
            ) { backStackEntry ->
                val pokemonId = backStackEntry.arguments?.getString("pokemonId") ?: return@screen
                CaughtPokemonDetailScreen(
                    db = db,
                    preferencesManager = preferencesManager,
                    pokemonId = pokemonId,
                    onNavigateUp = { navController.navigateUp() },
                    onOpenPokedex = { navController.navigate("pokedex/entry/$it") }
                )
            }
        }

        screen(AppScreen.Inventory.route) {
            InventoryScreen(
                db = db,
                onItemClick = { item ->
                    navController.navigateToInventoryItem(item)
                },
                onScreenShown = {
                    preferencesManager.markSuperRodIndicatorSeen()
                }
            )
        }

        screen(
            route = "inventory/detail/{itemId}",
            arguments = listOf(
                navArgument("itemId") {
                    type = NavType.IntType
                }
            ),
            // Swiping from one item to the next slides sideways, like the Pokémon details;
            // coming from the Bag keeps the usual transition
            enterTransition = {
                if (initialState.destination.route == targetState.destination.route) {
                    slideInHorizontally { it * ItemBrowse.lastDirection }
                } else {
                    null
                }
            },
            exitTransition = {
                if (initialState.destination.route == targetState.destination.route) {
                    slideOutHorizontally { -it * ItemBrowse.lastDirection }
                } else {
                    null
                }
            }
        ) { backStackEntry ->
            val itemId = backStackEntry.arguments?.getInt("itemId") ?: return@screen
            val selectedPokemonIdFlow = remember(backStackEntry) {
                backStackEntry.savedStateHandle.getStateFlow<String?>(SELECTED_POKEMON_RESULT_KEY, null)
            }
            val selectedPokemonId by selectedPokemonIdFlow.collectAsStateWithLifecycle(null)
            InventoryItemDetailScreen(
                db = db,
                preferencesManager = preferencesManager,
                itemId = itemId,
                selectedPokemonId = selectedPokemonId,
                onSelectionConsumed = {
                    backStackEntry.savedStateHandle.remove<String>(SELECTED_POKEMON_RESULT_KEY)
                },
                onSelectPokemonClick = { item ->
                    navController.navigate("inventory/detail/${item.ordinal}/select")
                },
                onItemUsed = {
                    navController.popBackStack(AppScreen.Home.route, inclusive = false)
                },
                onItemGone = {
                    if (navController.currentBackStackEntry == backStackEntry) navController.navigateUp()
                },
                onBrowse = { next ->
                    // In place of this one, so Back still goes straight to the Bag
                    navController.navigate("inventory/detail/$next") {
                        popUpTo(backStackEntry.destination.id) { inclusive = true }
                    }
                },
                onBackClick = { navController.navigateUp() }
            )
        }

        screen(
            route = "inventory/detail/{itemId}/select",
            arguments = listOf(
                navArgument("itemId") {
                    type = NavType.IntType
                }
            )
        ) { backStackEntry ->
            val itemId = backStackEntry.arguments?.getInt("itemId") ?: return@screen
            val item = Item.entries.getOrNull(itemId) ?: run {
                navController.navigateUp()
                return@screen
            }
            PokemonSelectionScreen(
                db = db,
                item = item,
                onPokemonSelected = { pokemon ->
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(SELECTED_POKEMON_RESULT_KEY, pokemon.id)
                    navController.popBackStack()
                },
                onBackClick = { navController.navigateUp() }
            )
        }

        screen(AppScreen.Settings.route) {
            SettingsScreen(
                onBackClick = { navController.navigateUp() }
            )
        }
    }
}

private const val SELECTED_POKEMON_RESULT_KEY = "selectedPokemonId"

/**
 * [composable] for every screen here. Going back, the screen being left fades out on top of the one
 * coming in, so while it fades it would catch the taps meant for the new one: it ignores them instead.
 */
private fun NavGraphBuilder.screen(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    enterTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition?)? = null,
    exitTransition: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition?)? = null,
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit
) = composable(route, arguments, enterTransition = enterTransition, exitTransition = exitTransition) { entry ->
    val leaving = transition.targetState == EnterExitState.PostExit
    val blockTaps = if (leaving) {
        Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
    } else {
        Modifier
    }
    Box(blockTaps, propagateMinConstraints = true) { this@composable.content(entry) }
}
