package com.myagkov.monetka.data

import java.time.LocalDate

/** Все суммы хранятся в копейках/центах (Long), чтобы не было ошибок округления. */

enum class TxType { EXPENSE, INCOME, TRANSFER }

enum class AccountType(val title: String, val emoji: String) {
    CASH("Наличные", "💵"),
    CARD("Карты", "💳"),
    SAVINGS("Сбережения", "🐷"),
    DEBT("Долги", "🤝"),
}

data class Account(
    val id: Long,
    val name: String,
    val type: AccountType,
    val currency: String,
    val initial: Long,
    val color: Long,
    /** Цель накопления (для сбережений), 0 — без цели. */
    val goal: Long = 0,
)

data class Category(
    val id: Long,
    val name: String,
    val emoji: String,
    val color: Long,
    val type: TxType,
)

data class Transaction(
    val id: Long,
    val type: TxType,
    val amount: Long,
    val accountId: Long,
    val categoryId: Long? = null,
    val toAccountId: Long? = null,
    /** Сумма зачисления при переводе (в валюте счёта-получателя). */
    val toAmount: Long? = null,
    val date: LocalDate,
    val note: String = "",
    val created: Long = System.currentTimeMillis(),
)

data class AppData(
    val accounts: List<Account>,
    val categories: List<Category>,
    val transactions: List<Transaction>,
    /** Месячные лимиты: id категории -> лимит в основной валюте. Ключ 0 — общий бюджет. */
    val budgets: Map<Long, Long>,
    val mainCurrency: String,
    /** Курсы: сколько гривен стоит 1 единица валюты (UAH = 1.0). */
    val rates: Map<String, Double>,
    val ratesUpdated: Long,
    val lastAccountId: Long?,
)

object Defaults {
    val palette = listOf(
        0xFFE57373, 0xFFF06292, 0xFFBA68C8, 0xFF9575CD, 0xFF7986CB,
        0xFF64B5F6, 0xFF4DD0E1, 0xFF4DB6AC, 0xFF81C784, 0xFFAED581,
        0xFFFFD54F, 0xFFFFB74D, 0xFFFF8A65, 0xFFA1887F, 0xFF90A4AE,
    )

    val fallbackRates = mapOf(
        "UAH" to 1.0, "USD" to 41.5, "EUR" to 48.5, "PLN" to 11.3, "GBP" to 55.5,
        "CHF" to 51.5, "CZK" to 1.95, "CAD" to 29.5, "JPY" to 0.27,
    )

    fun create(): AppData {
        var id = 100L
        fun cat(name: String, emoji: String, color: Long, type: TxType) = Category(id++, name, emoji, color, type)
        val e = TxType.EXPENSE
        val i = TxType.INCOME
        val categories = listOf(
            cat("Продукты", "🛒", 0xFF81C784, e),
            cat("Кафе", "☕", 0xFFFFB74D, e),
            cat("Транспорт", "🚌", 0xFF64B5F6, e),
            cat("Авто", "🚗", 0xFF7986CB, e),
            cat("Дом", "🏠", 0xFFA1887F, e),
            cat("Связь", "📱", 0xFF4DD0E1, e),
            cat("Здоровье", "💊", 0xFFE57373, e),
            cat("Одежда", "👕", 0xFFBA68C8, e),
            cat("Досуг", "🎮", 0xFFF06292, e),
            cat("Подарки", "🎁", 0xFFFF8A65, e),
            cat("Поездки", "✈️", 0xFF4DB6AC, e),
            cat("Прочее", "📦", 0xFF90A4AE, e),
            cat("Зарплата", "💼", 0xFF81C784, i),
            cat("Подработка", "🛠️", 0xFF64B5F6, i),
            cat("Подарки", "🎁", 0xFFFF8A65, i),
            cat("Проценты", "📈", 0xFFFFD54F, i),
        )
        val accounts = listOf(
            Account(id++, "Наличные", AccountType.CASH, "UAH", 0, 0xFF81C784),
            Account(id++, "Карта", AccountType.CARD, "UAH", 0, 0xFF64B5F6),
            Account(id++, "Копилка", AccountType.SAVINGS, "USD", 0, 0xFFFFD54F),
        )
        return AppData(
            accounts = accounts,
            categories = categories,
            transactions = emptyList(),
            budgets = emptyMap(),
            mainCurrency = "UAH",
            rates = fallbackRates,
            ratesUpdated = 0,
            lastAccountId = accounts[1].id,
        )
    }
}
