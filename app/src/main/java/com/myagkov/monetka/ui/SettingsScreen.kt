package com.myagkov.monetka.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.myagkov.monetka.data.AppData
import com.myagkov.monetka.data.Category
import com.myagkov.monetka.data.Defaults
import com.myagkov.monetka.data.JsonIO
import com.myagkov.monetka.data.Money
import com.myagkov.monetka.data.Rates
import com.myagkov.monetka.data.Store
import com.myagkov.monetka.data.TxType
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen() {
    val d = Store.data
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var editingCat by remember { mutableStateOf<Category?>(null) }
    var newCatType by remember { mutableStateOf<TxType?>(null) }
    var pendingImport by remember { mutableStateOf<AppData?>(null) }

    fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(Store.exportJson().toByteArray()) }
                toast("Резервная копия сохранена")
            } catch (e: Exception) {
                toast("Ошибка: ${e.message}")
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val text = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: ""
                pendingImport = JsonIO.fromJson(text)
            } catch (e: Exception) {
                toast("Файл не похож на копию Монетки")
            }
        }
    }

    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Настройки", style = MaterialTheme.typography.headlineSmall) }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Валюта", style = MaterialTheme.typography.titleMedium)
                    CurrencyPicker("Основная валюта", d.mainCurrency, { Store.setMainCurrency(it) }, Modifier.fillMaxWidth())
                    val updated = if (d.ratesUpdated > 0)
                        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(d.ratesUpdated))
                    else "не обновлялись (примерные курсы)"
                    Text("Курсы НБУ: $updated", style = MaterialTheme.typography.bodySmall)
                    val used = (d.accounts.map { it.currency } + d.mainCurrency).distinct().filter { it != d.mainCurrency }
                    used.forEach { c ->
                        val r = (d.rates[c] ?: 0.0) / (d.rates[d.mainCurrency] ?: 1.0)
                        Text("1 $c = ${"%.4f".format(r).trimEnd('0').trimEnd('.', ',')} ${Money.symbol(d.mainCurrency)}")
                    }
                    FilledTonalButton(
                        enabled = !loading,
                        onClick = {
                            loading = true
                            scope.launch {
                                val ok = Rates.refresh()
                                loading = false
                                toast(if (ok) "Курсы обновлены" else "Не удалось обновить курсы")
                            }
                        },
                    ) { Text(if (loading) "Обновляю…" else "Обновить курсы") }
                }
            }
        }

        listOf(TxType.EXPENSE to "Категории расходов", TxType.INCOME to "Категории доходов").forEach { (type, title) ->
            item(key = "ch$type") {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { newCatType = type }) { Text("+ Добавить") }
                }
            }
            items(d.categories.filter { it.type == type }, key = { "c${it.id}" }) { c ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { editingCat = c }
                        .padding(vertical = 4.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Bubble(c.emoji, c.color, 36.dp)
                    Text(c.name, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Резервная копия", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Данные хранятся только на телефоне. Сохраняйте копию в файл (например, на Google Диск), " +
                            "чтобы не потерять их при смене телефона.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { exportLauncher.launch("monetka-${LocalDate.now()}.json") }) { Text("Сохранить") }
                        OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }) { Text("Восстановить") }
                    }
                }
            }
        }
        item {
            Text(
                "Монетка 1.0 · учёт расходов и доходов",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(8.dp),
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    editingCat?.let { c -> CategoryEditor(c, c.type) { editingCat = null } }
    newCatType?.let { t -> CategoryEditor(null, t) { newCatType = null } }

    pendingImport?.let { imp ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Восстановить данные?") },
            text = {
                Text(
                    "В копии: счетов ${imp.accounts.size}, операций ${imp.transactions.size}. " +
                        "Текущие данные будут заменены."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    Store.replaceAll(imp)
                    pendingImport = null
                    toast("Данные восстановлены")
                }) { Text("Восстановить") }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Отмена") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditor(cat: Category?, initialType: TxType, onClose: () -> Unit) {
    var name by remember { mutableStateOf(cat?.name ?: "") }
    var emoji by remember { mutableStateOf(cat?.emoji ?: "📦") }
    var color by remember { mutableStateOf(cat?.color ?: Defaults.palette[0]) }
    var type by remember { mutableStateOf(initialType) }
    var confirmDelete by remember { mutableStateOf(false) }
    val quick = listOf("🛒", "☕", "🍔", "🚌", "🚗", "⛽", "🏠", "💡", "📱", "💊", "👕", "🎮", "🎁", "✈️", "🐶", "👶", "📚", "💼", "📈", "💰")

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (cat == null) "Новая категория" else "Категория") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Bubble(emoji, color, 48.dp)
                    OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == TxType.EXPENSE, onClick = { type = TxType.EXPENSE }, label = { Text("Расход") })
                    FilterChip(selected = type == TxType.INCOME, onClick = { type = TxType.INCOME }, label = { Text("Доход") })
                }
                OutlinedTextField(
                    emoji,
                    { if (it.length <= 8) emoji = it },
                    label = { Text("Значок (эмодзи)") },
                    singleLine = true,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    quick.forEach { e ->
                        Text(e, style = MaterialTheme.typography.titleLarge, modifier = Modifier.clickable { emoji = e }.padding(4.dp))
                    }
                }
                ColorPalette(color) { color = it }
                if (cat != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text("Удалить категорию", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                Store.upsertCategory(
                    Category(
                        id = cat?.id ?: Store.newId(),
                        name = name.trim().ifEmpty { "Без названия" },
                        emoji = emoji.ifBlank { "📦" },
                        color = color,
                        type = type,
                    )
                )
                onClose()
            }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Отмена") } },
    )

    if (confirmDelete && cat != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить «${cat.name}»?") },
            text = { Text("Операции останутся, но будут показаны как «Без категории».") },
            confirmButton = {
                TextButton(onClick = {
                    Store.deleteCategory(cat.id)
                    confirmDelete = false
                    onClose()
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } },
        )
    }
}
