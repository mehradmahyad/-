package com.example.data

import com.example.data.local.AppDatabase
import com.example.data.local.BudgetDao
import com.example.data.local.ExpenseDao
import com.example.data.local.LocalBudgetEntity
import com.example.data.local.LocalExpenseEntity
import com.example.data.local.LocalShoppingItemEntity
import com.example.data.local.ShoppingItemDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class LocalFinanceRepository(
    private val expenseDao: ExpenseDao,
    private val shoppingItemDao: ShoppingItemDao,
    private val budgetDao: BudgetDao
) {
    constructor(db: AppDatabase) : this(
        expenseDao = db.expenseDao(),
        shoppingItemDao = db.shoppingItemDao(),
        budgetDao = db.budgetDao()
    )

    val allExpensesFlow: Flow<List<Expense>> =
        expenseDao.observeAllExpenses().map { list -> list.map { it.toDomain() } }

    val allShoppingItemsFlow: Flow<List<ShoppingItem>> =
        shoppingItemDao.observeAllShoppingItems().map { list -> list.map { it.toDomain() } }

    val allBudgetsFlow: Flow<List<MonthlyBudget>> =
        budgetDao.observeAllBudgets().map { list -> list.map { it.toDomain() } }

    suspend fun getAllExpensesOnce(): List<LocalExpenseEntity> = expenseDao.getAllExpensesOnce()

    suspend fun getExpensesByMonthOnce(yearMonth: String): List<LocalExpenseEntity> =
        expenseDao.getExpensesByMonthOnce(yearMonth)

    suspend fun getAllShoppingItemsOnce(): List<LocalShoppingItemEntity> =
        shoppingItemDao.getAllShoppingItemsOnce()

    suspend fun getAllBudgetsOnce(): List<LocalBudgetEntity> = budgetDao.getAllBudgetsOnce()

    suspend fun saveExpense(
        existingId: String?,
        title: String,
        note: String?,
        amount: Long,
        category: ExpenseCategory,
        jalaliYearMonth: String,
        jalaliDay: Int,
        expenseTimestampMillis: Long,
        receiptFileName: String?
    ): String {
        val cleanTitle = title.trim().take(120)
        require(cleanTitle.isNotEmpty()) { "لطفاً عنوان هزینه را وارد کنید." }
        require(amount in 1L..10_000_000_000L) { "مبلغ باید بیشتر از صفر باشد." }
        require(jalaliYearMonth.matches(Regex("^[0-9]{4}-[0-9]{2}$"))) { "فرمت ماه نامعتبر است." }
        require(jalaliDay in 1..31) { "روز ماه نامعتبر است." }
        require(expenseTimestampMillis > 0L) { "زمان ثبت نامعتبر است." }

        val cleanNote = note?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
        val cleanReceipt = receiptFileName?.trim()?.take(128)?.takeIf { it.isNotEmpty() }

        val now = System.currentTimeMillis()
        val id = existingId?.takeIf { it.isNotBlank() } ?: generateDocId("exp")
        val existingCreated = existingId?.let { idToFind ->
            expenseDao.getAllExpensesOnce().firstOrNull { it.id == idToFind }?.createdAtMillis
        } ?: now

        expenseDao.upsertExpense(
            LocalExpenseEntity(
                id = id,
                title = cleanTitle,
                note = cleanNote,
                amount = amount,
                category = category.name,
                jalaliYearMonth = jalaliYearMonth,
                jalaliDay = jalaliDay,
                expenseTimestampMillis = expenseTimestampMillis,
                receiptFileName = cleanReceipt,
                createdAtMillis = existingCreated,
                updatedAtMillis = now
            )
        )
        return id
    }

    suspend fun deleteExpense(id: String) {
        expenseDao.deleteExpenseById(id)
    }

    suspend fun deleteExpensesForMonth(yearMonth: String) {
        expenseDao.deleteExpensesByMonth(yearMonth)
    }

    suspend fun setMonthlyBudget(jalaliYearMonth: String, limitAmount: Long) {
        require(jalaliYearMonth.matches(Regex("^[0-9]{4}-[0-9]{2}$"))) { "فرمت ماه نامعتبر است." }
        require(limitAmount in 0L..100_000_000_000L) { "مبلغ بودجه نامعتبر است." }
        val now = System.currentTimeMillis()
        val existing = budgetDao.getBudgetForMonthOnce(jalaliYearMonth)
        budgetDao.upsertBudget(
            LocalBudgetEntity(
                jalaliYearMonth = jalaliYearMonth,
                limitAmount = limitAmount,
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun addShoppingItem(
        jalaliYearMonth: String,
        name: String,
        estimatedPrice: Long
    ): String {
        val cleanName = name.trim().take(120)
        require(cleanName.isNotEmpty()) { "لطفاً نام کالا را وارد کنید." }
        require(estimatedPrice in 0L..10_000_000_000L) { "مبلغ برآوردی نامعتبر است." }
        require(jalaliYearMonth.matches(Regex("^[0-9]{4}-[0-9]{2}$"))) { "فرمت ماه نامعتبر است." }
        val now = System.currentTimeMillis()
        val id = generateDocId("shp")
        shoppingItemDao.upsertItem(
            LocalShoppingItemEntity(
                id = id,
                jalaliYearMonth = jalaliYearMonth,
                name = cleanName,
                estimatedPrice = estimatedPrice,
                bought = false,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        return id
    }

    suspend fun setShoppingItemBought(item: ShoppingItem, bought: Boolean) {
        val now = System.currentTimeMillis()
        shoppingItemDao.upsertItem(
            LocalShoppingItemEntity(
                id = item.id,
                jalaliYearMonth = item.jalaliYearMonth,
                name = item.name,
                estimatedPrice = item.estimatedPrice,
                bought = bought,
                createdAtMillis = item.effectiveCreatedAtMillis.takeIf { it > 0L } ?: now,
                updatedAtMillis = now
            )
        )
    }

    suspend fun deleteShoppingItem(id: String) {
        shoppingItemDao.deleteItemById(id)
    }

    suspend fun copyUnboughtToMonth(sourceYearMonth: String, targetYearMonth: String): Int {
        val unbought = shoppingItemDao.getUnboughtForMonthOnce(sourceYearMonth)
        if (unbought.isEmpty()) return 0
        val now = System.currentTimeMillis()
        val copied = unbought.map { item ->
            LocalShoppingItemEntity(
                id = generateDocId("shp"),
                jalaliYearMonth = targetYearMonth,
                name = item.name,
                estimatedPrice = item.estimatedPrice,
                bought = false,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        }
        shoppingItemDao.upsertItems(copied)
        return copied.size
    }

    suspend fun mergeCloudSnapshot(
        cloudExpenses: List<Expense>,
        cloudShoppingItems: List<ShoppingItem>,
        cloudBudgets: List<MonthlyBudget>
    ) {
        val localExpenses = expenseDao.getAllExpensesOnce().associateBy { it.id }
        val expensesToUpsert = mutableListOf<LocalExpenseEntity>()
        cloudExpenses.forEach { cloud ->
            val local = localExpenses[cloud.id]
            val cloudUpdated = cloud.effectiveUpdatedAtMillis
            if (local == null || cloudUpdated > local.updatedAtMillis) {
                expensesToUpsert.add(
                    LocalExpenseEntity(
                        id = cloud.id,
                        title = cloud.title,
                        note = cloud.note,
                        amount = cloud.amount,
                        category = cloud.category,
                        jalaliYearMonth = cloud.jalaliYearMonth,
                        jalaliDay = cloud.jalaliDay,
                        expenseTimestampMillis = cloud.expenseTimestampMillis,
                        // Preserve local receipt file name if present locally when cloud doesn't have one
                        receiptFileName = cloud.receiptFileName ?: local?.receiptFileName,
                        createdAtMillis = cloud.effectiveCreatedAtMillis.takeIf { it > 0L }
                            ?: local?.createdAtMillis
                            ?: System.currentTimeMillis(),
                        updatedAtMillis = cloudUpdated.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                )
            }
        }
        if (expensesToUpsert.isNotEmpty()) {
            expenseDao.upsertExpenses(expensesToUpsert)
        }

        val localShopping = shoppingItemDao.getAllShoppingItemsOnce().associateBy { it.id }
        val shoppingToUpsert = mutableListOf<LocalShoppingItemEntity>()
        cloudShoppingItems.forEach { cloud ->
            val local = localShopping[cloud.id]
            val cloudUpdated = cloud.effectiveUpdatedAtMillis
            if (local == null || cloudUpdated > local.updatedAtMillis) {
                shoppingToUpsert.add(LocalShoppingItemEntity.fromDomain(cloud))
            }
        }
        if (shoppingToUpsert.isNotEmpty()) {
            shoppingItemDao.upsertItems(shoppingToUpsert)
        }

        val localBudgets = budgetDao.getAllBudgetsOnce().associateBy { it.jalaliYearMonth }
        val budgetsToUpsert = mutableListOf<LocalBudgetEntity>()
        cloudBudgets.forEach { cloud ->
            val ym = cloud.jalaliYearMonth.ifBlank { cloud.id }
            val local = localBudgets[ym]
            val cloudUpdated = cloud.effectiveUpdatedAtMillis
            if (ym.matches(Regex("^[0-9]{4}-[0-9]{2}$")) &&
                (local == null || cloudUpdated > local.updatedAtMillis)
            ) {
                budgetsToUpsert.add(
                    LocalBudgetEntity(
                        jalaliYearMonth = ym,
                        limitAmount = cloud.limitAmount,
                        createdAtMillis = cloud.effectiveCreatedAtMillis.takeIf { it > 0L }
                            ?: local?.createdAtMillis
                            ?: System.currentTimeMillis(),
                        updatedAtMillis = cloudUpdated.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                )
            }
        }
        if (budgetsToUpsert.isNotEmpty()) {
            budgetDao.upsertBudgets(budgetsToUpsert)
        }
    }

    private fun generateDocId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(20)}"
}
