package com.myagkov.monetka.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myagkov.monetka.data.Defaults
import com.myagkov.monetka.data.Money
import com.myagkov.monetka.data.Period
import com.myagkov.monetka.data.PeriodKind
import com.myagkov.monetka.data.Store
import com.myagkov.monetka.data.TxType
import com.myagkov.monetka.data.account
import com.myagkov.monetka.data.balance
import java.time.LocalDate

fun typeColor(type: TxType): Color = when (type) {
    TxType.EXPENSE -> ExpenseColor
    TxType.INCOME -> IncomeColor
    TxType.TRANSFER -> TransferColor
}

/** Цветной кружок с эмодзи — иконка категории или счёта. */
@Composable
fun Bubble(emoji: String, color: Long, size: Dp = 48.dp, selected: Boolean = false) {
    val c = Color(color)
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(c.copy(alpha = 0.28f))
            .then(if (selected) Modifier.border(3.dp, c, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(emoji, fontSize = (size.value * 0.45f).sp)
    }
}

/** Кольцевая диаграмма. */
@Composable
fun DonutChart(
    slices: List<Pair<Color, Long>>,
    modifier: Modifier = Modifier,
    center: @Composable () -> Unit,
) {
    val empty = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.13f
            val d = size.minDimension - stroke
            val topLeft = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            val arcSize = Size(d, d)
            val total = slices.sumOf { it.second }.toFloat()
            if (total <= 0f) {
                drawArc(empty, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            } else {
                var start = -90f
                val gap = if (slices.size > 1) 1.2f else 0f
                slices.forEach { (color, value) ->
                    val sweep = value / total * 360f
                    drawArc(
                        color, start + gap / 2f, (sweep - gap).coerceAtLeast(0.6f), false,
                        topLeft, arcSize, style = Stroke(stroke),
                    )
                    start += sweep
                }
            }
        }
        center()
    }
}

/** Переключатель периода: ← Декабрь 2026 →, по нажатию на название — выбор день/неделя/месяц/год. */
@Composable
fun PeriodBar(
    period: Period,
    onChange: (Period) -> Unit,
    kinds: List<PeriodKind> = PeriodKind.entries,
) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onChange(period.shift(-1)) }, enabled = period.kind != PeriodKind.ALL) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Назад")
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            TextButton(onClick = { if (kinds.size > 1) menu = true }) {
                Text(period.title(), style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                kinds.forEach { k ->
                    DropdownMenuItem(
                        text = { Text(k.title) },
                        onClick = {
                            onChange(Period(k, LocalDate.now()))
                            menu = false
                        },
                    )
                }
            }
        }
        IconButton(onClick = { onChange(period.shift(1)) }, enabled = period.kind != PeriodKind.ALL) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Вперёд")
        }
    }
}

@Composable
fun AccountPicker(
    label: String,
    selected: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val d = Store.data
    var open by remember { mutableStateOf(false) }
    val acc = d.account(selected)
    Box(modifier) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(
                "$label: " + (acc?.let { "${it.type.emoji} ${it.name}" } ?: "выбрать"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            d.accounts.forEach { a ->
                DropdownMenuItem(
                    text = { Text("${a.type.emoji} ${a.name} · ${Money.format(d.balance(a), a.currency)}") },
                    onClick = {
                        onSelect(a.id)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
fun CurrencyPicker(
    label: String,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text("$label: $selected ${Money.symbol(selected)}")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Money.currencies.forEach { c ->
                DropdownMenuItem(
                    text = { Text("$c  ${Money.symbol(c)}") },
                    onClick = {
                        onSelect(c)
                        open = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPalette(selected: Long, onSelect: (Long) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Defaults.palette.forEach { c ->
            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(c))
                    .then(
                        if (c == selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        else Modifier
                    )
                    .clickable { onSelect(c) },
            )
        }
    }
}

/** Цифровая клавиатура с + и − (как калькулятор). */
@Composable
fun Keypad(onKey: (String) -> Unit, onDone: () -> Unit) {
    val rows = listOf(
        listOf("7", "8", "9", "⌫"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "+"),
        listOf(".", "0", "=", "✓"),
    )
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { k ->
                    val done = k == "✓"
                    val bg = when {
                        done -> cs.primary
                        k.first().isDigit() || k == "." -> cs.surfaceVariant
                        else -> cs.secondaryContainer
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(bg)
                            .clickable { if (done) onDone() else onKey(k) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (k == "-") "−" else k,
                            fontSize = 22.sp,
                            color = if (done) cs.onPrimary else cs.onSurface,
                        )
                    }
                }
            }
        }
    }
}
