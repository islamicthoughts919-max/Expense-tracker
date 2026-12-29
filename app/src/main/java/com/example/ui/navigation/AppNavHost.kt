package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.components.ExpenseBottomNavBar
import com.example.ui.components.TopTab
import com.example.ui.screens.AccountDetailScreen
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.BillsScreen
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.ReviewInboxScreen
import com.example.ui.screens.RulesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplitTransactionScreen
import com.example.ui.screens.SyncCenterScreen
import com.example.ui.screens.TransactionDetailScreen
import com.example.ui.screens.TransactionEditScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.viewmodel.ExpenseViewModel
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.SnackbarEvent
import android.net.Uri

object Routes {
    const val REVIEW = "review"
    const val ACCOUNTS = "accounts"
    const val ACCOUNT_DETAIL = "account_detail/{accountKey}"
    const val BILLS = "bills"
    const val ADD_TXN = "txn_add"
    const val DETAIL = "txn_detail/{txnId}"
    const val EDIT = "txn_edit/{txnId}"
    const val SPLIT = "txn_split/{txnId}"
    const val CATEGORIES = "categories"
    const val RULES = "rules"
    const val SYNC_CENTER = "sync_center"
    const val TRASH = "trash"

    fun accountDetail(key: String) = "account_detail/${Uri.encode(key)}"
    fun detail(id: String) = "txn_detail/$id"
    fun edit(id: String) = "txn_edit/$id"
    fun split(id: String) = "txn_split/$id"
}

@Composable
fun ExpenseLensRoot(
    state: MainUiState,
    viewModel: ExpenseViewModel
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }

    val topLevelRoutes = remember { TopTab.entries.map { it.route }.toSet() }
    val isTopLevel = currentRoute in topLevelRoutes

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SnackbarEvent.Message -> {
                    snackbarHostState.showSnackbar(event.text, duration = SnackbarDuration.Short)
                }
                is SnackbarEvent.UndoDelete -> {
                    val res = snackbarHostState.showSnackbar(
                        message = "Deleted ${event.merchant}",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Long
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.restoreTransaction(event.txnId)
                    }
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = if (isTopLevel) 84.dp else 0.dp)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            NavHost(
                navController = navController,
                startDestination = TopTab.HOME.route
            ) {
                composable(TopTab.HOME.route) {
                    HomeScreen(
                        state = state,
                        onSelectPeriod = viewModel::selectPeriod,
                        onSetCustomPeriod = viewModel::setCustomPeriod,
                        onSyncNow = { viewModel.triggerManualSync() },
                        onOpenSyncCenter = { navController.navigate(Routes.SYNC_CENTER) },
                        onOpenReviewInbox = { navController.navigate(Routes.REVIEW) },
                        onOpenTransaction = { id -> navController.navigate(Routes.detail(id)) },
                        onAddTransaction = { navController.navigate(Routes.ADD_TXN) },
                        onFilterByCategory = { catId ->
                            viewModel.clearFilters()
                            viewModel.updateFilters { it.copy(categoryId = catId) }
                            navController.navigate(TopTab.ACTIVITY.route)
                        },
                        onFilterByChannel = { ch ->
                            viewModel.clearFilters()
                            viewModel.updateFilters { it.copy(channel = ch) }
                            navController.navigate(TopTab.ACTIVITY.route)
                        },
                        onFilterByDay = { start, end ->
                            viewModel.clearFilters()
                            viewModel.updateFilters { it.copy(customStartMillis = start, customEndMillis = end) }
                            navController.navigate(TopTab.ACTIVITY.route)
                        },
                        onOpenActivity = { navController.navigate(TopTab.ACTIVITY.route) },
                        onOpenInsights = { navController.navigate(TopTab.INSIGHTS.route) },
                        onOpenAccounts = { navController.navigate(Routes.ACCOUNTS) },
                        onOpenAccountDetail = { key -> navController.navigate(Routes.accountDetail(key)) },
                        onOpenBills = { navController.navigate(Routes.BILLS) }
                    )
                }

                composable(TopTab.ACTIVITY.route) {
                    val filtered = remember(state.transactions, state.filters, state.categories, state.splits) {
                        viewModel.filteredTransactions(state)
                    }
                    ActivityScreen(
                        state = state,
                        filteredTransactions = filtered,
                        onUpdateFilters = viewModel::updateFilters,
                        onClearFilters = viewModel::clearFilters,
                        onOpenTransaction = { id -> navController.navigate(Routes.detail(id)) },
                        onOpenReviewInbox = { navController.navigate(Routes.REVIEW) },
                        onAddTransaction = { navController.navigate(Routes.ADD_TXN) }
                    )
                }

                composable(TopTab.INSIGHTS.route) {
                    InsightsScreen(
                        state = state,
                        onSelectPeriod = viewModel::selectPeriod,
                        onSetCustomPeriod = viewModel::setCustomPeriod,
                        onFilterByCategory = { catId ->
                            viewModel.clearFilters()
                            viewModel.updateFilters { it.copy(categoryId = catId) }
                            navController.navigate(TopTab.ACTIVITY.route)
                        },
                        onFilterByMerchant = { m ->
                            viewModel.clearFilters()
                            viewModel.updateFilters { it.copy(merchant = m) }
                            navController.navigate(TopTab.ACTIVITY.route)
                        },
                        onFilterByChannel = { ch ->
                            viewModel.clearFilters()
                            viewModel.updateFilters { it.copy(channel = ch) }
                            navController.navigate(TopTab.ACTIVITY.route)
                        },
                        onFilterByPaymentMethod = { pm ->
                            viewModel.clearFilters()
                            viewModel.updateFilters { it.copy(paymentMethod = pm) }
                            navController.navigate(TopTab.ACTIVITY.route)
                        },
                        onFilterByDay = { start, end ->
                            viewModel.clearFilters()
                            viewModel.updateFilters { it.copy(customStartMillis = start, customEndMillis = end) }
                            navController.navigate(TopTab.ACTIVITY.route)
                        }
                    )
                }

                composable(TopTab.BUDGETS.route) {
                    BudgetsScreen(
                        state = state,
                        onSaveBudget = viewModel::saveBudget,
                        onDeleteBudget = viewModel::deleteBudget,
                        onFilterByMerchant = { m ->
                            viewModel.clearFilters()
                            viewModel.updateFilters { it.copy(merchant = m) }
                            navController.navigate(TopTab.ACTIVITY.route)
                        },
                        onOpenBills = { navController.navigate(Routes.BILLS) },
                        onTrackRecurring = viewModel::trackRecurringAsBill
                    )
                }

                composable(TopTab.SETTINGS.route) {
                    SettingsScreen(
                        state = state,
                        viewModel = viewModel,
                        onOpenAccounts = { navController.navigate(Routes.ACCOUNTS) },
                        onOpenBills = { navController.navigate(Routes.BILLS) },
                        onOpenSyncCenter = { navController.navigate(Routes.SYNC_CENTER) },
                        onOpenCategories = { navController.navigate(Routes.CATEGORIES) },
                        onOpenRules = { navController.navigate(Routes.RULES) },
                        onOpenTrash = { navController.navigate(Routes.TRASH) }
                    )
                }

                composable(Routes.ACCOUNTS) {
                    AccountsScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onOpenAccount = { key -> navController.navigate(Routes.accountDetail(key)) },
                        onOpenSyncCenter = { navController.navigate(Routes.SYNC_CENTER) }
                    )
                }

                composable(
                    route = Routes.ACCOUNT_DETAIL,
                    arguments = listOf(navArgument("accountKey") { type = NavType.StringType })
                ) { entry ->
                    val key = Uri.decode(entry.arguments?.getString("accountKey").orEmpty())
                    AccountDetailScreen(
                        accountKey = key,
                        state = state,
                        onBack = { navController.popBackStack() },
                        onOpenTransaction = { id -> navController.navigate(Routes.detail(id)) }
                    )
                }

                composable(Routes.BILLS) {
                    BillsScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onSaveBill = viewModel::saveBillReminder,
                        onDeleteBill = viewModel::deleteBillReminder,
                        onMarkPaid = viewModel::markBillPaid,
                        onTrackRecurring = viewModel::trackRecurringAsBill,
                        onToggleRemindersEnabled = viewModel::setBillRemindersEnabled,
                        onSendTestNotification = viewModel::sendTestBillNotification
                    )
                }

                composable(Routes.REVIEW) {
                    ReviewInboxScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onConfirm = viewModel::confirmReview,
                        onEdit = { id -> navController.navigate(Routes.edit(id)) },
                        onIgnore = viewModel::ignoreTransaction,
                        onMerge = viewModel::mergeDuplicate,
                        onApplyCategoryBulk = { ids, type, catId, subId, saveRule, pattern, canonical ->
                            viewModel.applyCategoryToTransactions(
                                transactionIds = ids,
                                type = type,
                                categoryId = catId,
                                subcategoryId = subId,
                                saveRule = saveRule,
                                rulePattern = pattern,
                                canonicalMerchantName = canonical
                            )
                        },
                        onSaveCategory = viewModel::saveCategory
                    )
                }

                composable(Routes.ADD_TXN) {
                    TransactionEditScreen(
                        txnId = null,
                        state = state,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.DETAIL,
                    arguments = listOf(navArgument("txnId") { type = NavType.StringType })
                ) { entry ->
                    val id = entry.arguments?.getString("txnId").orEmpty()
                    TransactionDetailScreen(
                        txnId = id,
                        state = state,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate(Routes.edit(id)) },
                        onSplit = { navController.navigate(Routes.split(id)) },
                        onDeleted = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.EDIT,
                    arguments = listOf(navArgument("txnId") { type = NavType.StringType })
                ) { entry ->
                    val id = entry.arguments?.getString("txnId").orEmpty()
                    TransactionEditScreen(
                        txnId = id,
                        state = state,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.SPLIT,
                    arguments = listOf(navArgument("txnId") { type = NavType.StringType })
                ) { entry ->
                    val id = entry.arguments?.getString("txnId").orEmpty()
                    SplitTransactionScreen(
                        txnId = id,
                        state = state,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.CATEGORIES) {
                    CategoriesScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onSaveCategory = viewModel::saveCategory,
                        onArchive = viewModel::archiveCategory,
                        onMerge = viewModel::mergeCategories,
                        onDeleteWithReassign = viewModel::deleteCategory
                    )
                }

                composable(Routes.RULES) {
                    RulesScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onSaveRule = viewModel::saveRule,
                        onDeleteRule = viewModel::deleteRule
                    )
                }

                composable(Routes.SYNC_CENTER) {
                    SyncCenterScreen(
                        state = state,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.TRASH) {
                    TrashScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onRestore = viewModel::restoreTransaction,
                        onPermanentDelete = viewModel::permanentlyDeleteTransaction,
                        onUnignore = viewModel::unignoreSource
                    )
                }
            }

            if (isTopLevel) {
                ExpenseBottomNavBar(
                    currentRoute = currentRoute,
                    needsReviewCount = state.analytics.needsReviewCount,
                    showBudgets = state.preferences.budgetsEnabled,
                    onNavigate = { tab ->
                        navController.navigate(tab.route) {
                            popUpTo(TopTab.HOME.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            if (currentRoute == TopTab.HOME.route || currentRoute == TopTab.ACTIVITY.route) {
                ExtendedFloatingActionButton(
                    onClick = { navController.navigate(Routes.ADD_TXN) },
                    icon = {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "Add expense",
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    text = {
                        Text(
                            "Add expense",
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(28.dp),
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 14.dp,
                        pressedElevation = 18.dp
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(end = 18.dp, bottom = 88.dp)
                        .testTag("fab_add_transaction")
                )
            }
        }
    }
}
