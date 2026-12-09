package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.Expense
import com.example.data.MonthlyBudget
import com.example.data.ShoppingItem

@Entity(tableName = "expenses")
data class LocalExpenseEntity(
    @PrimaryKey val id: String,
    val title: String,
    val note: String?,
    val amount: Long,
    val category: String,
    val jalaliYearMonth: String,
    val jalaliDay: Int,
    val expenseTimestampMillis: Long,
    val receiptFileName: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): Expense = Expense(
        id = id,
        title = title,
        note = note,
        amount = amount,
        category = category,
        jalaliYearMonth = jalaliYearMonth,
        jalaliDay = jalaliDay,
        expenseTimestampMillis = expenseTimestampMillis,
        receiptFileName = receiptFileName,
        localCreatedAtMillis = createdAtMillis,
        localUpdatedAtMillis = updatedAtMillis
    )

    companion object {
        fun fromDomain(expense: Expense): LocalExpenseEntity = LocalExpenseEntity(
            id = expense.id,
            title = expense.title,
            note = expense.note,
            amount = expense.amount,
            category = expense.category,
            jalaliYearMonth = expense.jalaliYearMonth,
            jalaliDay = expense.jalaliDay,
            expenseTimestampMillis = expense.expenseTimestampMillis,
            receiptFileName = expense.receiptFileName,
            createdAtMillis = expense.effectiveCreatedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
            updatedAtMillis = expense.effectiveUpdatedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "shopping_items")
data class LocalShoppingItemEntity(
    @PrimaryKey val id: String,
    val jalaliYearMonth: String,
    val name: String,
    val estimatedPrice: Long,
    val bought: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): ShoppingItem = ShoppingItem(
        id = id,
        jalaliYearMonth = jalaliYearMonth,
        name = name,
        estimatedPrice = estimatedPrice,
        bought = bought,
        localCreatedAtMillis = createdAtMillis,
        localUpdatedAtMillis = updatedAtMillis
    )

    companion object {
        fun fromDomain(item: ShoppingItem): LocalShoppingItemEntity = LocalShoppingItemEntity(
            id = item.id,
            jalaliYearMonth = item.jalaliYearMonth,
            name = item.name,
            estimatedPrice = item.estimatedPrice,
            bought = item.bought,
            createdAtMillis = item.effectiveCreatedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
            updatedAtMillis = item.effectiveUpdatedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "budgets")
data class LocalBudgetEntity(
    @PrimaryKey val jalaliYearMonth: String,
    val limitAmount: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): MonthlyBudget = MonthlyBudget(
        id = jalaliYearMonth,
        jalaliYearMonth = jalaliYearMonth,
        limitAmount = limitAmount,
        localCreatedAtMillis = createdAtMillis,
        localUpdatedAtMillis = updatedAtMillis
    )

    companion object {
        fun fromDomain(budget: MonthlyBudget): LocalBudgetEntity = LocalBudgetEntity(
            jalaliYearMonth = budget.jalaliYearMonth,
            limitAmount = budget.limitAmount,
            createdAtMillis = budget.effectiveCreatedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
            updatedAtMillis = budget.effectiveUpdatedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
    }
}
