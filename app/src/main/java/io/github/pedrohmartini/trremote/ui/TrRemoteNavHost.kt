package io.github.pedrohmartini.trremote.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.pedrohmartini.trremote.data.ProfileRepository
import io.github.pedrohmartini.trremote.ui.details.TorrentDetailScreen
import io.github.pedrohmartini.trremote.ui.details.TorrentDetailViewModel
import io.github.pedrohmartini.trremote.ui.prefs.ServerPrefsScreen
import io.github.pedrohmartini.trremote.ui.prefs.ServerPrefsViewModel
import io.github.pedrohmartini.trremote.ui.profiles.ProfileEditScreen
import io.github.pedrohmartini.trremote.ui.profiles.ProfileEditViewModel
import io.github.pedrohmartini.trremote.ui.profiles.ProfilesScreen
import io.github.pedrohmartini.trremote.ui.profiles.ProfilesViewModel
import io.github.pedrohmartini.trremote.ui.stats.StatsScreen
import io.github.pedrohmartini.trremote.ui.stats.StatsViewModel
import io.github.pedrohmartini.trremote.ui.torrents.TorrentListScreen
import io.github.pedrohmartini.trremote.ui.torrents.TorrentListViewModel
import kotlinx.serialization.Serializable

// Cada tela tem uma "rota"; os parâmetros viajam dentro dela.
@Serializable
private data object TorrentsRoute

@Serializable
private data class TorrentRoute(val hash: String)

@Serializable
private data object ProfilesRoute

@Serializable
private data object AboutRoute

@Serializable
private data object StatsRoute

@Serializable
private data object ServerPrefsRoute

/** [id] nulo = perfil novo. */
@Serializable
private data class ProfileEditRoute(val id: String? = null)

@Composable
fun TrRemoteNavHost(profiles: ProfileRepository) {
    val navController = rememberNavController()
    NavHost(navController, startDestination = TorrentsRoute) {
        composable<TorrentsRoute> {
            TorrentListScreen(
                viewModel = viewModel(
                    factory = viewModelFactory { initializer { TorrentListViewModel(profiles) } },
                ),
                onManageServers = dropUnlessResumed { navController.navigate(ProfilesRoute) },
                onAbout = dropUnlessResumed { navController.navigate(AboutRoute) },
                onStats = dropUnlessResumed { navController.navigate(StatsRoute) },
                onServerPrefs = dropUnlessResumed { navController.navigate(ServerPrefsRoute) },
                onOpenTorrent = { hash ->
                    navController.navigate(TorrentRoute(hash)) { launchSingleTop = true }
                },
            )
        }
        composable<TorrentRoute> { entry ->
            val hash = entry.toRoute<TorrentRoute>().hash
            TorrentDetailScreen(
                viewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { TorrentDetailViewModel(profiles, hash) }
                    },
                ),
                onBack = dropUnlessResumed { navController.popBackStack() },
            )
        }
        composable<StatsRoute> {
            StatsScreen(
                viewModel = viewModel(
                    factory = viewModelFactory { initializer { StatsViewModel(profiles) } },
                ),
                onBack = dropUnlessResumed { navController.popBackStack() },
            )
        }
        composable<ServerPrefsRoute> {
            ServerPrefsScreen(
                viewModel = viewModel(
                    factory = viewModelFactory { initializer { ServerPrefsViewModel(profiles) } },
                ),
                onBack = dropUnlessResumed { navController.popBackStack() },
            )
        }
        composable<AboutRoute> {
            AboutScreen(onBack = dropUnlessResumed { navController.popBackStack() })
        }
        composable<ProfilesRoute> {
            ProfilesScreen(
                viewModel = viewModel(
                    factory = viewModelFactory { initializer { ProfilesViewModel(profiles) } },
                ),
                // dropUnlessResumed ignora um segundo toque durante a troca de tela.
                onBack = dropUnlessResumed { navController.popBackStack() },
                onAdd = dropUnlessResumed { navController.navigate(ProfileEditRoute()) },
                onEdit = { id ->
                    navController.navigate(ProfileEditRoute(id)) { launchSingleTop = true }
                },
            )
        }
        composable<ProfileEditRoute> { entry ->
            val id = entry.toRoute<ProfileEditRoute>().id
            ProfileEditScreen(
                viewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { ProfileEditViewModel(profiles, id) }
                    },
                ),
                onClose = dropUnlessResumed { navController.popBackStack() },
            )
        }
    }
}
