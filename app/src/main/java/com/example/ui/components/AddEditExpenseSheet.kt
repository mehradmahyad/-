package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.ShoppingItem
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.ReceiptImageHelper

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditExpenseSheet(
    editingExpense: Expense?,
    prefillShoppingItem: ShoppingItem? = null,
    defaultMonth: JalaliDate,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        note: String?,
        amount: Long,
        category: ExpenseCategory,
        jalaliDate: JalaliDate,
        pendingReceiptUri: Uri?,
        keepExistingReceipt: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialDate = remember(editingExpense, defaultMonth) {
        if (editingExpense != null) {
            JalaliCalendar.parseYearMonth(editingExpense.jalaliYearMonth)
                .copy(day = editingExpense.jalaliDay)
        } else {
            val today = JalaliCalendar.today()
            if (today.yearMonthKey == defaultMonth.yearMonthKey) today
            else defaultMonth.copy(day = 1)
        }
    }

    var title by remember {
        mutableStateOf(editingExpense?.title ?: prefillShoppingItem?.name ?: "")
    }
    var note by remember {
        mutableStateOf(
            editingExpense?.note ?: if (prefillShoppingItem != null) "از لیست خرید ماه" else ""
        )
    }
    var amountText by remember {
        mutableStateOf(
            editingExpense?.amount?.toString()
                ?: prefillShoppingItem?.estimatedPrice?.takeIf { it > 0L }?.toString()
                ?: ""
        )
    }
    var selectedCategory by remember {
        mutableStateOf(editingExpense?.categoryEnum ?: ExpenseCategory.GROCERY)
    }
    var selectedDay by remember { mutableIntStateOf(initialDate.day) }

    var pendingReceiptUri by remember { mutableStateOf<Uri?>(null) }
    var keepExistingReceipt by remember {
        mutableStateOf(!editingExpense?.receiptFileName.isNullOrBlank())
    }
    var validationError by remember { mutableStateOf<String?>(null) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    val existingReceiptFile = remember(editingExpense?.receiptFileName, keepExistingReceipt) {
        if (keepExistingReceipt) {
            ReceiptImageHelper.getReceiptFile(context, editingExpense?.receiptFileName)
        } else null
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingReceiptUri = uri
            keepExistingReceipt = false
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && tempCameraUri != null) {
            pendingReceiptUri = tempCameraUri
            keepExistingReceipt = false
        }
    }

    val maxDaysInMonth = remember(initialDate.year, initialDate.month) {
        JalaliCalendar.daysInMonth(initialDate.year, initialDate.month)
    }

    val parsedAmount = remember(amountText) {
        JalaliCalendar.toEnglishDigits(amountText)
            .filter { it.isDigit() }
            .toLongOrNull() ?: 0L
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingExpense == null) "ثبت هزینه جدید" else "ویرایش هزینه",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_expense_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "بستن"
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Amount Input
            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    val clean = JalaliCalendar.toEnglishDigits(input).filter { it.isDigit() }
                    if (clean.length <= 10) {
                        amountText = clean
                        validationError = null
                    }
                },
                label = { Text("مبلغ (تومان)") },
                placeholder = { Text("مثلاً: 250000") },
                suffix = { Text("تومان", style = MaterialTheme.typography.labelMedium) },
                supportingText = if (parsedAmount > 0L) {
                    {
                        Text(
                            text = JalaliCalendar.formatToman(parsedAmount),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_amount_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Quick amount add chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val quickAdditions = listOf(
                    50_000L to "+۵۰ هزار",
                    100_000L to "+۱۰۰ هزار",
                    500_000L to "+۵۰۰ هزار",
                    1_000_000L to "+۱ میلیون"
                )
                quickAdditions.forEach { (delta, label) ->
                    AssistChip(
                        onClick = {
                            val next = (parsedAmount + delta).coerceAtMost(9_999_999_999L)
                            amountText = next.toString()
                            validationError = null
                        },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // What is it for (Title)
            OutlinedTextField(
                value = title,
                onValueChange = {
                    if (it.length <= 120) {
                        title = it
                        validationError = null
                    }
                },
                label = { Text("بابت چی بوده؟ (عنوان هزینه)") },
                placeholder = { Text("مثلاً: خرید میوه و نان، کرایه تاکسی، قبض برق...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_title_input")
            )

            // Quick suggestions for the selected category
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                selectedCategory.suggestionExamples.forEach { example ->
                    AssistChip(
                        onClick = {
                            title = example
                            validationError = null
                        },
                        label = { Text(example, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Category Selection
            Text(
                text = "دسته‌بندی",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExpenseCategory.entries.forEach { category ->
                    val selected = category == selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = category },
                        label = { Text(category.persianTitle) },
                        leadingIcon = {
                            Icon(
                                imageVector = category.icon,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else category.color
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = category.color.copy(alpha = 0.18f)
                        ),
                        modifier = Modifier.testTag("category_chip_${category.name}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Jalali Day Picker within the month
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "تاریخ: ${initialDate.copy(day = selectedDay).formattedFull()}",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (selectedDay > 1) selectedDay -= 1
                        },
                        enabled = selectedDay > 1,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("prev_day_button")
                    ) {
                        Text("روز قبل", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            if (selectedDay < maxDaysInMonth) selectedDay += 1
                        },
                        enabled = selectedDay < maxDaysInMonth,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("next_day_button")
                    ) {
                        Text("روز بعد", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Optional Extra Note
            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 500) note = it },
                label = { Text("توضیحات بیشتر (دلخواه)") },
                placeholder = { Text("مثلاً: از فروشگاه افق کوروش، پرداخت با کارت...") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_note_input")
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Optional Receipt Image Section
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تصویر رسید (دلخواه)",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        if (pendingReceiptUri != null || existingReceiptFile != null || keepExistingReceipt) {
                            IconButton(
                                onClick = {
                                    pendingReceiptUri = null
                                    keepExistingReceipt = false
                                },
                                modifier = Modifier.testTag("remove_receipt_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "حذف رسید",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val previewModel: Any? = pendingReceiptUri ?: existingReceiptFile
                    if (previewModel != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(12.dp)
                                )
                        ) {
                            AsyncImage(
                                model = previewModel,
                                contentDescription = "تصویر رسید انتخاب شده",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .clickable {
                                        pendingReceiptUri = null
                                        keepExistingReceipt = false
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "حذف تصویر",
                                    modifier = Modifier
                                        .padding(6.dp)
                                        .size(16.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    } else if (keepExistingReceipt && !editingExpense?.receiptFileName.isNullOrBlank()) {
                        Text(
                            text = "رسید این هزینه در دستگاه دیگری ذخیره شده است. می‌توانید تصویر جدیدی جایگزین کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pick_receipt_gallery_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("از گالری", style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = {
                                val (uri, _) = ReceiptImageHelper.createCameraCaptureUri(context)
                                tempCameraUri = uri
                                takePictureLauncher.launch(uri)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("take_receipt_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("دوربین", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (validationError != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = validationError ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = {
                    when {
                        parsedAmount <= 0L -> {
                            validationError = "لطفاً مبلغ معتبری بیشتر از صفر وارد کنید."
                        }
                        title.trim().isEmpty() -> {
                            validationError = "لطفاً بنویسید این هزینه بابت چی بوده است."
                        }
                        else -> {
                            onSave(
                                title.trim(),
                                note.trim().takeIf { it.isNotEmpty() },
                                parsedAmount,
                                selectedCategory,
                                initialDate.copy(day = selectedDay),
                                pendingReceiptUri,
                                keepExistingReceipt
                            )
                        }
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_expense_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("در حال ذخیره...")
                } else {
                    Text(
                        text = if (editingExpense == null) "ثبت هزینه" else "ذخیره تغییرات",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
