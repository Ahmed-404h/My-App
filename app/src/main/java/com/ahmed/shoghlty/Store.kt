package com.ahmed.shoghlty

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

data class Data(val days: List<Day> = emptyList(), val rate: Double = 15.0, val startDay: Int = 1)

/** Same JSON layout as the old web app's backup, so its files can be imported. */
fun encode(data: Data): String = JSONObject()
    .put("app", "حساب شغلتي")
    .put("version", 2)
    .put("settings", JSONObject().put("rate", data.rate).put("startDay", data.startDay))
    .put("days", JSONArray().apply {
        data.days.forEach {
            put(
                JSONObject()
                    .put("id", it.date.toString())
                    .put("date", it.date.toString())
                    .put("isHoliday", it.off)
                    .put("start", it.start?.toString() ?: "")
                    .put("end", it.end?.toString() ?: "")
                    .put("advance", it.advance)
                    .put("shop", it.shop)
                    .put("notes", it.notes)
                    .put("rate", it.rate),
            )
        }
    })
    .toString(2)

/** Throws if the text is not a valid backup. */
fun decode(text: String): Data {
    val root = JSONObject(text)
    val settings = root.optJSONObject("settings") ?: JSONObject()
    val rate = settings.optDouble("rate", 15.0)
    val oldFirstDay = settings.optString("firstDay")
    val startDay = settings.optInt(
        "startDay",
        if (oldFirstDay.isBlank()) 1 else LocalDate.parse(oldFirstDay).dayOfMonth,
    ).coerceIn(1, 28)
    val array = root.getJSONArray("days")
    val days = (0 until array.length()).map { i ->
        val o = array.getJSONObject(i)
        fun time(key: String) = o.optString(key).takeIf { it.isNotBlank() }?.let(LocalTime::parse)
        Day(
            date = LocalDate.parse(o.getString("date")),
            off = o.optBoolean("isHoliday"),
            start = time("start"),
            end = time("end"),
            advance = o.optDouble("advance", 0.0),
            shop = o.optDouble("shop", 0.0),
            notes = o.optString("notes"),
            rate = o.optDouble("rate", rate),
        )
    }
    return Data(days, rate, startDay)
}

class Store(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "data.json"))

    fun load(): Data {
        if (!file.baseFile.exists()) return Data()
        return try {
            decode(file.readFully().decodeToString())
        } catch (e: Exception) {
            // Keep the unreadable file so it is not overwritten by the next save.
            file.baseFile.copyTo(File(file.baseFile.path + ".broken"), overwrite = true)
            Data()
        }
    }

    fun save(data: Data) {
        val out = file.startWrite()
        try {
            out.write(encode(data).toByteArray())
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }
}
