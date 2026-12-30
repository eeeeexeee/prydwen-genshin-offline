package com.prydwen.genshin.offline

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.prydwen.genshin.offline.data.model.TierListMode
import com.prydwen.genshin.offline.ui.screens.BrowserSyncScreen
import com.prydwen.genshin.offline.ui.screens.CharacterDetailScreen
import com.prydwen.genshin.offline.ui.screens.SettingsScreen
import com.prydwen.genshin.offline.ui.screens.TierListScreen
import com.prydwen.genshin.offline.ui.theme.PrydwenGenshinTheme
import com.prydwen.genshin.offline.ui.viewmodel.CharacterDetailViewModel
import com.prydwen.genshin.offline.ui.viewmodel.TierListViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as PrydwenApplication
        val repository = app.repository
        val preferences = app.preferences

        setContent {
            PrydwenGenshinTheme {
                val navController = rememberNavController()
                val settings by preferences.settings.collectAsStateWithLifecycle()

                NavHost(navController = navController, startDestination = "tier_list") {
                    composable("tier_list") { backStackEntry ->
                        val vm: TierListViewModel = viewModel(
                            factory = TierListViewModel.Factory(repository, settings.defaultTab)
                        )
                        val state by vm.uiState.collectAsStateWithLifecycle()

                        val importedHtml by backStackEntry.savedStateHandle
                            .getStateFlow<String?>("imported_html", null)
                            .collectAsStateWithLifecycle()

                        LaunchedEffect(importedHtml) {
                            importedHtml?.let { html ->
                                vm.importHtmlFromBrowser(html)
                                backStackEntry.savedStateHandle.remove<String>("imported_html")
                            }
                        }

                        TierListScreen(
                            state = state,
                            settings = settings,
                            onSelectMode = vm::selectMode,
                            onSelectBoss = vm::selectBoss,
                            onSearchChange = vm::updateSearch,
                            onToggleElement = vm::toggleElement,
                            onToggleRarity = vm::toggleRarity,
                            onResetFilters = vm::resetFilters,
                            onSyncClick = vm::syncCurrentMode,
                            onSettingsClick = { navController.navigate("settings") },
                            onDismissBanner = vm::clearBanner,
                            onCharacterClick = { slug ->
                                navController.navigate("character/${Uri.encode(slug)}")
                            },
                            onOpenBrowserSync = { url ->
                                val multi = state.selectedMode == TierListMode.STYGIAN_ONSLAUGHT
                                val bossKey = if (multi) state.selectedBossKey else ""
                                navController.navigate(
                                    "browser_sync?url=${Uri.encode(url)}&multi=$multi&boss=${Uri.encode(bossKey)}"
                                )
                            },
                            onDismissVerification = vm::dismissVerificationPrompt
                        )
                    }

                    composable("settings") {
                        var tierCount by remember { mutableIntStateOf(0) }
                        var charCount by remember { mutableIntStateOf(0) }
                        val scope = rememberCoroutineScope()

                        LaunchedEffect(Unit) {
                            val (t, c) = repository.getCacheStats()
                            tierCount = t
                            charCount = c
                        }

                        SettingsScreen(
                            settings = settings,
                            tierEntryCount = tierCount,
                            characterGuideCount = charCount,
                            onUpdateSettings = { transform -> preferences.update(transform) },
                            onResetSettings = { preferences.resetDefaults() },
                            onClearCharacterCache = {
                                scope.launch {
                                    repository.clearSyncedCharacterGuides()
                                    val (t, c) = repository.getCacheStats()
                                    tierCount = t
                                    charCount = c
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = "character/{slug}",
                        arguments = listOf(navArgument("slug") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val slug = backStackEntry.arguments?.getString("slug").orEmpty()
                        val vm: CharacterDetailViewModel = viewModel(
                            key = "char_$slug",
                            factory = CharacterDetailViewModel.Factory(slug, repository)
                        )
                        val state by vm.uiState.collectAsStateWithLifecycle()

                        val importedHtml by backStackEntry.savedStateHandle
                            .getStateFlow<String?>("imported_html", null)
                            .collectAsStateWithLifecycle()

                        LaunchedEffect(importedHtml) {
                            importedHtml?.let { html ->
                                vm.importHtmlFromBrowser(html)
                                backStackEntry.savedStateHandle.remove<String>("imported_html")
                            }
                        }

                        CharacterDetailScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSyncClick = vm::syncCharacter,
                            onDismissBanner = vm::clearBanner,
                            onTeammateClick = { teammateSlug ->
                                navController.navigate("character/${Uri.encode(teammateSlug)}")
                            },
                            onOpenBrowserSync = { url ->
                                navController.navigate("browser_sync?url=${Uri.encode(url)}&multi=false&boss=")
                            },
                            onDismissVerification = vm::dismissVerificationPrompt
                        )
                    }

                    composable(
                        route = "browser_sync?url={url}&multi={multi}&boss={boss}",
                        arguments = listOf(
                            navArgument("url") { type = NavType.StringType },
                            navArgument("multi") { type = NavType.BoolType; defaultValue = false },
                            navArgument("boss") { type = NavType.StringType; defaultValue = "" }
                        )
                    ) { backStackEntry ->
                        val url = backStackEntry.arguments?.getString("url").orEmpty()
                        val isMulti = backStackEntry.arguments?.getBoolean("multi") ?: false
                        val initialBoss = backStackEntry.arguments?.getString("boss").orEmpty()

                        if (isMulti) {
                            val tierEntry = remember(backStackEntry) {
                                navController.getBackStackEntry("tier_list")
                            }
                            val tierVm: TierListViewModel = viewModel(
                                viewModelStoreOwner = tierEntry,
                                factory = TierListViewModel.Factory(repository, settings.defaultTab)
                            )
                            val tierState by tierVm.uiState.collectAsStateWithLifecycle()
                            var toast by remember { mutableStateOf<String?>(null) }

                            BrowserSyncScreen(
                                url = url,
                                multiSaveBosses = tierState.stygianBosses,
                                initialBossKey = initialBoss,
                                statusToast = toast,
                                onClearToast = { toast = null },
                                onBack = { navController.popBackStack() },
                                onSaveHtml = { html, bossKey ->
                                    tierVm.importHtmlFromBrowser(html, bossKey) { message ->
                                        toast = message
                                    }
                                }
                            )
                        } else {
                            BrowserSyncScreen(
                                url = url,
                                onBack = { navController.popBackStack() },
                                onSaveHtml = { html, _ ->
                                    navController.previousBackStackEntry
                                        ?.savedStateHandle
                                        ?.set("imported_html", html)
                                    navController.popBackStack()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
