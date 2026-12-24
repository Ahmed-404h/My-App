package com.ahmed.shoghlty

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import java.time.LocalDate
import java.time.YearMonth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = Store(applicationContext)
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { App(store) }
            }
        }
    }
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(
            primary = Color(0xFF6FD8BF), onPrimary = Color(0xFF00382D),
            primaryContainer = Color(0xFF0F5C4D), onPrimaryContainer = Color(0xFFD5F5EC),
            secondaryContainer = Color(0xFF23433B), onSecondaryContainer = Color(0xFFD5F5EC),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF0F6B59), onPrimary = Color.White,
            primaryContainer = Color(0xFF0F5C4D), onPrimaryContainer = Color.White,
            secondaryContainer = Color(0xFFD3EEE6), onSecondaryContainer = Color(0xFF06261F),
            background = Color(0xFFF5F7F6), surface = Color(0xFFF5F7F6),
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(store: Store) {
    val context = LocalContext.current
    var data by remember { mutableStateOf(store.load()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var periodText by rememberSaveable { mutableStateOf(periodOf(LocalDate.now(), data.startDay).toString()) }
    val period = YearMonth.parse(periodText)
    var editing by remember { mutableStateOf<Day?>(null) }
    var adding by remember { mutableStateOf(false) }

    fun update(new: Data) {
        try {
            store.save(new)
            data = new
        } catch (e: Exception) {
            Toast.makeText(context, "تعذر الحفظ", Toast.LENGTH_LONG).show()
        }
    }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    var pendingImport by remember { mutableStateOf<Data?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(encode(data).toByteArray()) }
            }.onSuccess { toast("تم حفظ النسخة") }.onFailure { toast("تعذر حفظ النسخة") }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                decode(context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() })
            }.onSuccess { pendingImport = it }.onFailure { toast("الملف ليس نسخة احتياطية صالحة") }
        }
    }

    if (adding || editing != null) {
        val close = { adding = false; editing = null }
        BackHandler(onBack = close)
        DayForm(
            original = editing,
            defaultRate = data.rate,
            taken = data.days.map { it.date }.toSet(),
            onClose = close,
            onSave = { day ->
                val old = editing?.date
                update(data.copy(days = data.days.filter { it.date != old && it.date != day.date } + day))
                periodText = periodOf(day.date, data.startDay).toString()
                close()
            },
            onDelete = { day ->
                update(data.copy(days = data.days.filter { it.date != day.date }))
                close()
            },
        )
        return
    }

    val shown = daysIn(data.days, period, data.startDay)
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(listOf("حساب شغلتي", "الأيام المسجلة", "الإعدادات")[tab]) },
                actions = {
                    if (tab != 2 && shown.isNotEmpty()) {
                        IconButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, report(shown, period))
                            context.startActivity(Intent.createChooser(send, "مشاركة التقرير"))
                        }) { Icon(Icons.Default.Share, "مشاركة التقرير") }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                val items = listOf(
                    "الرئيسية" to Icons.Default.Home,
                    "الأيام" to Icons.Default.DateRange,
                    "الإعدادات" to Icons.Default.Settings,
                )
                items.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(icon, null) },
                        label = { Text(label) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (tab != 2) {
                ExtendedFloatingActionButton(
                    onClick = { adding = true },
                    icon = { Icon(Icons.Default.Add, null) },
                    text = { Text("سجّل يوم") },
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            val move = { by: Long -> periodText = period.plusMonths(by).toString() }
            when (tab) {
                0 -> HomeScreen(period, data.startDay, shown, move)
                1 -> DaysScreen(period, data.startDay, shown, move) { editing = it }
                else -> SettingsScreen(
                    data = data,
                    onSave = { rate, startDay ->
                        update(data.copy(rate = rate, startDay = startDay))
                        periodText = periodOf(LocalDate.now(), startDay).toString()
                        toast("تم الحفظ")
                    },
                    onExport = { exporter.launch("shoghlty-${LocalDate.now()}.json") },
                    onImport = { importer.launch(arrayOf("*/*")) },
                    onClear = { update(Data()) },
                )
            }
        }
    }

    pendingImport?.let { incoming ->
        Confirm(
            title = "استيراد ${incoming.days.size} يوم؟",
            text = "الأيام اللي ليها نفس التاريخ هتتحدث، والإعدادات هتتغير لإعدادات الملف.",
            action = "استيراد",
            onDismiss = { pendingImport = null },
        ) {
            val merged = (data.days + incoming.days).associateBy { it.date }.values.toList()
            update(incoming.copy(days = merged))
            periodText = periodOf(LocalDate.now(), incoming.startDay).toString()
            pendingImport = null
        }
    }
}

@Composable
fun Confirm(title: String, text: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(action) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}
