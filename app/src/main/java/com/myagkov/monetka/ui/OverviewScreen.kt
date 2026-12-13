package com.myagkov.monetka.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myagkov.monetka.data.Money
import com.myagkov.monetka.data.Period
import com.myagkov.monetka.data.Store
import com.myagkov.monetka.data.TxType
import com.myagkov.monetka.data.mainAmount
import com.myagkov.monetka.data.sumIn
import com.myagkov.monetka.data.totalBalance

@Composable
fun OverviewScreen(
    period: Period,
    onPeriod: (Period) -> Unit,
    onAdd: (EditorRequest) -> Unit,
) {
    val d = Store.data
    var type by rememberSaveable { mutableStateOf(TxType.EXPENSE) }

    val txs = d.transactions.filter { it.type == type && period.contains(it.date) }
    val byCat: Map<Long?, Long> = txs.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { d.mainAmount(it) } }
    val cats = d.categories.filter { it.type == type }
    val total = byCat.values.sum()
    val known = cats.sumOf { byCat[it.id] ?: 0L }
    val other = total - known
    val slices = cats.mapNotNull { c -> byCat[c.id]?.takeIf { it > 0 }?.let { Color(c.color) to it } } +
        (if (other > 0) listOf(Color.Gray to other) else emptyList())

    val income = d.sumIn(period, TxType.INCOME)
    val expense = d.sumIn(period, TxType.EXPENSE)

    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Баланс всех счетов", style = MaterialTheme.typography.labelLarge)
                    Text(
                        Money.format(d.totalBalance(), d.mainCurrency),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("↑ " + Money.format(income, d.mainCurrency), color = IncomeColor)
                        Text("↓ " + Money.format(expense, d.mainCurrency), color = ExpenseColor)
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = type == TxType.EXPENSE, onClick = { type = TxType.EXPENSE }, label = { Text("Расходы") })
                FilterChip(selected = type == TxType.INCOME, onClick = { type = TxType.INCOME }, label = { Text("Доходы") })
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            PeriodBar(period, onPeriod)
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            DonutChart(
                slices = slices,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (type == TxType.EXPENSE) "Расходы" else "Доходы", style = MaterialTheme.typography.labelLarge)
                    Text(
                        Money.format(total, d.mainCurrency),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = typeColor(type),
                    )
                    if (txs.isNotEmpty()) {
                        Text("${txs.size} опер.", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        items(cats, key = { it.id }) { c ->
            val sum = byCat[c.id] ?: 0L
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onAdd(EditorRequest(type = type, categoryId = c.id)) },
            ) {
                Text(
                    c.name,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.size(4.dp))
                Bubble(c.emoji, c.color, 54.dp)
                Spacer(Modifier.size(4.dp))
                Text(
                    if (sum > 0) Money.format(sum, d.mainCurrency) else "0",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (sum > 0) typeColor(type) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                "Нажмите на категорию, чтобы добавить операцию",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 72.dp),
            )
        }
    }
}
