package com.myagkov.monetka

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.myagkov.monetka.data.Period
import com.myagkov.monetka.data.PeriodKind
import com.myagkov.monetka.data.Rates
import com.myagkov.monetka.data.Store
import com.myagkov.monetka.data.TxType
import com.myagkov.monetka.ui.AccountsScreen
import com.myagkov.monetka.ui.BudgetScreen
import com.myagkov.monetka.ui.EditorRequest
import com.myagkov.monetka.ui.MonetkaTheme
import com.myagkov.monetka.ui.OverviewScreen
import com.myagkov.monetka.ui.SettingsScreen
import com.myagkov.monetka.ui.TransactionEditor
import com.myagkov.monetka.ui.TransactionsScreen
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(applicationContext)
        enableEdgeToEdge()
        setContent {
            MonetkaTheme { App() }
        }
    }
}

enum class Tab(val title: String, val icon: ImageVector) {
    OVERVIEW("Обзор", Icons.Default.Home),
    HISTORY("Операции", Icons.AutoMirrored.Filled.List),
    ACCOUNTS("Счета", Icons.Default.AccountBox),
    BUDGET("Бюджет", Icons.Default.DateRange),
    SETTINGS("Ещё", Icons.Default.Settings),
}

@Composable
fun App() {
    var tab by rememberSaveable { mutableStateOf(Tab.OVERVIEW) }
    var period by remember { mutableStateOf(Period(PeriodKind.MONTH, LocalDate.now())) }
    var editor by remember { mutableStateOf<EditorRequest?>(null) }

    // Курсы обновляем автоматически не чаще раза в 6 часов
    LaunchedEffect(Unit) {
        if (System.currentTimeMillis() - Store.data.ratesUpdated > 6 * 3600_000L) Rates.refresh()
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.title) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (tab == Tab.OVERVIEW || tab == Tab.HISTORY) {
                FloatingActionButton(onClick = { editor = EditorRequest(type = TxType.EXPENSE) }) {
                    Icon(Icons.Default.Add, contentDescription = "Добавить операцию")
                }
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (tab) {
                Tab.OVERVIEW -> OverviewScreen(period, { period = it }, { editor = it })
                Tab.HISTORY -> TransactionsScreen(period, { period = it }, { editor = it })
                Tab.ACCOUNTS -> AccountsScreen { editor = it }
                Tab.BUDGET -> BudgetScreen()
                Tab.SETTINGS -> SettingsScreen()
            }
        }
    }

    editor?.let { req -> TransactionEditor(req) { editor = null } }
}
