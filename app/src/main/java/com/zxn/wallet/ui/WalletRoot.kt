package com.zxn.wallet.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.zxn.wallet.R
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.ui.accounts.AccountEditorScreen
import com.zxn.wallet.ui.accounts.AccountsScreen
import com.zxn.wallet.ui.activity.ActivityScreen
import com.zxn.wallet.ui.categories.CategoriesScreen
import com.zxn.wallet.ui.categories.CategoryEditorScreen
import com.zxn.wallet.ui.aisettings.AiSettingsScreen
import com.zxn.wallet.ui.notes.NoteEditorScreen
import com.zxn.wallet.ui.notes.NotesScreen
import com.zxn.wallet.ui.assistant.AssistantScreen
import com.zxn.wallet.ui.budgets.BudgetsScreen
import com.zxn.wallet.ui.home.HomeScreen
import com.zxn.wallet.ui.recurring.RecurringEditorScreen
import com.zxn.wallet.ui.recurring.RecurringScreen
import com.zxn.wallet.ui.stats.StatsScreen
import com.zxn.wallet.ui.settings.SettingsScreen
import com.zxn.wallet.ui.transaction.TransactionEditorScreen

enum class TopLevel(
    val route: String,
    @StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    HOME("home", R.string.nav_home, Icons.Outlined.Home, Icons.Filled.Home),
    ACTIVITY("activity", R.string.nav_activity, Icons.Outlined.ReceiptLong, Icons.Filled.ReceiptLong),
    STATS("stats", R.string.nav_stats, Icons.Outlined.PieChart, Icons.Filled.PieChart),
    ASSISTANT("assistant", R.string.nav_ai, Icons.Outlined.AutoAwesome, Icons.Filled.AutoAwesome),
    NOTES("notes", R.string.nav_notes, Icons.Outlined.StickyNote2, Icons.Filled.StickyNote2),
}

private fun idArg() = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L })

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalletRoot() {
    val nav = rememberNavController()
    val backStackEntry by nav.currentBackStackEntryAsState()
    val current = backStackEntry?.destination
    val snackbar = remember { SnackbarHostState() }

    val isTopLevel = TopLevel.entries.any { it.route == current?.route }
    val route = current?.route
    val showFab = route == TopLevel.HOME.route || route == TopLevel.ACTIVITY.route || route == TopLevel.NOTES.route
    // Hide the bottom bar while typing (e.g. chatting with the assistant) so the input sits right above the keyboard.
    val imeVisible = WindowInsets.isImeVisible

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (showFab) FloatingActionButton(
                onClick = { if (route == TopLevel.NOTES.route) nav.navigate(Routes.note()) else nav.navigate(Routes.transaction()) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
            ) { Icon(Icons.Rounded.Add, stringResource(if (route == TopLevel.NOTES.route) R.string.notes_new else R.string.add_transaction)) }
        },
        bottomBar = {
            if (isTopLevel && !imeVisible) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                TopLevel.entries.forEach { dest ->
                    val selected = current?.hierarchy?.any { it.route == dest.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = { nav.navigateTopLevel(dest.route) },
                        icon = { Icon(if (selected) dest.selectedIcon else dest.icon, contentDescription = null) },
                        label = { Text(stringResource(dest.label), maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onSurface,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            indicatorColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = TopLevel.HOME.route, modifier = Modifier.padding(padding).consumeWindowInsets(padding)) {
            composable(TopLevel.HOME.route) {
                HomeScreen(
                    onTransactionClick = { nav.navigate(Routes.transaction(it)) },
                    onAccountClick = { nav.navigate(Routes.account(it)) },
                    onManageAccounts = { nav.navigate(Routes.ACCOUNTS) },
                    onAskWallet = { nav.navigateTopLevel(TopLevel.ASSISTANT.route) },
                    onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                    onOpenBudgets = { nav.navigate(Routes.BUDGETS) },
                    onOpenRecurring = { nav.navigate(Routes.RECURRING) },
                )
            }
            composable(TopLevel.ACTIVITY.route) {
                ActivityScreen(snackbar = snackbar, onOpen = { nav.navigate(Routes.transaction(it)) })
            }
            composable(TopLevel.STATS.route) { StatsScreen() }
            composable(TopLevel.ASSISTANT.route) { AssistantScreen(onOpenAiSettings = { nav.navigate(Routes.AI_SETTINGS) }) }
            composable(TopLevel.NOTES.route) {
                NotesScreen(
                    onOpen = { nav.navigate(Routes.note(it)) },
                    onNewChecklist = { nav.navigate(Routes.note(checklist = true)) },
                )
            }
            composable(
                Routes.NOTE,
                arguments = idArg() + navArgument("checklist") { type = NavType.BoolType; defaultValue = false },
            ) { NoteEditorScreen(onClose = { nav.popBackStack() }) }
            composable(Routes.AI_SETTINGS) { AiSettingsScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    snackbar = snackbar,
                    onBack = { nav.popBackStack() },
                    onAiSettings = { nav.navigate(Routes.AI_SETTINGS) },
                    onAccounts = { nav.navigate(Routes.ACCOUNTS) },
                    onCategories = { nav.navigate(Routes.CATEGORIES) },
                    onRecurring = { nav.navigate(Routes.RECURRING) },
                    onBudgets = { nav.navigate(Routes.BUDGETS) },
                )
            }

            composable(Routes.TRANSACTION, arguments = idArg()) { TransactionEditorScreen(onClose = { nav.popBackStack() }) }

            composable(Routes.ACCOUNTS) {
                AccountsScreen(
                    onBack = { nav.popBackStack() },
                    onOpen = { nav.navigate(Routes.account(it)) },
                    onAdd = { nav.navigate(Routes.account()) },
                )
            }
            composable(Routes.ACCOUNT, arguments = idArg()) { AccountEditorScreen(onClose = { nav.popBackStack() }) }

            composable(Routes.RECURRING) {
                RecurringScreen(
                    onBack = { nav.popBackStack() },
                    onOpen = { nav.navigate(Routes.recurringEdit(it)) },
                    onAdd = { nav.navigate(Routes.recurringEdit()) },
                )
            }
            composable(Routes.RECURRING_EDIT, arguments = idArg()) { RecurringEditorScreen(onClose = { nav.popBackStack() }) }
            composable(Routes.BUDGETS) { BudgetsScreen(onBack = { nav.popBackStack() }) }

            composable(Routes.CATEGORIES) {
                CategoriesScreen(
                    onBack = { nav.popBackStack() },
                    onOpen = { id, type -> nav.navigate(Routes.category(id, type)) },
                    onAdd = { type: TransactionType -> nav.navigate(Routes.category(-1, type)) },
                )
            }
            composable(
                Routes.CATEGORY,
                arguments = idArg() + navArgument("type") { type = NavType.StringType; defaultValue = "EXPENSE" },
            ) { CategoryEditorScreen(onClose = { nav.popBackStack() }) }
        }
    }
}

private fun NavController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
