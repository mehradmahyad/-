package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.util.JalaliCalendar

@Composable
fun BudgetDialog(
    monthLabel: String,
    currentLimit: Long?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var budgetText by remember {
        mutableStateOf(if (currentLimit != null && currentLimit > 0L) currentLimit.toString() else "")
    }
    val parsed = remember(budgetText) {
        JalaliCalendar.toEnglishDigits(budgetText)
            .filter { it.isDigit() }
            .toLongOrNull() ?: 0L
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("بودجه $monthLabel")
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "سقف هزینه دلخواه برای این ماه را وارد کنید (یا ۰ برای حذف سقف):",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { input ->
                        val clean = JalaliCalendar.toEnglishDigits(input).filter { it.isDigit() }
                        if (clean.length <= 11) {
                            budgetText = clean
                        }
                    },
                    label = { Text("سقف بودجه (تومان)") },
                    suffix = { Text("تومان") },
                    supportingText = if (parsed > 0L) {
                        {
                            Text(
                                text = JalaliCalendar.formatToman(parsed),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_amount_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        10_000_000L to "۱۰ میلیون",
                        20_000_000L to "۲۰ میلیون",
                        35_000_000L to "۳۵ میلیون",
                        50_000_000L to "۵۰ میلیون"
                    ).forEach { (preset, label) ->
                        AssistChip(
                            onClick = { budgetText = preset.toString() },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(parsed) },
                enabled = !isSaving,
                modifier = Modifier.testTag("save_budget_button")
            ) {
                Text("ذخیره")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}
