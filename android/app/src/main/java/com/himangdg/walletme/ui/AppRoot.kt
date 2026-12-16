package com.himangdg.walletme.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.himangdg.walletme.MainActivity
import com.himangdg.walletme.data.TxType
import com.himangdg.walletme.ui.screens.*

object Routes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val ACCOUNTS = "accounts"
    const val REPORTS = "reports"
    const val MORE = "more"
    const val CATEGORIES = "categories"
    const val BUDGETS = "budgets"
    const val DEBTS = "debts"
    const val GOALS = "goals"
    const val RECURRING = "recurring"
    const val BACKUP = "backup"
    const val EXPORT = "export"
    const val TRASH = "trash"
    const val SETTINGS = "settings"
    const val ABOUT = "about"

    fun tx(id: Long = 0, type: Int = TxType.EXPENSE, account: Long = 0) = "tx?id=$id&type=$type&acc=$account"
    fun account(id: Long) = "account/$id"
    fun accountEdit(id: Long = 0) = "accountEdit?id=$id"
    fun debt(id: Long) = "debt/$id"
    fun debtEdit(id: Long = 0, type: Int = 1) = "debtEdit?id=$id&type=$type"
    fun recurringEdit(id: Long = 0) = "recurringEdit?id=$id"
    fun categoryTx(id: Long, start: Long, end: Long) = "categoryTx/$id?start=$start&end=$end"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector, val selected: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Beranda", Icons.Outlined.Home, Icons.Filled.Home),
    Tab(Routes.HISTORY, "Riwayat", Icons.Outlined.ReceiptLong, Icons.Filled.ReceiptLong),
    Tab(Routes.ACCOUNTS, "Rekening", Icons.Outlined.AccountBalanceWallet, Icons.Filled.AccountBalanceWallet),
    Tab(Routes.REPORTS, "Laporan", Icons.Outlined.PieChart, Icons.Filled.PieChart),
    Tab(Routes.MORE, "Lainnya", Icons.Outlined.Apps, Icons.Filled.Apps)
)

fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun AppRoot(quickAdd: String?, onQuickConsumed: () -> Unit, activity: MainActivity) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = tabs.any { it.route == route }

    LaunchedEffect(quickAdd) {
        if (quickAdd != null) {
            nav.navigate(Routes.tx(type = if (quickAdd == "income") TxType.INCOME else TxType.EXPENSE))
            onQuickConsumed()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBar) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                tabs.forEach { t ->
                    val sel = route == t.route
                    NavigationBarItem(
                        selected = sel,
                        onClick = { nav.goTab(t.route) },
                        icon = { Icon(if (sel) t.selected else t.icon, t.label) },
                        label = { Text(t.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    ) { pad ->
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(bottom = if (showBar) pad.calculateBottomPadding() else 0.dp)
                .then(if (showBar) Modifier.consumeWindowInsets(PaddingValues(bottom = pad.calculateBottomPadding())) else Modifier),
            enterTransition = { fadeIn() },
            exitTransition = { fadeOut() }
        ) {
            composable(Routes.HOME) { HomeScreen(nav) }
            composable(Routes.HISTORY) { HistoryScreen(nav) }
            composable(Routes.ACCOUNTS) { AccountsScreen(nav) }
            composable(Routes.REPORTS) { ReportScreen(nav) }
            composable(Routes.MORE) { MoreScreen(nav) }
            composable(
                "tx?id={id}&type={type}&acc={acc}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("type") { type = NavType.IntType; defaultValue = TxType.EXPENSE },
                    navArgument("acc") { type = NavType.LongType; defaultValue = 0L }
                )
            ) { e ->
                val a = e.arguments
                TxEditScreen(nav, a?.getLong("id") ?: 0L, a?.getInt("type") ?: TxType.EXPENSE, a?.getLong("acc") ?: 0L)
            }
            composable("account/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                AccountDetailScreen(nav, e.arguments?.getLong("id") ?: 0L)
            }
            composable("accountEdit?id={id}", arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L })) { e ->
                AccountEditScreen(nav, e.arguments?.getLong("id") ?: 0L)
            }
            composable(Routes.CATEGORIES) { CategoriesScreen(nav) }
            composable(
                "categoryTx/{id}?start={start}&end={end}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("start") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("end") { type = NavType.LongType; defaultValue = 0L }
                )
            ) { e ->
                val a = e.arguments
                CategoryTxScreen(nav, a?.getLong("id") ?: 0L, a?.getLong("start") ?: 0L, a?.getLong("end") ?: 0L)
            }
            composable(Routes.BUDGETS) { BudgetScreen(nav) }
            composable(Routes.DEBTS) { DebtsScreen(nav) }
            composable("debt/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                DebtDetailScreen(nav, e.arguments?.getLong("id") ?: 0L)
            }
            composable(
                "debtEdit?id={id}&type={type}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("type") { type = NavType.IntType; defaultValue = 1 }
                )
            ) { e ->
                DebtEditScreen(nav, e.arguments?.getLong("id") ?: 0L, e.arguments?.getInt("type") ?: 1)
            }
            composable(Routes.GOALS) { GoalsScreen(nav) }
            composable(Routes.RECURRING) { RecurringScreen(nav) }
            composable("recurringEdit?id={id}", arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L })) { e ->
                RecurringEditScreen(nav, e.arguments?.getLong("id") ?: 0L)
            }
            composable(Routes.BACKUP) { BackupScreen(nav, activity) }
            composable(Routes.EXPORT) { ExportScreen(nav, activity) }
            composable(Routes.TRASH) { TrashScreen(nav) }
            composable(Routes.SETTINGS) { SettingsScreen(nav, activity) }
            composable(Routes.ABOUT) { AboutScreen(nav) }
        }
    }
}
