package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CloudSyncRepository
import com.example.data.Expense
import com.example.data.LocalFinanceRepository
import com.example.data.ShoppingItem
import com.example.data.ThemePreferences
import com.example.data.UiState
import com.example.data.local.AppDatabase
import com.example.ui.ExpenseViewModel
import com.example.ui.MainTab
import com.example.ui.components.AddEditExpenseSheet
import com.example.ui.components.BudgetDialog
import com.example.ui.components.CloudSyncAndSettingsSheet
import com.example.ui.components.ExpenseDetailDialog
import com.example.ui.components.MonthPickerDialog
import com.example.ui.components.StatsDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.HesabdarTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HesabdarAppContent()
            }
        }
    }
}

@Composable
fun HesabdarAppContent() {
    val context = LocalContext.current
    val viewModel: ExpenseViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val database = AppDatabase.getInstance(app)
                ExpenseViewModel(
                    localRepository = LocalFinanceRepository(database),
                    themePreferences = ThemePreferences(app),
                    cloudSyncRepository = CloudSyncRepository(app)
                )
            }
        }
    )

    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val selectedMonth by viewModel.selectedMonth.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val lastSyncMillis by viewModel.lastSyncMillis.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    var showAddEditSheet by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var prefillShoppingItem by remember { mutableStateOf<ShoppingItem?>(null) }
    var detailTarget by remember { mutableStateOf<Pair<Expense, Boolean>?>(null) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var showStatsDialog by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    val successData = (dashboardState as? UiState.Success)?.data
    val activeTab = successData?.activeTab ?: MainTab.EXPENSES

    if (activeTab == MainTab.SHOPPING) {
        BackHandler {
            viewModel.setTab(MainTab.EXPENSES)
        }
    }

    HesabdarTheme(themeMode = themeMode) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            },
            floatingActionButton = {
                if (activeTab == MainTab.EXPENSES) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            editingExpense = null
                            prefillShoppingItem = null
                            showAddEditSheet = true
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null
                            )
                        },
                        text = { Text(stringResource(id = R.string.add_expense)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .testTag("add_expense_fab")
                    )
                }
            }
        ) { innerPadding ->
            HomeScreen(
                uiState = dashboardState,
                isSignedIn = currentUser != null,
                isSyncing = isSyncing,
                onExportCsv = { viewModel.exportMonthCsv(context) },
                onOpenStats = { showStatsDialog = true },
                onOpenSettings = { showSettingsSheet = true },
                onPreviousMonth = viewModel::previousMonth,
                onNextMonth = viewModel::nextMonth,
                onOpenMonthPicker = { showMonthPicker = true },
                onEditBudgetClick = { showBudgetDialog = true },
                onSelectTab = viewModel::setTab,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onToggleCategoryFilter = viewModel::toggleCategoryFilter,
                onToggleReceiptFilter = viewModel::toggleReceiptOnlyFilter,
                onClearFilters = viewModel::clearFilters,
                onExpenseClick = { exp -> detailTarget = exp to false },
                onViewReceiptClick = { exp -> detailTarget = exp to true },
                onClearMonthExpenses = {
                    viewModel.clearMonthExpenses(context = context, onSuccess = {})
                },
                onAddShoppingItem = { name, est ->
                    viewModel.addShoppingItem(name = name, estimatedPrice = est)
                },
                onToggleShoppingItem = viewModel::toggleShoppingItem,
                onConvertShoppingToExpense = { shopItem ->
                    editingExpense = null
                    prefillShoppingItem = shopItem
                    showAddEditSheet = true
                },
                onDeleteShoppingItem = viewModel::deleteShoppingItem,
                onCopyUnboughtToNextMonth = viewModel::copyUnboughtToNextMonth,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }

        if (showAddEditSheet) {
            AddEditExpenseSheet(
                editingExpense = editingExpense,
                prefillShoppingItem = prefillShoppingItem,
                defaultMonth = selectedMonth,
                isSaving = isMutating,
                onDismiss = {
                    if (!isMutating) {
                        showAddEditSheet = false
                        editingExpense = null
                        prefillShoppingItem = null
                    }
                },
                onSave = { title, note, amount, category, jalaliDate, pendingUri, keepExisting ->
                    viewModel.saveExpense(
                        context = context,
                        editingExpense = editingExpense,
                        title = title,
                        note = note,
                        amount = amount,
                        category = category,
                        jalaliDate = jalaliDate,
                        pendingReceiptUri = pendingUri,
                        keepExistingReceipt = keepExisting,
                        linkedShoppingItem = prefillShoppingItem,
                        onSuccess = {
                            showAddEditSheet = false
                            editingExpense = null
                            prefillShoppingItem = null
                        }
                    )
                }
            )
        }

        detailTarget?.let { (detailExpense, openFullReceiptDirectly) ->
            ExpenseDetailDialog(
                expense = detailExpense,
                initialShowFullReceipt = openFullReceiptDirectly,
                onDismiss = { detailTarget = null },
                onEdit = {
                    detailTarget = null
                    prefillShoppingItem = null
                    editingExpense = detailExpense
                    showAddEditSheet = true
                },
                onDelete = {
                    viewModel.deleteExpense(
                        context = context,
                        expense = detailExpense,
                        onSuccess = { detailTarget = null }
                    )
                }
            )
        }

        if (showBudgetDialog) {
            BudgetDialog(
                monthLabel = selectedMonth.formattedMonthYear(),
                currentLimit = successData?.budgetLimit,
                isSaving = isMutating,
                onDismiss = { if (!isMutating) showBudgetDialog = false },
                onSave = { limit ->
                    viewModel.saveMonthlyBudget(
                        jalaliYearMonth = selectedMonth.yearMonthKey,
                        limitAmount = limit,
                        onSuccess = { showBudgetDialog = false }
                    )
                }
            )
        }

        if (showMonthPicker) {
            MonthPickerDialog(
                selectedMonth = selectedMonth,
                monthsWithData = successData?.monthsWithData ?: emptySet(),
                onSelectMonth = viewModel::selectMonth,
                onJumpToCurrentMonth = viewModel::selectCurrentMonth,
                onDismiss = { showMonthPicker = false }
            )
        }

        if (showStatsDialog && successData != null) {
            StatsDialog(
                data = successData,
                onDismiss = { showStatsDialog = false }
            )
        }

        if (showSettingsSheet) {
            CloudSyncAndSettingsSheet(
                themeMode = themeMode,
                currentUser = currentUser,
                isSyncing = isSyncing,
                lastSyncMillis = lastSyncMillis,
                monthLabel = selectedMonth.formattedMonthYear(),
                onSelectThemeMode = viewModel::setThemeMode,
                onSyncNow = { viewModel.syncNow(silent = false) },
                onSignedInSuccess = { viewModel.syncNow(silent = false) },
                onExportCsv = { viewModel.exportMonthCsv(context) },
                onDismiss = { showSettingsSheet = false }
            )
        }
    }
}
