package com.myagkov.monetka.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import com.myagkov.monetka.data.Account
import com.myagkov.monetka.data.AccountType
import com.myagkov.monetka.data.Defaults
import com.myagkov.monetka.data.Money
import com.myagkov.monetka.data.Store
import com.myagkov.monetka.data.TxType
import com.myagkov.monetka.data.balance
import com.myagkov.monetka.data.toMain
import com.myagkov.monetka.data.totalBalance

@Composable
fun AccountsScreen(onTransfer: (EditorRequest) -> Unit) {
    val d = Store.data
    var editing by remember { mutableStateOf<Account?>(null) }
    var creating by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Всего на счетах", style = MaterialTheme.typography.labelLarge)
                    Text(
                        Money.format(d.totalBalance(), d.mainCurrency),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { creating = true }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Text(" Счёт")
                        }
                        FilledTonalButton(onClick = { onTransfer(EditorRequest(type = TxType.TRANSFER)) }) {
                            Text("🔁 Перевод")
                        }
                    }
                }
            }
        }
        AccountType.entries.forEach { type ->
            val list = d.accounts.filter { it.type == type }
            if (list.isNotEmpty()) {
                item(key = "t${type.name}") {
                    val sum = list.sumOf { d.toMain(d.balance(it), it.currency) }
                    Row(Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)) {
                        Text(type.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text(Money.format(sum, d.mainCurrency), style = MaterialTheme.typography.titleSmall)
                    }
                }
                items(list, key = { it.id }) { a -> AccountCard(a) { editing = a } }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (creating) {
        AccountEditor(null) { creating = false }
    }
    editing?.let { acc -> AccountEditor(acc) { editing = null } }
}

@Composable
private fun AccountCard(a: Account, onClick: () -> Unit) {
    val d = Store.data
    val bal = d.balance(a)
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Bubble(a.type.emoji, a.color, 42.dp)
                Column(Modifier.weight(1f)) {
                    Text(a.name, style = MaterialTheme.typography.bodyLarge)
                    Text(a.currency, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    Money.format(bal, a.currency),
                    fontWeight = FontWeight.SemiBold,
                    color = if (bal < 0) ExpenseColor else MaterialTheme.colorScheme.onSurface,
                )
            }
            if (a.type == AccountType.SAVINGS && a.goal > 0) {
                val p = (bal.toFloat() / a.goal).coerceIn(0f, 1f)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                Text(
                    "${(p * 100).toInt()}% от цели ${Money.format(a.goal, a.currency)}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountEditor(acc: Account?, onClose: () -> Unit) {
    val d = Store.data
    var name by remember { mutableStateOf(acc?.name ?: "") }
    var type by remember { mutableStateOf(acc?.type ?: AccountType.CARD) }
    var currency by remember { mutableStateOf(acc?.currency ?: d.mainCurrency) }
    // Пользователь вводит текущий баланс; начальный остаток пересчитывается
    val currentBalance = acc?.let { d.balance(it) } ?: 0L
    var balanceText by remember { mutableStateOf(Money.plain(currentBalance)) }
    var goalText by remember { mutableStateOf(acc?.goal?.takeIf { it > 0 }?.let { Money.plain(it) } ?: "") }
    var color by remember { mutableStateOf(acc?.color ?: Defaults.palette[5]) }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (acc == null) "Новый счёт" else "Счёт") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccountType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text("${t.emoji} ${t.title}") })
                    }
                }
                CurrencyPicker("Валюта", currency, { currency = it }, Modifier.fillMaxWidth())
                OutlinedTextField(
                    balanceText,
                    { s -> balanceText = s.filter { it.isDigit() || it == '.' || it == ',' || it == '-' } },
                    label = { Text("Текущий баланс") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                if (type == AccountType.SAVINGS) {
                    OutlinedTextField(
                        goalText,
                        { s -> goalText = s.filter { it.isDigit() || it == '.' || it == ',' } },
                        label = { Text("Цель накопления") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
                Text("Цвет", style = MaterialTheme.typography.labelLarge)
                ColorPalette(color) { color = it }
                if (acc != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text("Удалить счёт", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val newBalance = Money.parse(balanceText) ?: 0L
                    val delta = currentBalance - (acc?.initial ?: 0L) // движение по операциям
                    Store.upsertAccount(
                        Account(
                            id = acc?.id ?: Store.newId(),
                            name = name.trim().ifEmpty { type.title },
                            type = type,
                            currency = currency,
                            initial = newBalance - delta,
                            color = color,
                            goal = if (type == AccountType.SAVINGS) Money.parse(goalText) ?: 0L else 0L,
                        )
                    )
                    onClose()
                },
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Отмена") } },
    )

    if (confirmDelete && acc != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить «${acc.name}»?") },
            text = { Text("Все операции этого счёта тоже будут удалены. Отменить это нельзя.") },
            confirmButton = {
                TextButton(onClick = {
                    Store.deleteAccount(acc.id)
                    confirmDelete = false
                    onClose()
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } },
        )
    }
}
