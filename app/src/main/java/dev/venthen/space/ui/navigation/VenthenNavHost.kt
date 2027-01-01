package dev.venthen.space.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.venthen.space.domain.model.AuthState
import dev.venthen.space.ui.auth.AuthScreen
import dev.venthen.space.ui.components.LoadingStateView
import dev.venthen.space.ui.files.FilesScreen
import dev.venthen.space.ui.integrations.IntegrationsScreen
import dev.venthen.space.ui.preview.PreviewScreen
import dev.venthen.space.ui.profile.ProfileScreen
import dev.venthen.space.ui.starred.StarredScreen
import dev.venthen.space.ui.trash.TrashScreen

sealed class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Files : TopLevelDestination("files", "Files", Icons.Filled.Folder)
    data object Starred : TopLevelDestination("starred", "Starred", Icons.Filled.Star)
    data object Trash : TopLevelDestination("trash", "Trash", Icons.Filled.Delete)
    data object Profile : TopLevelDestination("profile", "Profile", Icons.Filled.Person)
}

object Routes {
    const val PREVIEW = "preview/{fileId}"
    const val INTEGRATIONS = "integrations"
    fun preview(fileId: String): String = "preview/$fileId"
}

private val topLevelDestinations = listOf(
    TopLevelDestination.Files,
    TopLevelDestination.Starred,
    TopLevelDestination.Trash,
    TopLevelDestination.Profile
)

@Composable
fun VenthenRoot(
    rootViewModel: RootViewModel = hiltViewModel()
) {
    val authState by rootViewModel.authState.collectAsStateWithLifecycle()

    when (authState) {
        AuthState.Loading -> {
            LoadingStateView("Initializing Venthen Space…")
        }
        AuthState.Unauthenticated -> {
            AuthScreen()
        }
        is AuthState.Authenticated -> {
            AuthenticatedShell()
        }
    }
}

@Composable
private fun AuthenticatedShell() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = topLevelDestinations.any { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.route } == true
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    topLevelDestinations.forEach { destination ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == destination.route
                        } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(destination.icon, contentDescription = destination.label) },
                            label = { Text(destination.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            NavHost(
                navController = navController,
                startDestination = TopLevelDestination.Files.route
            ) {
                composable(TopLevelDestination.Files.route) {
                    FilesScreen(
                        onOpenFilePreview = { item ->
                            navController.navigate(Routes.preview(item.id))
                        }
                    )
                }
                composable(TopLevelDestination.Starred.route) {
                    StarredScreen(
                        onOpenFilePreview = { item ->
                            navController.navigate(Routes.preview(item.id))
                        }
                    )
                }
                composable(TopLevelDestination.Trash.route) {
                    TrashScreen()
                }
                composable(TopLevelDestination.Profile.route) {
                    ProfileScreen(
                        onOpenIntegrations = {
                            navController.navigate(Routes.INTEGRATIONS)
                        }
                    )
                }
                composable(
                    route = Routes.PREVIEW,
                    arguments = listOf(navArgument("fileId") { type = NavType.StringType })
                ) {
                    PreviewScreen(onNavigateBack = { navController.popBackStack() })
                }
                composable(Routes.INTEGRATIONS) {
                    IntegrationsScreen(onNavigateBack = { navController.popBackStack() })
                }
            }
        }
    }
}
