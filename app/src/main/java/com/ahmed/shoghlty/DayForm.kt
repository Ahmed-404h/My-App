package com.ahmed.shoghlty

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayForm(
    original: Day?,
    defaultRate: Double,
    taken: Set<LocalDate>,
    onClose: () -> Unit,
    onSave: (Day) -> Unit,
    onDelete: (Day) -> Unit,
) {
    fun text(v: Double?) = if (v == null || v == 0.0) "" else
        if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()

    var dateText by rememberSaveable { mutableStateOf((original?.date ?: LocalDate.now()).toString()) }
    var off by rememberSaveable { mutableStateOf(original?.off ?: false) }
    var startText by rememberSaveable { mutableStateOf(original?.start?.toString() ?: "") }
    var endText by rememberSaveable { mutableStateOf(original?.end?.toString() ?: "") }
    var advance by rememberSaveable { mutableStateOf(text(original?.advance)) }
    var shop by rememberSaveable { mutableStateOf(text(original?.shop)) }
    var rate by rememberSaveable { mutableStateOf(text(original?.rate ?: defaultRate)) }
    var notes by rememberSaveable { mutableStateOf(original?.notes ?: "") }
    var picking by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    val date = LocalDate.parse(dateText)
    val start = startText.takeIf { it.isNotEmpty() }?.let(LocalTime::parse)
    val end = endText.takeIf { it.isNotEmpty() }?.let(LocalTime::parse)
    val duplicate = date != original?.date && date in taken
    val amounts = listOf(advance, shop, rate).map(::parseAmount)
    val valid = !duplicate && amounts.none { it == null } && (off || (start != null && end != null))
    val draft = Day(
        date, off, start.takeUnless { off }, end.takeUnless { off },
        amounts[0] ?: 0.0, amounts[1] ?: 0.0, notes.trim(), amounts[2] ?: 0.0,
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (original == null) "تسجيل يوم" else "تعديل اليوم") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Default.Close, "إغلاق") } },
                actions = {
                    if (original != null) {
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, "حذف") }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).imePadding().fillMaxSize()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(onClick = { picking = "date" }, modifier = Modifier.fillMaxWidth()) {
                Text("${dayName(date)} ${shortDate(date)} ${date.year}")
            }
            if (duplicate) Text("اليوم ده متسجل بالفعل، عدّله من قائمة الأيام.", color = MaterialTheme.colorScheme.error)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("اليوم ده إجازة", Modifier.weight(1f))
                Switch(checked = off, onCheckedChange = { off = it })
            }
            if (!off) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilledTonalButton(onClick = { picking = "start" }, modifier = Modifier.weight(1f)) {
                        Text("الحضور: ${start?.let(::clock) ?: "—"}")
                    }
                    FilledTonalButton(onClick = { picking = "end" }, modifier = Modifier.weight(1f)) {
                        Text("الانصراف: ${end?.let(::clock) ?: "—"}")
                    }
                }
                if (start != null && end != null) {
                    Text("${hoursText(draft.minutes)} ساعة = ${money(draft.earned)}", color = MaterialTheme.colorScheme.primary)
                }
                NumberField(rate, { rate = it }, "أجر الساعة لليوم ده")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField(advance, { advance = it }, "سلفة", Modifier.weight(1f))
                NumberField(shop, { shop = it }, "للمحل / خصم", Modifier.weight(1f))
            }
            OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("ملاحظات") }, minLines = 2)
            Button(onClick = { onSave(draft) }, enabled = valid, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("حفظ")
            }
        }
    }

    if (picking == "date") {
        val state = rememberDatePickerState(date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { picking = "" },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        dateText = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    picking = ""
                }) { Text("تمام") }
            },
        ) { DatePicker(state) }
    }
    if (picking == "start" || picking == "end") {
        val current = (if (picking == "start") start else end)
            ?: LocalTime.of(if (picking == "start") 9 else 17, 0)
        val state = rememberTimePickerState(current.hour, current.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { picking = "" },
            confirmButton = {
                TextButton(onClick = {
                    val value = LocalTime.of(state.hour, state.minute).toString()
                    if (picking == "start") startText = value else endText = value
                    picking = ""
                }) { Text("تمام") }
            },
            dismissButton = { TextButton(onClick = { picking = "" }) { Text("إلغاء") } },
            // Clock digits read left to right.
            text = { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { TimePicker(state) } },
        )
    }
    if (confirmDelete && original != null) {
        Confirm("حذف اليوم؟", shortDate(original.date), "حذف", { confirmDelete = false }) { onDelete(original) }
    }
}
