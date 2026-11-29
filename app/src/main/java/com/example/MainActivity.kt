package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.ThemeMode
import com.example.notifications.PushNotificationHelper
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SettingsAuthScreen
import com.example.ui.screens.StoreManagementScreen
import com.example.ui.screens.SyncAndNotificationScreen
import com.example.ui.theme.MarsSyncTheme
import com.example.ui.viewmodel.MarsViewModel

object MarsRoutes {
    const val ROUTE_DASHBOARD = "dashboard"
    const val ROUTE_STORES = "stores"
    const val ROUTE_ANALYTICS = "analytics"
    const val ROUTE_SYNC_CENTER = "sync_center"
    const val ROUTE_SETTINGS_AUTH = "settings_auth"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialRoute = intent?.getStringExtra(PushNotificationHelper.EXTRA_NAV_DESTINATION)
        setContent {
            val viewModel: MarsViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            val darkTheme = when (state.settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            MarsSyncTheme(darkTheme = darkTheme) {
                MarsMainApp(
                    viewModel = viewModel,
                    isDarkTheme = darkTheme,
                    initialRoute = initialRoute
                )
            }
        }
    }
}

@Composable
private fun MarsMainApp(
    viewModel: MarsViewModel,
    isDarkTheme: Boolean,
    initialRoute: String?
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: MarsRoutes.ROUTE_DASHBOARD

    LaunchedEffect(initialRoute) {
        if (!initialRoute.isNullOrBlank() && initialRoute != MarsRoutes.ROUTE_DASHBOARD) {
            navController.navigate(initialRoute) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(state.bannerMessage) {
        val msg = state.bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    val navTabs = remember {
        listOf(
            BottomNavTab(
                route = MarsRoutes.ROUTE_DASHBOARD,
                label = "Menu",
                selectedIcon = Icons.Rounded.Dashboard,
                unselectedIcon = Icons.Outlined.Dashboard
            ),
            BottomNavTab(
                route = MarsRoutes.ROUTE_STORES,
                label = "Data Toko",
                selectedIcon = Icons.Rounded.Storefront,
                unselectedIcon = Icons.Outlined.Storefront
            ),
            BottomNavTab(
                route = MarsRoutes.ROUTE_ANALYTICS,
                label = "Analisa",
                selectedIcon = Icons.Rounded.Analytics,
                unselectedIcon = Icons.Outlined.Analytics
            ),
            BottomNavTab(
                route = MarsRoutes.ROUTE_SYNC_CENTER,
                label = "Sync",
                selectedIcon = Icons.Rounded.Sync,
                unselectedIcon = Icons.Outlined.Sync
            )
        )
    }

    val showBottomBar = currentRoute != MarsRoutes.ROUTE_SETTINGS_AUTH

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    navTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        val badgeCount = if (tab.route == MarsRoutes.ROUTE_SYNC_CENTER) {
                            state.pendingQueueCount + state.unreadNotificationsCount
                        } else 0

                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (currentRoute != tab.route) {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (badgeCount > 0) {
                                            Badge { Text(badgeCount.coerceAtMost(99).toString()) }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("nav_tab_${tab.route}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = MarsRoutes.ROUTE_DASHBOARD,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            enterTransition = {
                fadeIn(tween(240)) + slideInHorizontally(tween(260)) { it / 8 }
            },
            exitTransition = {
                fadeOut(tween(180))
            },
            popEnterTransition = {
                fadeIn(tween(220))
            },
            popExitTransition = {
                fadeOut(tween(180)) + slideOutHorizontally(tween(240)) { it / 8 }
            }
        ) {
            composable(MarsRoutes.ROUTE_DASHBOARD) {
                DashboardScreen(
                    state = state,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = {
                        viewModel.setThemeMode(if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK)
                    },
                    onSelectPeriod = viewModel::selectPeriod,
                    onFilterWilayah = viewModel::setWilayahFilter,
                    onRefresh = { viewModel.refreshFromServer(true) },
                    onOpenStores = { navController.navigate(MarsRoutes.ROUTE_STORES) },
                    onOpenAnalytics = { navController.navigate(MarsRoutes.ROUTE_ANALYTICS) },
                    onOpenSyncCenter = { navController.navigate(MarsRoutes.ROUTE_SYNC_CENTER) },
                    onOpenSettingsAuth = { navController.navigate(MarsRoutes.ROUTE_SETTINGS_AUTH) }
                )
            }

            composable(MarsRoutes.ROUTE_STORES) {
                StoreManagementScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onSearchChange = viewModel::setSearchQuery,
                    onWilayahSelect = viewModel::setWilayahFilter,
                    onSaveStore = viewModel::saveStoreRecord,
                    onDeleteStore = viewModel::deleteStoreRecord
                )
            }

            composable(MarsRoutes.ROUTE_ANALYTICS) {
                AnalyticsScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onOpenStoresForRegion = { wil ->
                        viewModel.setWilayahFilter(wil)
                        navController.navigate(MarsRoutes.ROUTE_STORES)
                    }
                )
            }

            composable(MarsRoutes.ROUTE_SYNC_CENTER) {
                SyncAndNotificationScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onSyncNow = { viewModel.refreshFromServer(true) },
                    onFlushQueue = viewModel::flushQueueNow,
                    onClearDoneQueue = viewModel::clearCompletedQueue,
                    onToggleSimulatedOffline = viewModel::setSimulatedOffline,
                    onTogglePushEnabled = viewModel::setPushNotificationsEnabled,
                    onTriggerTestPush = viewModel::triggerTestPushNotification,
                    onMarkAllRead = viewModel::markAllNotificationsRead,
                    onClearNotifications = viewModel::clearNotifications
                )
            }

            composable(MarsRoutes.ROUTE_SETTINGS_AUTH) {
                SettingsAuthScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onLogin = { u, p ->
                        viewModel.login(u, p) {
                            navController.popBackStack()
                        }
                    },
                    onLogout = viewModel::logout,
                    onUpdateUrl = viewModel::updateAppsScriptUrl,
                    onSelectSyncInterval = viewModel::setAutoSyncInterval,
                    onSelectTheme = viewModel::setThemeMode
                )
            }
        }
    }
}
