package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.authStateFlow
import com.example.data.CloudSyncRepository
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.LocalFinanceRepository
import com.example.data.MonthlyBudget
import com.example.data.ShoppingItem
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.data.UiState
import com.example.util.CsvExportHelper
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.ReceiptImageHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab {
    EXPENSES,
    SHOPPING
}

data class DashboardUiModel(
    val selectedMonth: JalaliDate,
    val activeTab: MainTab,
    val monthExpenses: List<Expense>,
    val filteredExpenses: List<Expense>,
    val totalMonthSpent: Long,
    val allTimeSpent: Long,
    val budgetLimit: Long?,
    val receiptCount: Int,
    val categoryTotals: List<Pair<ExpenseCategory, Long>>,
    val sixMonthTrend: List<Pair<JalaliDate, Long>>,
    val monthsWithData: Set<String>,
    val monthShoppingItems: List<ShoppingItem>,
    val shoppingBoughtCount: Int,
    val shoppingEstimatedTotal: Long,
    val shoppingUnboughtCount: Int,
    val searchQuery: String,
    val selectedCategory: ExpenseCategory?,
    val receiptOnlyFilter: Boolean
)

class ExpenseViewModel(
    private val localRepository: LocalFinanceRepository,
    private val themePreferences: ThemePreferences,
    private val cloudSyncRepository: CloudSyncRepository,
    private val auth: FirebaseAuth = Firebase.auth
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(
        JalaliCalendar.today().copy(day = 1)
    )
    val selectedMonth: StateFlow<JalaliDate> = _selectedMonth.asStateFlow()

    private val _activeTab = MutableStateFlow(MainTab.EXPENSES)
    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow<ExpenseCategory?>(null)
    private val _receiptOnlyFilter = MutableStateFlow(false)

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = themePreferences.themeModeFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ThemeMode.DARK
        )

    val lastSyncMillis: StateFlow<Long?> = themePreferences.lastSyncMillisFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val currentUser: StateFlow<FirebaseUser?> = auth.authStateFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = auth.currentUser
        )

    private val allExpensesFlow = localRepository.allExpensesFlow
        .catch { e ->
            if (e is CancellationException) throw e
            Log.e(TAG, "Error loading local expenses", e)
            emit(emptyList())
        }

    private val allShoppingFlow = localRepository.allShoppingItemsFlow
        .catch { e ->
            if (e is CancellationException) throw e
            Log.e(TAG, "Error loading local shopping items", e)
            emit(emptyList())
        }

    private val allBudgetsFlow = localRepository.allBudgetsFlow
        .catch { e ->
            if (e is CancellationException) throw e
            Log.e(TAG, "Error loading local budgets", e)
            emit(emptyList())
        }

    private data class UiFilterTuple(
        val month: JalaliDate,
        val activeTab: MainTab,
        val query: String,
        val category: ExpenseCategory?,
        val receiptOnly: Boolean
    )

    private val filterFlow = combine(
        _selectedMonth,
        _activeTab,
        _searchQuery,
        _selectedCategory,
        _receiptOnlyFilter
    ) { month, tab, query, category, receiptOnly ->
        UiFilterTuple(month, tab, query, category, receiptOnly)
    }

    val dashboardState: StateFlow<UiState<DashboardUiModel>> = combine(
        allExpensesFlow,
        allShoppingFlow,
        allBudgetsFlow,
        filterFlow
    ) { allExpenses, allShopping, allBudgets, filters ->
        val ymKey = filters.month.yearMonthKey
        val monthExpenses = allExpenses
            .filter { it.jalaliYearMonth == ymKey }
            .sortedWith(
                compareByDescending<Expense> { it.jalaliDay }
                    .thenByDescending { it.expenseTimestampMillis }
                    .thenByDescending { it.effectiveCreatedAtMillis }
            )

        val query = filters.query.trim()
        val filteredExpenses = monthExpenses.filter { exp ->
            val matchesQuery = query.isEmpty() ||
                exp.title.contains(query, ignoreCase = true) ||
                (exp.note?.contains(query, ignoreCase = true) == true) ||
                exp.categoryEnum.persianTitle.contains(query, ignoreCase = true)
            val matchesCat = filters.category == null || exp.categoryEnum == filters.category
            val matchesReceipt = !filters.receiptOnly || !exp.receiptFileName.isNullOrBlank()
            matchesQuery && matchesCat && matchesReceipt
        }

        val totalMonthSpent = monthExpenses.sumOf { it.amount }
        val allTimeSpent = allExpenses.sumOf { it.amount }
        val receiptCount = monthExpenses.count { !it.receiptFileName.isNullOrBlank() }
        val budgetLimit = allBudgets.firstOrNull { it.jalaliYearMonth == ymKey }?.limitAmount

        val categoryTotals = monthExpenses
            .groupBy { it.categoryEnum }
            .map { (cat, items) -> cat to items.sumOf { it.amount } }
            .sortedByDescending { it.second }

        val trendMonths = JalaliCalendar.recentMonths(count = 6, endYearMonth = ymKey)
        val totalsByMonth = allExpenses.groupBy { it.jalaliYearMonth }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        val sixMonthTrend = trendMonths.map { m ->
            m to (totalsByMonth[m.yearMonthKey] ?: 0L)
        }

        val monthsWithData = buildSet {
            allExpenses.forEach { add(it.jalaliYearMonth) }
            allShopping.forEach { add(it.jalaliYearMonth) }
        }

        val monthShoppingItems = allShopping
            .filter { it.jalaliYearMonth == ymKey }
            .sortedWith(
                compareBy<ShoppingItem> { it.bought }
                    .thenByDescending { it.effectiveCreatedAtMillis }
            )
        val boughtCount = monthShoppingItems.count { it.bought }
        val unboughtCount = monthShoppingItems.size - boughtCount
        val estimatedTotal = monthShoppingItems.sumOf { it.estimatedPrice }

        UiState.Success(
            DashboardUiModel(
                selectedMonth = filters.month,
                activeTab = filters.activeTab,
                monthExpenses = monthExpenses,
                filteredExpenses = filteredExpenses,
                totalMonthSpent = totalMonthSpent,
                allTimeSpent = allTimeSpent,
                budgetLimit = budgetLimit,
                receiptCount = receiptCount,
                categoryTotals = categoryTotals,
                sixMonthTrend = sixMonthTrend,
                monthsWithData = monthsWithData,
                monthShoppingItems = monthShoppingItems,
                shoppingBoughtCount = boughtCount,
                shoppingEstimatedTotal = estimatedTotal,
                shoppingUnboughtCount = unboughtCount,
                searchQuery = filters.query,
                selectedCategory = filters.category,
                receiptOnlyFilter = filters.receiptOnly
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    fun setTab(tab: MainTab) {
        _activeTab.value = tab
    }

    fun previousMonth() {
        _selectedMonth.value = _selectedMonth.value.previousMonth()
    }

    fun nextMonth() {
        _selectedMonth.value = _selectedMonth.value.nextMonth()
    }

    fun selectMonth(year: Int, month: Int) {
        _selectedMonth.value = JalaliDate(year, month.coerceIn(1, 12), 1)
    }

    fun selectCurrentMonth() {
        _selectedMonth.value = JalaliCalendar.today().copy(day = 1)
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleCategoryFilter(category: ExpenseCategory?) {
        _selectedCategory.value = if (_selectedCategory.value == category) null else category
    }

    fun toggleReceiptOnlyFilter() {
        _receiptOnlyFilter.value = !_receiptOnlyFilter.value
    }

    fun clearFilters() {
        _searchQuery.value = ""
        _selectedCategory.value = null
        _receiptOnlyFilter.value = false
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themePreferences.setThemeMode(mode)
        }
    }

    fun saveExpense(
        context: Context,
        editingExpense: Expense?,
        title: String,
        note: String?,
        amount: Long,
        category: ExpenseCategory,
        jalaliDate: JalaliDate,
        pendingReceiptUri: Uri?,
        keepExistingReceipt: Boolean,
        linkedShoppingItem: ShoppingItem? = null,
        onSuccess: () -> Unit
    ) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            var newlySavedFile: String? = null
            val appContext = context.applicationContext
            try {
                val finalReceiptFileName: String? = when {
                    pendingReceiptUri != null -> {
                        newlySavedFile = ReceiptImageHelper.saveCompressedReceipt(appContext, pendingReceiptUri)
                        if (newlySavedFile == null) {
                            _feedbackMessage.value = "ذخیره تصویر رسید ناموفق بود؛ لطفاً دوباره امتحان کنید."
                            return@launch
                        }
                        newlySavedFile
                    }
                    keepExistingReceipt -> editingExpense?.receiptFileName
                    else -> null
                }

                val timestampMillis = JalaliCalendar.toEpochMillis(
                    jalaliDate.year,
                    jalaliDate.month,
                    jalaliDate.day
                )

                localRepository.saveExpense(
                    existingId = editingExpense?.id,
                    title = title,
                    note = note,
                    amount = amount,
                    category = category,
                    jalaliYearMonth = jalaliDate.yearMonthKey,
                    jalaliDay = jalaliDate.day,
                    expenseTimestampMillis = timestampMillis,
                    receiptFileName = finalReceiptFileName
                )

                if (linkedShoppingItem != null && !linkedShoppingItem.bought) {
                    localRepository.setShoppingItemBought(linkedShoppingItem, bought = true)
                }

                val oldFile = editingExpense?.receiptFileName
                if (!oldFile.isNullOrBlank() && oldFile != finalReceiptFileName) {
                    ReceiptImageHelper.deleteReceiptFile(appContext, oldFile)
                }

                _selectedMonth.value = jalaliDate.copy(day = 1)
                _feedbackMessage.value = when {
                    linkedShoppingItem != null -> "«${linkedShoppingItem.name}» تیک خورد و در مخارج ثبت شد"
                    editingExpense == null -> "هزینه با موفقیت ثبت شد"
                    else -> "تغییرات هزینه ذخیره شد"
                }
                onSuccess()
                triggerBackgroundSyncIfSignedIn()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (newlySavedFile != null) {
                    ReceiptImageHelper.deleteReceiptFile(appContext, newlySavedFile)
                }
                _feedbackMessage.value = e.localizedMessage ?: "خطا در ذخیره هزینه"
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun deleteExpense(context: Context, expense: Expense, onSuccess: () -> Unit) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            try {
                localRepository.deleteExpense(expense.id)
                ReceiptImageHelper.deleteReceiptFile(context.applicationContext, expense.receiptFileName)
                cloudSyncRepository.deleteExpenseFromCloudIfSignedIn(expense.id)
                _feedbackMessage.value = "هزینه حذف شد"
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedbackMessage.value = e.localizedMessage ?: "خطا در حذف هزینه"
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun clearMonthExpenses(context: Context, onSuccess: () -> Unit) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            try {
                val ymKey = _selectedMonth.value.yearMonthKey
                val monthExpenses = localRepository.getExpensesByMonthOnce(ymKey)
                val appContext = context.applicationContext
                monthExpenses.forEach { entity ->
                    ReceiptImageHelper.deleteReceiptFile(appContext, entity.receiptFileName)
                }
                localRepository.deleteExpensesForMonth(ymKey)
                cloudSyncRepository.deleteMonthExpensesFromCloudIfSignedIn(monthExpenses.map { it.id })
                _feedbackMessage.value = "تمام مخارج این ماه پاک‌سازی شد"
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedbackMessage.value = e.localizedMessage ?: "خطا در پاک‌سازی مخارج ماه"
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun saveMonthlyBudget(jalaliYearMonth: String, limitAmount: Long, onSuccess: () -> Unit) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            try {
                localRepository.setMonthlyBudget(jalaliYearMonth, limitAmount)
                _feedbackMessage.value = if (limitAmount == 0L) "بودجه ماهانه حذف شد" else "بودجه ماهانه ذخیره شد"
                onSuccess()
                triggerBackgroundSyncIfSignedIn()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedbackMessage.value = e.localizedMessage ?: "خطا در ذخیره بودجه"
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun addShoppingItem(name: String, estimatedPrice: Long, onAdded: () -> Unit = {}) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            _feedbackMessage.value = "لطفاً نام کالا را وارد کنید."
            return
        }
        viewModelScope.launch {
            try {
                localRepository.addShoppingItem(
                    jalaliYearMonth = _selectedMonth.value.yearMonthKey,
                    name = cleanName,
                    estimatedPrice = estimatedPrice
                )
                onAdded()
                triggerBackgroundSyncIfSignedIn()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedbackMessage.value = e.localizedMessage ?: "خطا در افزودن کالا"
            }
        }
    }

    fun toggleShoppingItem(item: ShoppingItem) {
        viewModelScope.launch {
            try {
                localRepository.setShoppingItemBought(item, !item.bought)
                triggerBackgroundSyncIfSignedIn()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedbackMessage.value = e.localizedMessage ?: "خطا در تغییر وضعیت کالا"
            }
        }
    }

    fun deleteShoppingItem(item: ShoppingItem) {
        viewModelScope.launch {
            try {
                localRepository.deleteShoppingItem(item.id)
                cloudSyncRepository.deleteShoppingItemFromCloudIfSignedIn(item.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedbackMessage.value = e.localizedMessage ?: "خطا در حذف کالا"
            }
        }
    }

    fun copyUnboughtToNextMonth() {
        viewModelScope.launch {
            try {
                val current = _selectedMonth.value
                val next = current.nextMonth()
                val copiedCount = localRepository.copyUnboughtToMonth(
                    sourceYearMonth = current.yearMonthKey,
                    targetYearMonth = next.yearMonthKey
                )
                if (copiedCount == 0) {
                    _feedbackMessage.value = "همه اقلام این ماه خریداری شده‌اند."
                } else {
                    _selectedMonth.value = next
                    _feedbackMessage.value =
                        "${JalaliCalendar.toPersianDigits(copiedCount.toString())} قلم خریداری‌نشده به ${next.formattedMonthYear()} منتقل شد"
                    triggerBackgroundSyncIfSignedIn()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _feedbackMessage.value = e.localizedMessage ?: "خطا در انتقال اقلام لیست خرید"
            }
        }
    }

    fun exportMonthCsv(context: Context) {
        val currentState = dashboardState.value as? UiState.Success ?: return
        val data = currentState.data
        if (data.monthExpenses.isEmpty()) {
            _feedbackMessage.value = "در ${data.selectedMonth.formattedMonthYear()} هزینه‌ای برای خروجی اکسل ثبت نشده است."
            return
        }
        viewModelScope.launch {
            val result = CsvExportHelper.exportAndShareMonthExpenses(
                context = context,
                monthLabel = data.selectedMonth.formattedMonthYear(),
                yearMonthKey = data.selectedMonth.yearMonthKey,
                expenses = data.monthExpenses
            )
            result.onFailure {
                _feedbackMessage.value = "خطا در ساخت فایل اکسل (CSV)"
            }
        }
    }

    fun syncNow(silent: Boolean = false) {
        if (_isSyncing.value || auth.currentUser == null) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val result = cloudSyncRepository.syncWithLocal(localRepository)
                result.fold(
                    onSuccess = { summary ->
                        themePreferences.setLastSyncMillis(System.currentTimeMillis())
                        if (!silent) {
                            val totalChanges = summary.pushedExpenses + summary.pushedShoppingItems +
                                summary.pushedBudgets + summary.pulledExpenses +
                                summary.pulledShoppingItems + summary.pulledBudgets
                            _feedbackMessage.value = if (totalChanges == 0) {
                                "اطلاعات گوشی و فضای ابری کاملاً به‌روز هستند"
                            } else {
                                "همگام‌سازی ابری با موفقیت انجام شد"
                            }
                        }
                    },
                    onFailure = { err ->
                        if (!silent) {
                            _feedbackMessage.value = err.localizedMessage ?: "خطا در همگام‌سازی ابری"
                        }
                    }
                )
            } finally {
                _isSyncing.value = false
            }
        }
    }

    private fun triggerBackgroundSyncIfSignedIn() {
        if (auth.currentUser != null) {
            syncNow(silent = true)
        }
    }

    private companion object {
        const val TAG = "ExpenseVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
