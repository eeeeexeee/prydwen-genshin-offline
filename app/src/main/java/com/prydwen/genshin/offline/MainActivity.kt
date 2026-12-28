package com.prydwen.genshin.offline

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.prydwen.genshin.offline.ui.screens.BrowserSyncScreen
import com.prydwen.genshin.offline.ui.screens.CharacterDetailScreen
import com.prydwen.genshin.offline.ui.screens.TierListScreen
import com.prydwen.genshin.offline.ui.theme.PrydwenGenshinTheme
import com.prydwen.genshin.offline.ui.viewmodel.CharacterDetailViewModel
import com.prydwen.genshin.offline.ui.viewmodel.TierListViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = (application as PrydwenApplication).repository

        setContent {
            PrydwenGenshinTheme {
                val navController = rememberNavController()

                NavHost(navController = navController, startDestination = "tier_list") {
                    composable("tier_list") { backStackEntry ->
                        val vm: TierListViewModel = viewModel(
                            factory = TierListViewModel.Factory(repository)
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
                            onSelectMode = vm::selectMode,
                            onSearchChange = vm::updateSearch,
                            onToggleElement = vm::toggleElement,
                            onToggleRarity = vm::toggleRarity,
                            onResetFilters = vm::resetFilters,
                            onSyncClick = vm::syncCurrentMode,
                            onDismissBanner = vm::clearBanner,
                            onCharacterClick = { slug ->
                                navController.navigate("character/${Uri.encode(slug)}")
                            },
                            onOpenBrowserSync = { url ->
                                navController.navigate("browser_sync?url=${Uri.encode(url)}")
                            },
                            onDismissVerification = vm::dismissVerificationPrompt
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
                                navController.navigate("browser_sync?url=${Uri.encode(url)}")
                            },
                            onDismissVerification = vm::dismissVerificationPrompt
                        )
                    }

                    composable(
                        route = "browser_sync?url={url}",
                        arguments = listOf(navArgument("url") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val url = backStackEntry.arguments?.getString("url").orEmpty()
                        BrowserSyncScreen(
                            url = url,
                            onBack = { navController.popBackStack() },
                            onSaveHtml = { html ->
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
