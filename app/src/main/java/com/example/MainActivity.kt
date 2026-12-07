package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.BingwaViewModel
import com.example.ui.screens.BundlesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.OrdersLogsScreen
import com.example.ui.screens.SetupHealthScreen
import com.example.ui.theme.BingwaAutoTheme

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_BUNDLES = "bundles"
const val ROUTE_LOGS = "logs"
const val ROUTE_SETUP = "setup"

private data class BingwaNavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val navDestinations = listOf(
    BingwaNavDestination(ROUTE_DASHBOARD, R.string.nav_dashboard, Icons.Rounded.Bolt, Icons.Outlined.Bolt),
    BingwaNavDestination(ROUTE_BUNDLES, R.string.nav_bundles, Icons.Rounded.GridView, Icons.Outlined.GridView),
    BingwaNavDestination(ROUTE_LOGS, R.string.nav_logs, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    BingwaNavDestination(ROUTE_SETUP, R.string.nav_setup, Icons.Rounded.Tune, Icons.Outlined.Tune)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialTab = intent?.getStringExtra("open_tab")
        setContent {
            BingwaAutoTheme {
                BingwaRootApp(initialTab = initialTab)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BingwaRootApp(
    initialTab: String? = null,
    viewModel: BingwaViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshPermissions()
    }

    LaunchedEffect(initialTab) {
        if (initialTab == ROUTE_LOGS) {
            navController.navigate(ROUTE_LOGS) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(state.toastMessage) {
        val message = state.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeToast()
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        navDestinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            val badgeCount = when (dest.route) {
                                ROUTE_LOGS -> state.metrics.failedOrActionCount
                                ROUTE_SETUP -> (6 - state.permissions.readinessCount).coerceAtLeast(0)
                                else -> 0
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge { Text("$badgeCount") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail {
                        navDestinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DASHBOARD,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 840.dp)
                        .align(Alignment.Top)
                ) {
                    composable(ROUTE_DASHBOARD) {
                        DashboardScreen(
                            state = state,
                            onToggleService = viewModel::toggleService,
                            onSyncSms = viewModel::syncRecentMpesaSms,
                            onBuyBundle = viewModel::buyBundleForNumber,
                            onRetryOrder = viewModel::retryOrder,
                            onCancelOrder = viewModel::cancelOrder,
                            onNavigateToSetup = { navigateTo(ROUTE_SETUP) },
                            onNavigateToOrders = { navigateTo(ROUTE_LOGS) }
                        )
                    }
                    composable(ROUTE_BUNDLES) {
                        BundlesScreen(
                            rules = state.rules,
                            onSaveRule = viewModel::saveBundleRule,
                            onToggleRule = viewModel::toggleBundleRule,
                            onDeleteRule = viewModel::deleteBundleRule,
                            onResetDefaults = viewModel::resetDefaultCatalog,
                            onBuyBundle = viewModel::buyBundleForNumber
                        )
                    }
                    composable(ROUTE_LOGS) {
                        OrdersLogsScreen(
                            orders = state.orders,
                            logs = state.logs,
                            onSyncSms = viewModel::syncRecentMpesaSms,
                            onRetryOrder = viewModel::retryOrder,
                            onCancelOrder = viewModel::cancelOrder,
                            onClearLogs = viewModel::clearLogs
                        )
                    }
                    composable(ROUTE_SETUP) {
                        SetupHealthScreen(
                            permissions = state.permissions,
                            settings = state.settings,
                            onRefreshPermissions = viewModel::refreshPermissions,
                            onSetTargetSimSlot = viewModel::setTargetSimSlot,
                            onSetCooldownSec = viewModel::setInterUssdCooldownSec,
                            onSetMaxRetries = viewModel::setMaxAutoRetries,
                            onSetRetryDelaySec = viewModel::setRetryBaseDelaySec,
                            onSetUssdTimeoutSec = viewModel::setUssdTimeoutSec,
                            onSetAutoStartOnBoot = viewModel::setAutoStartOnBoot,
                            onSetAutoDismiss = viewModel::setAutoDismissUssdDialog,
                            onSetAllowedSenders = viewModel::setAllowedSenders
                        )
                    }
                }
            }
        }
    }
}
