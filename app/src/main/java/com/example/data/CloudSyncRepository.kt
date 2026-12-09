package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class SyncSummary(
    val pushedExpenses: Int,
    val pushedShoppingItems: Int,
    val pushedBudgets: Int,
    val pulledExpenses: Int,
    val pulledShoppingItems: Int,
    val pulledBudgets: Int
)

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireSignedInUid(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("برای همگام‌سازی ابری ابتدا باید با حساب گوگل وارد شوید.")
        }
        return uid
    }

    suspend fun syncWithLocal(localRepository: LocalFinanceRepository): Result<SyncSummary> {
        var currentPath = "users"
        return try {
            val uid = requireSignedInUid()
            val userDoc = db.collection("users").document(uid)

            // 1. Fetch cloud snapshots (one-time guarded fetch only when user triggers sync / is signed in)
            currentPath = "users/$uid/expenses"
            val cloudExpensesSnap = userDoc.collection("expenses").get().await()
            val cloudExpenses = cloudExpensesSnap.toObjects(
                Expense::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )

            currentPath = "users/$uid/shopping_items"
            val cloudShoppingSnap = userDoc.collection("shopping_items").get().await()
            val cloudShopping = cloudShoppingSnap.toObjects(
                ShoppingItem::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )

            currentPath = "users/$uid/budgets"
            val cloudBudgetsSnap = userDoc.collection("budgets").get().await()
            val cloudBudgets = cloudBudgetsSnap.toObjects(
                MonthlyBudget::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )

            // 2. Pull newer or missing cloud items into Room
            val localExpensesBefore = localRepository.getAllExpensesOnce().associateBy { it.id }
            val localShoppingBefore = localRepository.getAllShoppingItemsOnce().associateBy { it.id }
            val localBudgetsBefore = localRepository.getAllBudgetsOnce().associateBy { it.jalaliYearMonth }

            localRepository.mergeCloudSnapshot(
                cloudExpenses = cloudExpenses,
                cloudShoppingItems = cloudShopping,
                cloudBudgets = cloudBudgets
            )

            val pulledExpenses = cloudExpenses.count { c ->
                val l = localExpensesBefore[c.id]
                l == null || c.effectiveUpdatedAtMillis > l.updatedAtMillis
            }
            val pulledShopping = cloudShopping.count { c ->
                val l = localShoppingBefore[c.id]
                l == null || c.effectiveUpdatedAtMillis > l.updatedAtMillis
            }
            val pulledBudgets = cloudBudgets.count { c ->
                val ym = c.jalaliYearMonth.ifBlank { c.id }
                val l = localBudgetsBefore[ym]
                l == null || c.effectiveUpdatedAtMillis > l.updatedAtMillis
            }

            // 3. Push local items that are missing or newer than cloud
            val cloudExpenseMap = cloudExpenses.associateBy { it.id }
            var pushedExpenses = 0
            localRepository.getAllExpensesOnce().forEach { local ->
                val cloud = cloudExpenseMap[local.id]
                if (cloud == null || local.updatedAtMillis > cloud.effectiveUpdatedAtMillis) {
                    val docRef = userDoc.collection("expenses").document(local.id)
                    currentPath = docRef.path
                    if (cloud == null) {
                        val payload = mutableMapOf<String, Any>(
                            "userId" to uid,
                            "title" to local.title.trim().take(120),
                            "amount" to local.amount,
                            "category" to local.category,
                            "jalaliYearMonth" to local.jalaliYearMonth,
                            "jalaliDay" to local.jalaliDay,
                            "expenseTimestampMillis" to local.expenseTimestampMillis,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        local.note?.trim()?.take(500)?.takeIf { it.isNotEmpty() }?.let {
                            payload["note"] = it
                        }
                        local.receiptFileName?.trim()?.take(128)?.takeIf { it.isNotEmpty() }?.let {
                            payload["receiptFileName"] = it
                        }
                        docRef.set(payload).await()
                    } else {
                        val updates = mapOf<String, Any>(
                            "title" to local.title.trim().take(120),
                            "note" to (local.note?.trim()?.take(500)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                            "amount" to local.amount,
                            "category" to local.category,
                            "jalaliYearMonth" to local.jalaliYearMonth,
                            "jalaliDay" to local.jalaliDay,
                            "expenseTimestampMillis" to local.expenseTimestampMillis,
                            "receiptFileName" to (local.receiptFileName?.trim()?.take(128)?.takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        docRef.update(updates).await()
                    }
                    pushedExpenses++
                }
            }

            val cloudShoppingMap = cloudShopping.associateBy { it.id }
            var pushedShopping = 0
            localRepository.getAllShoppingItemsOnce().forEach { local ->
                val cloud = cloudShoppingMap[local.id]
                if (cloud == null || local.updatedAtMillis > cloud.effectiveUpdatedAtMillis) {
                    val docRef = userDoc.collection("shopping_items").document(local.id)
                    currentPath = docRef.path
                    if (cloud == null) {
                        docRef.set(
                            mapOf(
                                "userId" to uid,
                                "jalaliYearMonth" to local.jalaliYearMonth,
                                "name" to local.name.trim().take(120),
                                "estimatedPrice" to local.estimatedPrice,
                                "bought" to local.bought,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } else {
                        docRef.update(
                            mapOf(
                                "jalaliYearMonth" to local.jalaliYearMonth,
                                "name" to local.name.trim().take(120),
                                "estimatedPrice" to local.estimatedPrice,
                                "bought" to local.bought,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    pushedShopping++
                }
            }

            val cloudBudgetMap = cloudBudgets.associateBy { it.jalaliYearMonth.ifBlank { it.id } }
            var pushedBudgets = 0
            localRepository.getAllBudgetsOnce().forEach { local ->
                val cloud = cloudBudgetMap[local.jalaliYearMonth]
                if (cloud == null || local.updatedAtMillis > cloud.effectiveUpdatedAtMillis) {
                    val docRef = userDoc.collection("budgets").document(local.jalaliYearMonth)
                    currentPath = docRef.path
                    if (cloud == null) {
                        docRef.set(
                            mapOf(
                                "userId" to uid,
                                "jalaliYearMonth" to local.jalaliYearMonth,
                                "limitAmount" to local.limitAmount,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } else {
                        docRef.update(
                            mapOf(
                                "limitAmount" to local.limitAmount,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    pushedBudgets++
                }
            }

            Result.success(
                SyncSummary(
                    pushedExpenses = pushedExpenses,
                    pushedShoppingItems = pushedShopping,
                    pushedBudgets = pushedBudgets,
                    pulledExpenses = pulledExpenses,
                    pulledShoppingItems = pulledShopping,
                    pulledBudgets = pulledBudgets
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpenseFromCloudIfSignedIn(expenseId: String) {
        val uid = auth.currentUser?.uid ?: return
        val path = "users/$uid/expenses/$expenseId"
        try {
            db.collection("users").document(uid)
                .collection("expenses").document(expenseId)
                .delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    suspend fun deleteShoppingItemFromCloudIfSignedIn(itemId: String) {
        val uid = auth.currentUser?.uid ?: return
        val path = "users/$uid/shopping_items/$itemId"
        try {
            db.collection("users").document(uid)
                .collection("shopping_items").document(itemId)
                .delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    suspend fun deleteMonthExpensesFromCloudIfSignedIn(expenseIds: List<String>) {
        val uid = auth.currentUser?.uid ?: return
        expenseIds.forEach { expenseId ->
            deleteExpenseFromCloudIfSignedIn(expenseId)
        }
    }
}
