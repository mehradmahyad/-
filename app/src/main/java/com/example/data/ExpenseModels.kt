package com.example.data

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ExpenseCategory(
    val persianTitle: String,
    val emoji: String,
    val icon: ImageVector,
    val color: Color,
    val suggestionExamples: List<String>
) {
    GROCERY(
        persianTitle = "خوراکی و روزانه",
        emoji = "🛒",
        icon = Icons.Rounded.ShoppingCart,
        color = Color(0xFF10B981),
        suggestionExamples = listOf("خرید سوپرمارکت", "میوه و سبزی", "نان و لبنیات")
    ),
    FOOD(
        persianTitle = "رستوران و کافه",
        emoji = "☕",
        icon = Icons.Rounded.LocalCafe,
        color = Color(0xFFF59E0B),
        suggestionExamples = listOf("ناهار بیرون", "قهوه و کافه", "سفارش غذا")
    ),
    TRANSPORT(
        persianTitle = "حمل‌ونقل",
        emoji = "🚗",
        icon = Icons.Rounded.DirectionsCar,
        color = Color(0xFF3B82F6),
        suggestionExamples = listOf("کرایه تاکسی", "بنزین ماشین", "شارژ کارت مترو")
    ),
    HOME_BILLS(
        persianTitle = "قبوض و خانه",
        emoji = "🏠",
        icon = Icons.Rounded.Home,
        color = Color(0xFF8B5CF6),
        suggestionExamples = listOf("قبض برق و آب", "شارژ ساختمان", "بسته اینترنت")
    ),
    HEALTH(
        persianTitle = "درمان و دارو",
        emoji = "💊",
        icon = Icons.Rounded.FavoriteBorder,
        color = Color(0xFFF43F5E),
        suggestionExamples = listOf("خرید دارو", "ویزیت پزشک", "آزمایش")
    ),
    SHOPPING(
        persianTitle = "پوشاک و خرید",
        emoji = "🛍️",
        icon = Icons.Rounded.ShoppingBag,
        color = Color(0xFFEC4899),
        suggestionExamples = listOf("خرید لباس", "لوازم شخصی", "هدیه")
    ),
    ENTERTAINMENT(
        persianTitle = "تفریح و سفر",
        emoji = "🎭",
        icon = Icons.Rounded.TheaterComedy,
        color = Color(0xFF06B6D4),
        suggestionExamples = listOf("بلیط سینما", "تفریح آخر هفته", "اشتراک فیلم")
    ),
    EDUCATION(
        persianTitle = "آموزش و کتاب",
        emoji = "📚",
        icon = Icons.Rounded.School,
        color = Color(0xFF6366F1),
        suggestionExamples = listOf("خرید کتاب", "هزینه دوره", "لوازم‌التحریر")
    ),
    OTHER(
        persianTitle = "سایر هزینه‌ها",
        emoji = "📦",
        icon = Icons.Rounded.MoreHoriz,
        color = Color(0xFF94A3B8),
        suggestionExamples = listOf("هزینه متفرقه", "خدمات فنی", "تعمیرات")
    );

    companion object {
        fun fromRaw(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val note: String? = null,
    val amount: Long = 0L,
    val category: String = ExpenseCategory.OTHER.name,
    val jalaliYearMonth: String = "",
    val jalaliDay: Int = 1,
    val expenseTimestampMillis: Long = 0L,
    val receiptFileName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val localCreatedAtMillis: Long = 0L,
    val localUpdatedAtMillis: Long = 0L
) {
    val categoryEnum: ExpenseCategory
        get() = ExpenseCategory.fromRaw(category)

    val effectiveUpdatedAtMillis: Long
        get() = maxOf(updatedAt?.toDate()?.time ?: 0L, localUpdatedAtMillis)

    val effectiveCreatedAtMillis: Long
        get() = maxOf(createdAt?.toDate()?.time ?: 0L, localCreatedAtMillis)
}

@Keep
@IgnoreExtraProperties
data class ShoppingItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val jalaliYearMonth: String = "",
    val name: String = "",
    val estimatedPrice: Long = 0L,
    val bought: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val localCreatedAtMillis: Long = 0L,
    val localUpdatedAtMillis: Long = 0L
) {
    val effectiveUpdatedAtMillis: Long
        get() = maxOf(updatedAt?.toDate()?.time ?: 0L, localUpdatedAtMillis)

    val effectiveCreatedAtMillis: Long
        get() = maxOf(createdAt?.toDate()?.time ?: 0L, localCreatedAtMillis)
}

@Keep
@IgnoreExtraProperties
data class MonthlyBudget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val jalaliYearMonth: String = "",
    val limitAmount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val localCreatedAtMillis: Long = 0L,
    val localUpdatedAtMillis: Long = 0L
) {
    val effectiveUpdatedAtMillis: Long
        get() = maxOf(updatedAt?.toDate()?.time ?: 0L, localUpdatedAtMillis)

    val effectiveCreatedAtMillis: Long
        get() = maxOf(createdAt?.toDate()?.time ?: 0L, localCreatedAtMillis)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
