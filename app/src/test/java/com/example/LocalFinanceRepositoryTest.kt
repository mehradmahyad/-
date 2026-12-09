package com.example

import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.LocalFinanceRepository
import com.example.data.MonthlyBudget
import com.example.data.ShoppingItem
import com.example.data.local.BudgetDao
import com.example.data.local.ExpenseDao
import com.example.data.local.LocalBudgetEntity
import com.example.data.local.LocalExpenseEntity
import com.example.data.local.LocalShoppingItemEntity
import com.example.data.local.ShoppingItemDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalFinanceRepositoryTest {

    private class FakeExpenseDao : ExpenseDao {
        private val state = MutableStateFlow<Map<String, LocalExpenseEntity>>(emptyMap())

        override fun observeAllExpenses(): Flow<List<LocalExpenseEntity>> =
            state.map { map ->
                map.values.sortedWith(
                    compareByDescending<LocalExpenseEntity> { it.jalaliYearMonth }
                        .thenByDescending { it.jalaliDay }
                        .thenByDescending { it.expenseTimestampMillis }
                )
            }

        override suspend fun getAllExpensesOnce(): List<LocalExpenseEntity> = state.value.values.toList()

        override suspend fun getExpensesByMonthOnce(yearMonth: String): List<LocalExpenseEntity> =
            state.value.values.filter { it.jalaliYearMonth == yearMonth }

        override suspend fun upsertExpense(entity: LocalExpenseEntity) {
            state.value = state.value + (entity.id to entity)
        }

        override suspend fun upsertExpenses(entities: List<LocalExpenseEntity>) {
            val next = state.value.toMutableMap()
            entities.forEach { next[it.id] = it }
            state.value = next
        }

        override suspend fun deleteExpenseById(id: String) {
            state.value = state.value - id
        }

        override suspend fun deleteExpensesByMonth(yearMonth: String) {
            state.value = state.value.filterValues { it.jalaliYearMonth != yearMonth }
        }
    }

    private class FakeShoppingItemDao : ShoppingItemDao {
        private val state = MutableStateFlow<Map<String, LocalShoppingItemEntity>>(emptyMap())

        override fun observeAllShoppingItems(): Flow<List<LocalShoppingItemEntity>> =
            state.map { map ->
                map.values.sortedWith(
                    compareBy<LocalShoppingItemEntity> { it.bought }
                        .thenByDescending { it.createdAtMillis }
                )
            }

        override suspend fun getAllShoppingItemsOnce(): List<LocalShoppingItemEntity> =
            state.value.values.toList()

        override suspend fun getUnboughtForMonthOnce(yearMonth: String): List<LocalShoppingItemEntity> =
            state.value.values.filter { it.jalaliYearMonth == yearMonth && !it.bought }

        override suspend fun upsertItem(entity: LocalShoppingItemEntity) {
            state.value = state.value + (entity.id to entity)
        }

        override suspend fun upsertItems(entities: List<LocalShoppingItemEntity>) {
            val next = state.value.toMutableMap()
            entities.forEach { next[it.id] = it }
            state.value = next
        }

        override suspend fun deleteItemById(id: String) {
            state.value = state.value - id
        }
    }

    private class FakeBudgetDao : BudgetDao {
        private val state = MutableStateFlow<Map<String, LocalBudgetEntity>>(emptyMap())

        override fun observeAllBudgets(): Flow<List<LocalBudgetEntity>> =
            state.map { it.values.toList() }

        override suspend fun getAllBudgetsOnce(): List<LocalBudgetEntity> = state.value.values.toList()

        override suspend fun getBudgetForMonthOnce(yearMonth: String): LocalBudgetEntity? =
            state.value[yearMonth]

        override suspend fun upsertBudget(entity: LocalBudgetEntity) {
            state.value = state.value + (entity.jalaliYearMonth to entity)
        }

        override suspend fun upsertBudgets(entities: List<LocalBudgetEntity>) {
            val next = state.value.toMutableMap()
            entities.forEach { next[it.jalaliYearMonth] = it }
            state.value = next
        }
    }

    @Test
    fun `offline expenses, budgets, shopping list, and cloud merge work reliably`() = runBlocking {
        val repo = LocalFinanceRepository(FakeExpenseDao(), FakeShoppingItemDao(), FakeBudgetDao())

        val expId = repo.saveExpense(
            existingId = null,
            title = "خرید نان و لبنیات",
            note = "سوپرمارکت محله",
            amount = 185_000L,
            category = ExpenseCategory.GROCERY,
            jalaliYearMonth = "1405-09",
            jalaliDay = 18,
            expenseTimestampMillis = 1765200000000L,
            receiptFileName = "rcpt_test.jpg"
        )
        repo.setMonthlyBudget("1405-09", 10_000_000L)

        val shopId1 = repo.addShoppingItem("1405-09", "روغن خوراکی", 320_000L)
        val shopId2 = repo.addShoppingItem("1405-09", "برنج", 950_000L)

        val expenses = repo.allExpensesFlow.first()
        assertEquals(1, expenses.size)
        assertEquals(expId, expenses[0].id)
        assertEquals(185_000L, expenses[0].amount)

        val budgets = repo.allBudgetsFlow.first()
        assertEquals(10_000_000L, budgets.first { it.jalaliYearMonth == "1405-09" }.limitAmount)

        val shopping = repo.allShoppingItemsFlow.first()
        assertEquals(2, shopping.size)
        val item1 = shopping.first { it.id == shopId1 }
        repo.setShoppingItemBought(item1, bought = true)

        val copiedCount = repo.copyUnboughtToMonth("1405-09", "1405-10")
        assertEquals(1, copiedCount)

        val nextMonthItems = repo.allShoppingItemsFlow.first().filter { it.jalaliYearMonth == "1405-10" }
        assertEquals(1, nextMonthItems.size)
        assertEquals("برنج", nextMonthItems[0].name)
        assertTrue(shopId2.isNotBlank())

        // Cloud merge brings newer cloud budget and new cloud expense without dropping local receiptFileName
        repo.mergeCloudSnapshot(
            cloudExpenses = listOf(
                Expense(
                    id = expId,
                    title = "خرید نان و لبنیات",
                    note = "آپدیت ابری",
                    amount = 190_000L,
                    category = ExpenseCategory.GROCERY.name,
                    jalaliYearMonth = "1405-09",
                    jalaliDay = 18,
                    expenseTimestampMillis = 1765200000000L,
                    receiptFileName = null,
                    localUpdatedAtMillis = System.currentTimeMillis() + 60_000L
                ),
                Expense(
                    id = "exp_cloud_only",
                    title = "قبض اینترنت",
                    amount = 250_000L,
                    category = ExpenseCategory.HOME_BILLS.name,
                    jalaliYearMonth = "1405-09",
                    jalaliDay = 19,
                    expenseTimestampMillis = 1765286400000L,
                    localUpdatedAtMillis = System.currentTimeMillis()
                )
            ),
            cloudShoppingItems = listOf(
                ShoppingItem(
                    id = "shp_cloud_only",
                    jalaliYearMonth = "1405-09",
                    name = "چای",
                    estimatedPrice = 200_000L,
                    bought = false,
                    localUpdatedAtMillis = System.currentTimeMillis()
                )
            ),
            cloudBudgets = listOf(
                MonthlyBudget(
                    id = "1405-09",
                    jalaliYearMonth = "1405-09",
                    limitAmount = 12_000_000L,
                    localUpdatedAtMillis = System.currentTimeMillis() + 60_000L
                )
            )
        )

        val mergedExpenses = repo.allExpensesFlow.first()
        assertEquals(2, mergedExpenses.size)
        val mergedLocal = mergedExpenses.first { it.id == expId }
        assertEquals(190_000L, mergedLocal.amount)
        assertEquals("rcpt_test.jpg", mergedLocal.receiptFileName)
        assertEquals(12_000_000L, repo.allBudgetsFlow.first().first().limitAmount)

        repo.deleteExpensesForMonth("1405-09")
        assertEquals(0, repo.allExpensesFlow.first().size)
    }
}
