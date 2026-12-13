package com.myagkov.monetka.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

val RU: Locale = Locale.forLanguageTag("ru")

object Money {
    val currencies = listOf("UAH", "USD", "EUR", "PLN", "GBP", "CHF", "CZK", "CAD", "JPY")

    private val symbols = mapOf(
        "UAH" to "₴", "USD" to "$", "EUR" to "€", "PLN" to "zł", "GBP" to "£",
        "CHF" to "₣", "CZK" to "Kč", "CAD" to "C$", "JPY" to "¥",
    )

    fun symbol(currency: String): String = symbols[currency] ?: currency

    /** 123456 -> "1 234,56 ₴" */
    fun format(minor: Long, currency: String, showPlus: Boolean = false): String {
        val a = abs(minor)
        val whole = (a / 100).toString().reversed().chunked(3).joinToString(" ").reversed()
        val frac = a % 100
        val sign = when {
            minor < 0 -> "−"
            showPlus && minor > 0 -> "+"
            else -> ""
        }
        val fracStr = if (frac == 0L) "" else "," + frac.toString().padStart(2, '0')
        return "$sign$whole$fracStr ${symbol(currency)}"
    }

    /** 123450 -> "1234.5" — для полей ввода. */
    fun plain(minor: Long): String {
        val sign = if (minor < 0) "-" else ""
        val a = abs(minor)
        val frac = a % 100
        return when {
            frac == 0L -> "$sign${a / 100}"
            frac % 10 == 0L -> "$sign${a / 100}.${frac / 10}"
            else -> "$sign${a / 100}.${frac.toString().padStart(2, '0')}"
        }
    }

    fun parse(text: String): Long? =
        text.replace(',', '.').replace(" ", "").replace(" ", "").toDoubleOrNull()
            ?.let { (it * 100).roundToLong() }
}

fun convert(minor: Long, from: String, to: String, rates: Map<String, Double>): Long {
    if (from == to) return minor
    val rf = rates[from] ?: return minor
    val rt = rates[to] ?: return minor
    if (rt == 0.0) return minor
    return (minor * rf / rt).roundToLong()
}

/** Считает выражение вида "120+35.5-10". */
fun evalExpr(s: String): Double? {
    if (s.isBlank()) return null
    var total = 0.0
    var sign = 1.0
    val num = StringBuilder()
    fun flush(): Boolean {
        if (num.isEmpty()) return true
        val v = num.toString().toDoubleOrNull() ?: return false
        total += sign * v
        num.clear()
        return true
    }
    for (ch in s) {
        if (ch == '+' || ch == '-') {
            if (!flush()) return null
            sign = if (ch == '+') 1.0 else -1.0
        } else {
            num.append(ch)
        }
    }
    if (!flush()) return null
    return total
}

enum class PeriodKind(val title: String) {
    DAY("День"), WEEK("Неделя"), MONTH("Месяц"), YEAR("Год"), ALL("Всё время")
}

data class Period(val kind: PeriodKind, val anchor: LocalDate) {
    val start: LocalDate
        get() = when (kind) {
            PeriodKind.DAY -> anchor
            PeriodKind.WEEK -> anchor.with(DayOfWeek.MONDAY)
            PeriodKind.MONTH -> anchor.withDayOfMonth(1)
            PeriodKind.YEAR -> anchor.withDayOfYear(1)
            PeriodKind.ALL -> LocalDate.of(1900, 1, 1)
        }

    val end: LocalDate
        get() = when (kind) {
            PeriodKind.DAY -> anchor
            PeriodKind.WEEK -> start.plusDays(6)
            PeriodKind.MONTH -> start.plusMonths(1).minusDays(1)
            PeriodKind.YEAR -> start.plusYears(1).minusDays(1)
            PeriodKind.ALL -> LocalDate.of(2999, 12, 31)
        }

    fun contains(d: LocalDate): Boolean = !d.isBefore(start) && !d.isAfter(end)

    fun shift(n: Long): Period = copy(
        anchor = when (kind) {
            PeriodKind.DAY -> anchor.plusDays(n)
            PeriodKind.WEEK -> anchor.plusWeeks(n)
            PeriodKind.MONTH -> anchor.plusMonths(n)
            PeriodKind.YEAR -> anchor.plusYears(n)
            PeriodKind.ALL -> anchor
        }
    )

    fun title(): String = when (kind) {
        PeriodKind.DAY -> dayTitle(anchor)
        PeriodKind.WEEK -> start.format(DateTimeFormatter.ofPattern("d MMM", RU)) + " – " +
            end.format(DateTimeFormatter.ofPattern("d MMM yyyy", RU))
        PeriodKind.MONTH -> anchor.format(DateTimeFormatter.ofPattern("LLLL yyyy", RU))
            .replaceFirstChar { it.uppercase(RU) }
        PeriodKind.YEAR -> anchor.year.toString()
        PeriodKind.ALL -> "Всё время"
    }
}

fun dayTitle(d: LocalDate): String {
    val today = LocalDate.now()
    return when (d) {
        today -> "Сегодня"
        today.minusDays(1) -> "Вчера"
        else -> d.format(
            DateTimeFormatter.ofPattern(if (d.year == today.year) "d MMMM, EEEE" else "d MMMM yyyy", RU)
        )
    }
}

// ---- Расчёты по данным ----

fun AppData.account(id: Long?): Account? = accounts.firstOrNull { it.id == id }

fun AppData.category(id: Long?): Category? = categories.firstOrNull { it.id == id }

fun AppData.balance(acc: Account): Long {
    var b = acc.initial
    for (t in transactions) {
        when (t.type) {
            TxType.EXPENSE -> if (t.accountId == acc.id) b -= t.amount
            TxType.INCOME -> if (t.accountId == acc.id) b += t.amount
            TxType.TRANSFER -> {
                if (t.accountId == acc.id) b -= t.amount
                if (t.toAccountId == acc.id) b += t.toAmount ?: t.amount
            }
        }
    }
    return b
}

fun AppData.toMain(minor: Long, currency: String): Long = convert(minor, currency, mainCurrency, rates)

/** Сумма операции в основной валюте. */
fun AppData.mainAmount(t: Transaction): Long =
    toMain(t.amount, account(t.accountId)?.currency ?: mainCurrency)

fun AppData.totalBalance(): Long = accounts.sumOf { toMain(balance(it), it.currency) }

fun AppData.sumIn(period: Period, type: TxType): Long =
    transactions.filter { it.type == type && period.contains(it.date) }.sumOf { mainAmount(it) }
