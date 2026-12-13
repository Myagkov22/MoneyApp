package com.myagkov.monetka.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.concurrent.Executors

/** Хранилище: всё состояние в одном объекте, сохраняется в JSON-файл. */
object Store {
    private var file: File? = null
    private val io = Executors.newSingleThreadExecutor()
    private var lastId = 0L

    var data by mutableStateOf(Defaults.create())
        private set

    fun init(context: Context) {
        if (file != null) return
        val f = File(context.filesDir, "monetka.json")
        file = f
        if (f.exists()) {
            try {
                data = JsonIO.fromJson(f.readText())
            } catch (e: Exception) {
                // Не затираем повреждённый файл — откладываем его копию
                f.copyTo(File(context.filesDir, "monetka.broken.json"), overwrite = true)
            }
        } else {
            save()
        }
    }

    fun newId(): Long {
        val t = System.currentTimeMillis()
        lastId = if (t > lastId) t else lastId + 1
        return lastId
    }

    private fun update(block: (AppData) -> AppData) {
        data = block(data)
        save()
    }

    private fun save() {
        val f = file ?: return
        val text = JsonIO.toJson(data)
        io.execute {
            try {
                val tmp = File(f.parentFile, f.name + ".tmp")
                tmp.writeText(text)
                if (!tmp.renameTo(f)) {
                    f.writeText(text)
                    tmp.delete()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun exportJson(): String = JsonIO.toJson(data)

    fun replaceAll(newData: AppData) = update { newData }

    // ---- Операции ----
    fun upsertTx(t: Transaction) = update { d ->
        val list = if (d.transactions.any { it.id == t.id }) d.transactions.map { if (it.id == t.id) t else it }
        else d.transactions + t
        d.copy(transactions = list, lastAccountId = t.accountId)
    }

    fun deleteTx(id: Long) = update { d -> d.copy(transactions = d.transactions.filterNot { it.id == id }) }

    // ---- Счета ----
    fun upsertAccount(a: Account) = update { d ->
        val list = if (d.accounts.any { it.id == a.id }) d.accounts.map { if (it.id == a.id) a else it }
        else d.accounts + a
        d.copy(accounts = list)
    }

    fun deleteAccount(id: Long) = update { d ->
        d.copy(
            accounts = d.accounts.filterNot { it.id == id },
            transactions = d.transactions.filterNot { it.accountId == id || it.toAccountId == id },
            lastAccountId = if (d.lastAccountId == id) null else d.lastAccountId,
        )
    }

    // ---- Категории ----
    fun upsertCategory(c: Category) = update { d ->
        val list = if (d.categories.any { it.id == c.id }) d.categories.map { if (it.id == c.id) c else it }
        else d.categories + c
        d.copy(categories = list)
    }

    fun deleteCategory(id: Long) = update { d ->
        d.copy(categories = d.categories.filterNot { it.id == id }, budgets = d.budgets - id)
    }

    // ---- Бюджет и настройки ----
    fun setBudget(key: Long, limit: Long?) = update { d ->
        d.copy(budgets = if (limit == null || limit <= 0) d.budgets - key else d.budgets + (key to limit))
    }

    fun setMainCurrency(c: String) = update { it.copy(mainCurrency = c) }

    fun setRates(r: Map<String, Double>) = update {
        it.copy(rates = Defaults.fallbackRates + r, ratesUpdated = System.currentTimeMillis())
    }
}

/** Курсы валют Нацбанка Украины (официальный открытый API). */
object Rates {
    private const val URL_NBU = "https://bank.gov.ua/NBUStatService/v1/statdirectory/exchange?json"

    suspend fun refresh(): Boolean = withContext(Dispatchers.IO) {
        try {
            val conn = URL(URL_NBU).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val arr = JSONArray(text)
            val map = mutableMapOf("UAH" to 1.0)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                map[o.getString("cc")] = o.getDouble("rate")
            }
            withContext(Dispatchers.Main) { Store.setRates(map) }
            true
        } catch (e: Exception) {
            false
        }
    }
}

object JsonIO {
    fun toJson(d: AppData): String {
        val o = JSONObject()
        o.put("app", "Monetka")
        o.put("version", 1)
        o.put("mainCurrency", d.mainCurrency)
        o.put("ratesUpdated", d.ratesUpdated)
        o.put("lastAccountId", d.lastAccountId ?: JSONObject.NULL)
        o.put("rates", JSONObject().apply { d.rates.forEach { (k, v) -> put(k, v) } })
        o.put("budgets", JSONObject().apply { d.budgets.forEach { (k, v) -> put(k.toString(), v) } })
        o.put("accounts", JSONArray().apply {
            d.accounts.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("name", a.name); put("type", a.type.name)
                    put("currency", a.currency); put("initial", a.initial)
                    put("color", a.color); put("goal", a.goal)
                })
            }
        })
        o.put("categories", JSONArray().apply {
            d.categories.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("name", c.name); put("emoji", c.emoji)
                    put("color", c.color); put("type", c.type.name)
                })
            }
        })
        o.put("transactions", JSONArray().apply {
            d.transactions.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("type", t.type.name); put("amount", t.amount)
                    put("accountId", t.accountId)
                    put("categoryId", t.categoryId ?: JSONObject.NULL)
                    put("toAccountId", t.toAccountId ?: JSONObject.NULL)
                    put("toAmount", t.toAmount ?: JSONObject.NULL)
                    put("date", t.date.toString()); put("note", t.note); put("created", t.created)
                })
            }
        })
        return o.toString(1)
    }

    private fun JSONObject.longOrNull(key: String): Long? = if (!has(key) || isNull(key)) null else getLong(key)

    fun fromJson(text: String): AppData {
        val o = JSONObject(text)
        val rates = mutableMapOf<String, Double>()
        o.optJSONObject("rates")?.let { r -> r.keys().forEach { k -> rates[k] = r.getDouble(k) } }
        val budgets = mutableMapOf<Long, Long>()
        o.optJSONObject("budgets")?.let { b -> b.keys().forEach { k -> k.toLongOrNull()?.let { budgets[it] = b.getLong(k) } } }

        val accArr = o.getJSONArray("accounts")
        val accounts = (0 until accArr.length()).map { i ->
            val a = accArr.getJSONObject(i)
            Account(
                id = a.getLong("id"),
                name = a.getString("name"),
                type = runCatching { AccountType.valueOf(a.getString("type")) }.getOrDefault(AccountType.CASH),
                currency = a.optString("currency", "UAH"),
                initial = a.optLong("initial", 0),
                color = a.optLong("color", Defaults.palette[0]),
                goal = a.optLong("goal", 0),
            )
        }
        val catArr = o.getJSONArray("categories")
        val categories = (0 until catArr.length()).map { i ->
            val c = catArr.getJSONObject(i)
            Category(
                id = c.getLong("id"),
                name = c.getString("name"),
                emoji = c.optString("emoji", "📦"),
                color = c.optLong("color", Defaults.palette[0]),
                type = runCatching { TxType.valueOf(c.getString("type")) }.getOrDefault(TxType.EXPENSE),
            )
        }
        val txArr = o.getJSONArray("transactions")
        val transactions = (0 until txArr.length()).map { i ->
            val t = txArr.getJSONObject(i)
            Transaction(
                id = t.getLong("id"),
                type = TxType.valueOf(t.getString("type")),
                amount = t.getLong("amount"),
                accountId = t.getLong("accountId"),
                categoryId = t.longOrNull("categoryId"),
                toAccountId = t.longOrNull("toAccountId"),
                toAmount = t.longOrNull("toAmount"),
                date = LocalDate.parse(t.getString("date")),
                note = t.optString("note", ""),
                created = t.optLong("created", 0),
            )
        }
        return AppData(
            accounts = accounts,
            categories = categories,
            transactions = transactions,
            budgets = budgets,
            mainCurrency = o.optString("mainCurrency", "UAH"),
            rates = if (rates.isEmpty()) Defaults.fallbackRates else Defaults.fallbackRates + rates,
            ratesUpdated = o.optLong("ratesUpdated", 0),
            lastAccountId = o.longOrNull("lastAccountId"),
        )
    }
}
