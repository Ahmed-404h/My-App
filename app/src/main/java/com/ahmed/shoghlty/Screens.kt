package com.ahmed.shoghlty

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.YearMonth

private val listPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp)

@Composable
fun PeriodBar(period: YearMonth, startDay: Int, move: (Long) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Auto-mirrored icons: in RTL "previous" points right.
        IconButton(onClick = { move(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "الفترة السابقة") }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(monthName(period), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            val from = period.atDay(startDay)
            Text(
                "من ${shortDate(from)} إلى ${shortDate(from.plusMonths(1).minusDays(1))}",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        IconButton(onClick = { move(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "الفترة التالية") }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    ElevatedCard(modifier) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun HomeScreen(period: YearMonth, startDay: Int, days: List<Day>, move: (Long) -> Unit) {
    val s = summarize(days)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(listPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PeriodBar(period, startDay, move)
        Card(
            Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        ) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (s.net < 0) "مبلغ عليك" else "صافي مستحقاتك")
                Text(money(kotlin.math.abs(s.net)), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                Text("الشغل ${money(s.gross)}  −  المستقطع ${money(s.deductions)}", textAlign = TextAlign.Center)
            }
        }
        val pairs = listOf(
            ("أيام العمل" to "${s.workDays}") to ("الإجازات" to "${s.offDays}"),
            ("الساعات" to hoursText(s.minutes)) to ("قيمة الشغل" to money(s.gross)),
            ("السلف" to money(s.advance)) to ("المحل والخصومات" to money(s.shop)),
        )
        pairs.forEach { (a, b) ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat(a.first, a.second, Modifier.weight(1f))
                Stat(b.first, b.second, Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun DaysScreen(period: YearMonth, startDay: Int, days: List<Day>, move: (Long) -> Unit, onOpen: (Day) -> Unit) {
    LazyColumn(contentPadding = listPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { PeriodBar(period, startDay, move) }
        if (days.isEmpty()) {
            item {
                Text("لسه مفيش أيام متسجلة", Modifier.fillMaxWidth().padding(48.dp), textAlign = TextAlign.Center)
            }
        }
        items(days, key = { it.date.toEpochDay() }) { d ->
            ElevatedCard(onClick = { onOpen(d) }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${dayName(d.date)} ${shortDate(d.date)}", fontWeight = FontWeight.Bold)
                        val times = if (d.off) "إجازة" else
                            "${d.start?.let(::clock) ?: "—"} ← ${d.end?.let(::clock) ?: "—"}"
                        Text(times, style = MaterialTheme.typography.bodyMedium)
                        if (d.advance > 0) Text("سلفة: ${money(d.advance)}", color = MaterialTheme.colorScheme.error)
                        if (d.shop > 0) Text("للمحل: ${money(d.shop)}", color = MaterialTheme.colorScheme.error)
                        if (d.notes.isNotBlank()) Text(d.notes, style = MaterialTheme.typography.bodySmall)
                    }
                    if (!d.off) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(money(d.earned), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text("${hoursText(d.minutes)} ساعة", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NumberField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier.fillMaxWidth()) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        isError = parseAmount(value) == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

private fun plain(v: Double) = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()

@Composable
fun SettingsScreen(
    data: Data,
    onSave: (Double, Int) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onClear: () -> Unit,
) {
    var rate by rememberSaveable(data.rate) { mutableStateOf(plain(data.rate)) }
    var start by rememberSaveable(data.startDay) { mutableStateOf(data.startDay.toString()) }
    var confirmClear by remember { mutableStateOf(false) }
    val rateValue = parseAmount(rate)?.takeIf { it > 0 }
    val startValue = parseAmount(start)?.takeIf { it % 1.0 == 0.0 && it in 1.0..28.0 }?.toInt()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NumberField(rate, { rate = it }, "أجر الساعة (جنيه)")
        Text("الأجر الجديد بيتطبق على الأيام اللي هتسجلها بعد كده.", style = MaterialTheme.typography.bodySmall)
        NumberField(start, { start = it }, "يوم بداية الحساب في الشهر (1 - 28)")
        Button(
            onClick = { onSave(rateValue!!, startValue!!) },
            enabled = rateValue != null && startValue != null,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("حفظ الإعدادات") }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text("النسخ الاحتياطي", style = MaterialTheme.typography.titleMedium)
        FilledTonalButton(onClick = onExport, modifier = Modifier.fillMaxWidth()) { Text("حفظ نسخة احتياطية") }
        FilledTonalButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("استيراد نسخة") }
        TextButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
            Text("مسح كل البيانات", color = MaterialTheme.colorScheme.error)
        }
    }
    if (confirmClear) {
        Confirm("مسح كل البيانات؟", "مفيش رجوع بعد المسح.", "مسح", { confirmClear = false }) {
            confirmClear = false
            onClear()
        }
    }
}
