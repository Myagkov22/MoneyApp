package com.myagkov.monetka.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.myagkov.monetka.data.Money
import com.myagkov.monetka.data.Period
import com.myagkov.monetka.data.PeriodKind
import com.myagkov.monetka.data.Store
import com.myagkov.monetka.data.TxType
import com.myagkov.monetka.data.mainAmount
import java.time.LocalDate

private const val TOTAL_KEY = 0L

@Composable
fun BudgetScreen() {
    val d = Store.data
    var period by remember { mutableStateOf(Period(PeriodKind.MONTH, LocalDate.now())) }
    var editKey by remember { mutableStateOf<Long?>(null) }

    val spent = d.transactions
        .filter { it.type == TxType.EXPENSE && period.contains(it.date) }
        .groupBy { it.categoryId }
        .mapValues { (_, l) -> l.sumOf { d.mainAmount(it) } }
    val totalSpent = spent.values.sum()
    val cats = d.categories.filter { it.type == TxType.EXPENSE }

    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { PeriodBar(period, { period = it }, kinds = listOf(PeriodKind.MONTH)) }
        item {
            BudgetCard("🎯", 0xFF2E7D5B, "Общий бюджет на месяц", totalSpent, d.budgets[TOTAL_KEY], d.mainCurrency) {
                editKey = TOTAL_KEY
            }
        }
        item {
            Text(
                "По категориям",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
            )
        }
        items(cats, key = { it.id }) { c ->
            BudgetCard(c.emoji, c.color, c.name, spent[c.id] ?: 0L, d.budgets[c.id], d.mainCurrency) {
                editKey = c.id
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    editKey?.let { key ->
        val title = if (key == TOTAL_KEY) "Общий бюджет" else cats.firstOrNull { it.id == key }?.name ?: ""
        var text by remember(key) { mutableStateOf(d.budgets[key]?.let { Money.plain(it) } ?: "") }
        AlertDialog(
            onDismissRequest = { editKey = null },
            title = { Text("Лимит: $title") },
            text = {
                OutlinedTextField(
                    text,
                    { s -> text = s.filter { it.isDigit() || it == '.' || it == ',' } },
                    label = { Text("Сумма в месяц, ${d.mainCurrency}") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    Store.setBudget(key, Money.parse(text))
                    editKey = null
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = {
                    Store.setBudget(key, null)
                    editKey = null
                }) { Text("Убрать лимит") }
            },
        )
    }
}

@Composable
private fun BudgetCard(
    emoji: String,
    color: Long,
    title: String,
    spent: Long,
    limit: Long?,
    currency: String,
    onClick: () -> Unit,
) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Bubble(emoji, color, 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.bodyLarge)
                    if (limit != null) {
                        val left = limit - spent
                        Text(
                            if (left >= 0) "Осталось " + Money.format(left, currency)
                            else "Перерасход " + Money.format(-left, currency),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (left >= 0) MaterialTheme.colorScheme.onSurfaceVariant else ExpenseColor,
                        )
                    } else {
                        Text(
                            "Лимит не задан",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(Money.format(spent, currency), fontWeight = FontWeight.SemiBold)
                    if (limit != null) {
                        Text("из " + Money.format(limit, currency), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (limit != null && limit > 0) {
                val p = (spent.toFloat() / limit).coerceIn(0f, 1f)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { p },
                    color = if (spent > limit) ExpenseColor else if (p > 0.85f) androidx.compose.ui.graphics.Color(0xFFF5A623) else IncomeColor,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
