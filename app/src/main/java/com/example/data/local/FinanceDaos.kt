package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY jalaliYearMonth DESC, jalaliDay DESC, expenseTimestampMillis DESC")
    fun observeAllExpenses(): Flow<List<LocalExpenseEntity>>

    @Query("SELECT * FROM expenses")
    suspend fun getAllExpensesOnce(): List<LocalExpenseEntity>

    @Query("SELECT * FROM expenses WHERE jalaliYearMonth = :yearMonth")
    suspend fun getExpensesByMonthOnce(yearMonth: String): List<LocalExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(entity: LocalExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpenses(entities: List<LocalExpenseEntity>)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: String)

    @Query("DELETE FROM expenses WHERE jalaliYearMonth = :yearMonth")
    suspend fun deleteExpensesByMonth(yearMonth: String)
}

@Dao
interface ShoppingItemDao {
    @Query("SELECT * FROM shopping_items ORDER BY bought ASC, createdAtMillis DESC")
    fun observeAllShoppingItems(): Flow<List<LocalShoppingItemEntity>>

    @Query("SELECT * FROM shopping_items")
    suspend fun getAllShoppingItemsOnce(): List<LocalShoppingItemEntity>

    @Query("SELECT * FROM shopping_items WHERE jalaliYearMonth = :yearMonth AND bought = 0")
    suspend fun getUnboughtForMonthOnce(yearMonth: String): List<LocalShoppingItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(entity: LocalShoppingItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(entities: List<LocalShoppingItemEntity>)

    @Query("DELETE FROM shopping_items WHERE id = :id")
    suspend fun deleteItemById(id: String)
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets")
    fun observeAllBudgets(): Flow<List<LocalBudgetEntity>>

    @Query("SELECT * FROM budgets")
    suspend fun getAllBudgetsOnce(): List<LocalBudgetEntity>

    @Query("SELECT * FROM budgets WHERE jalaliYearMonth = :yearMonth LIMIT 1")
    suspend fun getBudgetForMonthOnce(yearMonth: String): LocalBudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(entity: LocalBudgetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudgets(entities: List<LocalBudgetEntity>)
}
