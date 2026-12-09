package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.ShoppingItem
import com.example.data.UiState
import com.example.ui.DashboardUiModel
import com.example.ui.MainTab
import com.example.ui.components.DashboardHeader
import com.example.ui.components.ExpenseItemCard
import com.example.ui.components.shoppingListSection
import com.example.util.JalaliCalendar

@Composable
fun HomeScreen(
    uiState: UiState<DashboardUiModel>,
    isSignedIn: Boolean,
    isSyncing: Boolean,
    onExportCsv: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenMonthPicker: () -> Unit,
    onEditBudgetClick: () -> Unit,
    onSelectTab: (MainTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleCategoryFilter: (ExpenseCategory?) -> Unit,
    onToggleReceiptFilter: () -> Unit,
    onClearFilters: () -> Unit,
    onExpenseClick: (Expense) -> Unit,
    onViewReceiptClick: (Expense) -> Unit,
    onClearMonthExpenses: () -> Unit,
    onAddShoppingItem: (name: String, estimatedPrice: Long) -> Unit,
    onToggleShoppingItem: (ShoppingItem) -> Unit,
    onConvertShoppingToExpense: (ShoppingItem) -> Unit,
    onDeleteShoppingItem: (ShoppingItem) -> Unit,
    onCopyUnboughtToNextMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showConfirmClearMonth by remember { mutableStateOf(false) }

    when (uiState) {
        is UiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }

        is UiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(
                        text = uiState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }

        is UiState.Success -> {
            val data = uiState.data

            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                ) {
                    DashboardHeader(
                        data = data,
                        isSignedIn = isSignedIn,
                        isSyncing = isSyncing,
                        onExportCsv = onExportCsv,
                        onOpenStats = onOpenStats,
                        onOpenSettings = onOpenSettings,
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                        onOpenMonthPicker = onOpenMonthPicker,
                        onEditBudget = onEditBudgetClick,
                        onSelectTab = onSelectTab
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 14.dp,
                            bottom = 104.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (data.activeTab) {
                            MainTab.EXPENSES -> {
                                if (data.monthExpenses.isNotEmpty() || data.searchQuery.isNotEmpty() ||
                                    data.selectedCategory != null || data.receiptOnlyFilter
                                ) {
                                    item(key = "expense_filters") {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = data.searchQuery,
                                                onValueChange = onSearchQueryChange,
                                                placeholder = {
                                                    Text(
                                                        "جست‌وجو در خرج‌ها (مثلاً: نان، تاکسی، دارو...)",
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Search,
                                                        contentDescription = "جست‌وجو"
                                                    )
                                                },
                                                trailingIcon = {
                                                    if (data.searchQuery.isNotEmpty()) {
                                                        IconButton(onClick = { onSearchQueryChange("") }) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Close,
                                                                contentDescription = "پاک کردن جست‌وجو"
                                                            )
                                                        }
                                                    }
                                                },
                                                singleLine = true,
                                                shape = RoundedCornerShape(16.dp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("search_expenses_input")
                                            )

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                FilterChip(
                                                    selected = data.receiptOnlyFilter,
                                                    onClick = onToggleReceiptFilter,
                                                    label = { Text("فقط دارای رسید") },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("filter_receipt_only_chip")
                                                )

                                                ExpenseCategory.entries.forEach { category ->
                                                    val selected = data.selectedCategory == category
                                                    FilterChip(
                                                        selected = selected,
                                                        onClick = { onToggleCategoryFilter(category) },
                                                        label = { Text(category.persianTitle) },
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = category.icon,
                                                                contentDescription = null,
                                                                tint = category.color,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        },
                                                        modifier = Modifier.testTag("filter_cat_${category.name}")
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (data.monthExpenses.isEmpty()) {
                                    item(key = "expenses_empty") {
                                        EmptyMonthCard()
                                    }
                                } else if (data.filteredExpenses.isEmpty()) {
                                    item(key = "expenses_no_match") {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(24.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    text = "موردی با این فیلتر پیدا نشد",
                                                    style = MaterialTheme.typography.titleMedium
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                TextButton(onClick = onClearFilters) {
                                                    Text("نمایش همه هزینه‌های ماه")
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    item(key = "expenses_header_row") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 2.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "تراکنش‌های ${data.selectedMonth.monthName} (${JalaliCalendar.toPersianDigits(data.filteredExpenses.size.toString())})",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )

                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (data.selectedCategory != null || data.receiptOnlyFilter || data.searchQuery.isNotEmpty()) {
                                                    TextButton(onClick = onClearFilters) {
                                                        Text("حذف فیلترها", style = MaterialTheme.typography.labelMedium)
                                                    }
                                                } else {
                                                    TextButton(
                                                        onClick = { showConfirmClearMonth = true },
                                                        colors = ButtonDefaults.textButtonColors(
                                                            contentColor = MaterialTheme.colorScheme.error
                                                        ),
                                                        modifier = Modifier.testTag("clear_month_expenses_button")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.DeleteSweep,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("پاک‌سازی ماه", style = MaterialTheme.typography.labelMedium)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    items(
                                        items = data.filteredExpenses,
                                        key = { it.id }
                                    ) { expense ->
                                        ExpenseItemCard(
                                            expense = expense,
                                            onClick = { onExpenseClick(expense) },
                                            onViewReceiptClick = { onViewReceiptClick(expense) }
                                        )
                                    }
                                }
                            }

                            MainTab.SHOPPING -> {
                                shoppingListSection(
                                    data = data,
                                    onAddShoppingItem = onAddShoppingItem,
                                    onToggleShoppingItem = onToggleShoppingItem,
                                    onConvertToExpense = onConvertShoppingToExpense,
                                    onDeleteShoppingItem = onDeleteShoppingItem,
                                    onCopyUnboughtToNextMonth = onCopyUnboughtToNextMonth
                                )
                            }
                        }
                    }
                }
            }

            if (showConfirmClearMonth) {
                AlertDialog(
                    onDismissRequest = { showConfirmClearMonth = false },
                    title = { Text("پاک‌سازی مخارج ${data.selectedMonth.formattedMonthYear()}") },
                    text = {
                        Text(
                            "آیا مطمئن هستید که می‌خواهید تمام ${JalaliCalendar.toPersianDigits(data.monthExpenses.size.toString())} هزینه ثبت‌شده در این ماه به همراه تصاویر رسیدشان را حذف کنید؟"
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showConfirmClearMonth = false
                                onClearMonthExpenses()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.testTag("confirm_clear_month_button")
                        ) {
                            Text("بله، همه حذف شوند")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showConfirmClearMonth = false }) {
                            Text("انصراف")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun EmptyMonthCard() {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_expenses_1796829377238),
                contentDescription = stringResource(id = R.string.empty_expenses_title),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(id = R.string.empty_expenses_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(id = R.string.empty_expenses_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
