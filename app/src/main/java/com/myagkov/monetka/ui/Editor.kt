package com.myagkov.monetka.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.myagkov.monetka.data.Money
import com.myagkov.monetka.data.Store
import com.myagkov.monetka.data.Transaction
import com.myagkov.monetka.data.TxType
import com.myagkov.monetka.data.account
import com.myagkov.monetka.data.category
import com.myagkov.monetka.data.convert
import com.myagkov.monetka.data.evalExpr
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToLong

data class EditorRequest(
    val tx: Transaction? = null,
    val type: TxType = TxType.EXPENSE,
    val categoryId: Long? = null,
    val accountId: Long? = null,
)

/** Экран добавления/редактирования операции: категория, счёт, сумма с калькулятором. */
@Composable
fun TransactionEditor(req: EditorRequest, onClose: () -> Unit) {
    val d = Store.data
    val ctx = LocalContext.current
    val tx = req.tx

    var type by remember { mutableStateOf(tx?.type ?: req.type) }
    var categoryId by remember { mutableStateOf(tx?.categoryId ?: req.categoryId) }
    var accountId by remember {
        mutableStateOf(
            tx?.accountId ?: req.accountId
                ?: d.lastAccountId?.takeIf { id -> d.accounts.any { it.id == id } }
                ?: d.accounts.firstOrNull()?.id
        )
    }
    var toAccountId by remember { mutableStateOf(tx?.toAccountId ?: d.accounts.firstOrNull { it.id != accountId }?.id) }
    var expr by remember { mutableStateOf(tx?.let { Money.plain(it.amount) } ?: "") }
    var toAmountText by remember { mutableStateOf(tx?.toAmount?.let { Money.plain(it) } ?: "") }
    var date by remember { mutableStateOf(tx?.date ?: LocalDate.now()) }
    var note by remember { mutableStateOf(tx?.note ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    val account = d.account(accountId)
    val toAccount = d.account(toAccountId)
    val currency = account?.currency ?: d.mainCurrency
    val value = evalExpr(expr)
    val amount = value?.let { (it * 100).roundToLong() } ?: 0L
    val crossCurrency = type == TxType.TRANSFER && account != null && toAccount != null &&
        account.currency != toAccount.currency
    val autoTo = if (crossCurrency && account != null && toAccount != null)
        convert(amount, account.currency, toAccount.currency, d.rates) else amount

    fun press(k: String) {
        error = null
        val cur = expr.takeLastWhile { it != '+' && it != '-' }
        when (k) {
            "⌫" -> expr = expr.dropLast(1)
            "+", "-" -> expr = when {
                expr.isEmpty() -> expr
                expr.last() == '+' || expr.last() == '-' -> expr.dropLast(1) + k
                else -> expr + k
            }
            "." -> if (!cur.contains('.')) expr += if (cur.isEmpty()) "0." else "."
            "=" -> if (value != null && value > 0) expr = Money.plain(amount)
            else -> {
                val dot = cur.indexOf('.')
                val decimals = if (dot < 0) 0 else cur.length - dot - 1
                if (decimals < 2 && expr.length < 24) expr += k
            }
        }
    }

    fun save() {
        if (amount <= 0) {
            error = "Введите сумму"; return
        }
        val accId = accountId
        if (accId == null) {
            error = "Выберите счёт"; return
        }
        if (type != TxType.TRANSFER && categoryId == null) {
            error = "Выберите категорию"; return
        }
        if (type == TxType.TRANSFER && (toAccountId == null || toAccountId == accId)) {
            error = "Выберите другой счёт для перевода"; return
        }
        val toAmt = when {
            type != TxType.TRANSFER -> null
            crossCurrency -> Money.parse(toAmountText)?.takeIf { it > 0 } ?: autoTo
            else -> amount
        }
        Store.upsertTx(
            Transaction(
                id = tx?.id ?: Store.newId(),
                type = type,
                amount = amount,
                accountId = accId,
                categoryId = if (type == TxType.TRANSFER) null else categoryId,
                toAccountId = if (type == TxType.TRANSFER) toAccountId else null,
                toAmount = toAmt,
                date = date,
                note = note.trim(),
                created = tx?.created ?: System.currentTimeMillis(),
            )
        )
        onClose()
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Закрыть") }
                    Text(
                        if (tx == null) "Новая операция" else "Операция",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    if (tx != null) {
                        IconButton(onClick = { Store.deleteTx(tx.id); onClose() }) {
                            Icon(Icons.Default.Delete, contentDescription = "Удалить")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        TxType.EXPENSE to "Расход",
                        TxType.INCOME to "Доход",
                        TxType.TRANSFER to "Перевод",
                    ).forEach { (t, label) ->
                        FilterChip(
                            selected = type == t,
                            onClick = {
                                type = t
                                if (d.category(categoryId)?.type != t) categoryId = null
                                error = null
                            },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                if (type == TxType.TRANSFER) {
                    AccountPicker("Откуда", accountId, { accountId = it }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    AccountPicker("Куда", toAccountId, { toAccountId = it }, Modifier.fillMaxWidth())
                } else {
                    AccountPicker("Счёт", accountId, { accountId = it }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(d.categories.filter { it.type == type }, key = { it.id }) { c ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(68.dp)
                                    .clickable { categoryId = c.id; error = null },
                            ) {
                                Bubble(c.emoji, c.color, 46.dp, selected = c.id == categoryId)
                                Text(
                                    c.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Комментарий") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val today = LocalDate.now()
                    FilterChip(selected = date == today, onClick = { date = today }, label = { Text("Сегодня") })
                    FilterChip(
                        selected = date == today.minusDays(1),
                        onClick = { date = today.minusDays(1) },
                        label = { Text("Вчера") },
                    )
                    FilterChip(
                        selected = date != today && date != today.minusDays(1),
                        onClick = {
                            DatePickerDialog(
                                ctx,
                                { _, y, m, day -> date = LocalDate.of(y, m + 1, day) },
                                date.year, date.monthValue - 1, date.dayOfMonth,
                            ).show()
                        },
                        label = { Text("📅 " + date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))) },
                    )
                }

                Spacer(Modifier.weight(1f))

                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                    Text(
                        (if (expr.isEmpty()) "0" else expr.replace("-", " − ").replace("+", " + ")) +
                            " " + Money.symbol(currency),
                        fontSize = 38.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = typeColor(type),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if ((expr.contains('+') || expr.contains('-')) && value != null) {
                        Text("= " + Money.format(amount, currency), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (crossCurrency && toAccount != null) {
                    OutlinedTextField(
                        value = toAmountText,
                        onValueChange = { s -> toAmountText = s.filter { it.isDigit() || it == '.' || it == ',' } },
                        label = { Text("Зачислится на «${toAccount.name}», ${toAccount.currency}") },
                        placeholder = { Text(Money.plain(autoTo) + " (по курсу)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Keypad(onKey = { press(it) }, onDone = { save() })
            }
        }
    }
}
