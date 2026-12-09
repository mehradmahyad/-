package com.example.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.Expense
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object CsvExportHelper {
    private const val EXPORTS_DIR = "exports"

    suspend fun exportAndShareMonthExpenses(
        context: Context,
        monthLabel: String,
        yearMonthKey: String,
        expenses: List<Expense>
    ): Result<Int> {
        return try {
            val file = withContext(Dispatchers.IO) {
                val exportsDir = File(context.cacheDir, EXPORTS_DIR).apply { mkdirs() }
                val targetFile = File(exportsDir, "hesabdar_${yearMonthKey}.csv")
                val builder = StringBuilder()
                // UTF-8 BOM for proper Persian rendering in Excel
                builder.append('\uFEFF')
                builder.append("تاریخ شمسی,بابت چه چیزی,دسته‌بندی,توضیحات,مبلغ (تومان),وضعیت رسید\n")
                expenses.forEach { expense ->
                    val dateStr = JalaliCalendar.parseYearMonth(expense.jalaliYearMonth)
                        .copy(day = expense.jalaliDay)
                        .formattedFull()
                    val receiptStatus = if (!expense.receiptFileName.isNullOrBlank()) "دارد" else "ندارد"
                    builder.append(escapeCsvCell(dateStr)).append(',')
                    builder.append(escapeCsvCell(expense.title)).append(',')
                    builder.append(escapeCsvCell(expense.categoryEnum.persianTitle)).append(',')
                    builder.append(escapeCsvCell(expense.note.orEmpty())).append(',')
                    builder.append(expense.amount).append(',')
                    builder.append(escapeCsvCell(receiptStatus)).append('\n')
                }
                targetFile.writeText(builder.toString(), Charsets.UTF_8)
                targetFile
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "گزارش مخارج $monthLabel")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "خروجی اکسل مخارج $monthLabel").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(expenses.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun escapeCsvCell(raw: String): String {
        val sanitized = if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@')) {
            "'$raw"
        } else {
            raw
        }
        val escaped = sanitized.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
