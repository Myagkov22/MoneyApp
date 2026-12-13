package com.myagkov.monetka.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myagkov.monetka.data.Money
import com.myagkov.monetka.data.Period
import com.myagkov.monetka.data.Store
import com.myagkov.monetka.data.Transaction
import com.myagkov.monetka.data.TxType
import com.myagkov.monetka.data.account
import com.myagkov.monetka.data.category
import com.myagkov.monetka.data.dayTitle
import com.myagkov.monetka.data.mainAmount

@Composable
fun TransactionsScreen(
    period: Period,
    onPeriod: (Period) -> Unit,
    onEdit: (EditorRequest) -> Unit,
) {
    val d = Store.data
    val txs = d.transactions
        .filter { period.contains(it.date) }
        .sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.created })
    val groups = txs.groupBy { it.date }

    LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp)) {
        item { PeriodBar(period, onPeriod) }
        if (txs.isEmpty()) {
            item {
                Text(
                    "За этот период операций нет.\nНажмите «+», чтобы добавить.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                )
            }
        }
        groups.forEach { (date, list) ->
            val net = list.sumOf {
                when (it.type) {
                    TxType.INCOME -> d.mainAmount(it)
                    TxType.EXPENSE -> -d.mainAmount(it)
                    TxType.TRANSFER -> 0L
                }
            }
            item(key = "h$date") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp, bottom = 4.dp, start = 4.dp, end = 4.dp),
                ) {
                    Text(
                        dayTitle(date),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        Money.format(net, d.mainCurrency, showPlus = true),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(list, key = { it.id }) { t -> TxRow(t) { onEdit(EditorRequest(tx = t)) } }
        }
    }
}

@Composable
private fun TxRow(t: Transaction, onClick: () -> Unit) {
    val d = Store.data
    val acc = d.account(t.accountId)
    val currency = acc?.currency ?: d.mainCurrency
    val title: String
    val subtitle: String
    val emoji: String
    val color: Long
    if (t.type == TxType.TRANSFER) {
        val to = d.account(t.toAccountId)
        title = "Перевод"
        subtitle = "${acc?.name ?: "?"} → ${to?.name ?: "?"}"
        emoji = "🔁"
        color = 0xFF90A4AE
    } else {
        val c = d.category(t.categoryId)
        title = c?.name ?: "Без категории"
        subtitle = acc?.name ?: ""
        emoji = c?.emoji ?: "❔"
        color = c?.color ?: 0xFF90A4AE
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Bubble(emoji, color, 42.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = if (t.note.isNotBlank()) "$subtitle · ${t.note}" else subtitle
            Text(
                sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val signed = when (t.type) {
            TxType.EXPENSE -> -t.amount
            else -> t.amount
        }
        Text(
            Money.format(signed, currency, showPlus = t.type == TxType.INCOME),
            color = typeColor(t.type),
            fontWeight = FontWeight.SemiBold,
        )
    }
}
