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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.notifications.NotificationHelper
import com.example.core.security.AppPreferences
import com.example.core.security.configureAppCheck
import com.example.di.AppContainer
import com.example.ui.ai.AiAssistantScreen
import com.example.ui.ai.AiAssistantViewModel
import com.example.ui.budgets.BudgetsScreen
import com.example.ui.budgets.BudgetsViewModel
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.dashboard.DashboardViewModel
import com.example.ui.debts.DebtsScreen
import com.example.ui.debts.DebtsViewModel
import com.example.ui.reports.ReportsScreen
import com.example.ui.reports.ReportsViewModel
import com.example.ui.settings.LockScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.SmartDaftarTheme
import com.example.ui.transactions.TransactionsScreen
import com.example.ui.transactions.TransactionsViewModel

private object Routes {
    const val DASHBOARD = "dashboard"
    const val TRANSACTIONS = "transactions"
    const val DEBTS = "debts"
    const val AI = "ai"
    const val BUDGETS = "budgets"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
}

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val PrimaryTabs = listOf(
    NavTab(Routes.DASHBOARD, R.string.nav_dashboard, Icons.Filled.Home, Icons.Outlined.Home, "nav_dashboard"),
    NavTab(Routes.TRANSACTIONS, R.string.nav_transactions, Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_transactions"),
    NavTab(Routes.DEBTS, R.string.nav_debts, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_debts"),
    NavTab(Routes.AI, R.string.nav_ai, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        // Create notification channels for debt alerts, budget warnings, and daily reminders
        NotificationHelper.createChannels(this)

        enableEdgeToEdge()

        val container = AppContainer(applicationContext)

        setContent {
            val prefs by container.preferencesManager.preferences.collectAsStateWithLifecycle(
                initialValue = AppPreferences()
            )
            var isUnlocked by rememberSaveable { mutableStateOf(false) }

            SmartDaftarTheme(themeMode = prefs.themeMode) {
                if (prefs.isPinEnabled && !isUnlocked) {
                    LockScreen(
                        prefsManager = container.preferencesManager,
                        biometricEnabled = prefs.biometricEnabled,
                        onUnlocked = { isUnlocked = true }
                    )
                } else {
                    SmartDaftarApp(container = container)
                }
            }
        }
    }
}

@Composable
private fun SmartDaftarApp(container: AppContainer) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: Routes.DASHBOARD

    val dashboardVm = remember { DashboardViewModel(container.transactionRepository) }
    val transactionsVm = remember { TransactionsViewModel(container.transactionRepository, container.currencyRepository) }
    val debtsVm = remember { DebtsViewModel(container.debtRepository, container.currencyRepository) }
    val budgetsVm = remember { BudgetsViewModel(container.budgetRepository, container.transactionRepository, container.currencyRepository) }
    val reportsVm = remember { ReportsViewModel(container.transactionRepository, container.debtRepository, container.currencyRepository) }
    val aiVm = remember { AiAssistantViewModel(container.aiRepository) }
    val settingsVm = remember {
        SettingsViewModel(
            currencyRepo = container.currencyRepository,
            backupRepo = container.backupRepository,
            prefsManager = container.preferencesManager,
            auditLogDao = container.database.auditLogDao()
        )
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val showPrimaryNav = PrimaryTabs.any { it.route == currentRoute }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && showPrimaryNav) {
                NavigationRail {
                    PrimaryTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes)
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail && showPrimaryNav) {
                        NavigationBar {
                            PrimaryTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = Routes.DASHBOARD,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(Routes.DASHBOARD) {
                        DashboardScreen(
                            viewModel = dashboardVm,
                            onNavigateToAi = { navigateToTab(Routes.AI) },
                            onNavigateToTransactions = { navigateToTab(Routes.TRANSACTIONS) },
                            onNavigateToDebts = { navigateToTab(Routes.DEBTS) },
                            onNavigateToReports = { navController.navigate(Routes.REPORTS) },
                            onNavigateToBudgets = { navController.navigate(Routes.BUDGETS) },
                            onNavigateToSettings = { navController.navigate(Routes.SETTINGS) }
                        )
                    }
                    composable(Routes.TRANSACTIONS) {
                        TransactionsScreen(viewModel = transactionsVm)
                    }
                    composable(Routes.DEBTS) {
                        DebtsScreen(viewModel = debtsVm)
                    }
                    composable(Routes.AI) {
                        AiAssistantScreen(viewModel = aiVm)
                    }
                    composable(Routes.BUDGETS) {
                        BudgetsScreen(
                            viewModel = budgetsVm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.REPORTS) {
                        ReportsScreen(
                            viewModel = reportsVm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            viewModel = settingsVm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
