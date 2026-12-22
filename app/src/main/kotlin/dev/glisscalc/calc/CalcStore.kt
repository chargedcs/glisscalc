package dev.glisscalc.calc

import android.content.Context
import java.io.File
import java.math.BigDecimal
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class CalcHistoryEntry(
    val id: String,
    val expression: String,
    val result: String,
    val timestampMs: Long,
    val pinned: Boolean = false,
)

class CalcPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("calculator", Context.MODE_PRIVATE)

    fun angleUnit(): AngleUnit = when (prefs.getString("angle_unit", "deg")) {
        "rad" -> AngleUnit.Rad
        "grad" -> AngleUnit.Grad
        else -> AngleUnit.Deg
    }

    fun setAngleUnit(unit: AngleUnit) {
        val key = when (unit) {
            AngleUnit.Deg -> "deg"
            AngleUnit.Rad -> "rad"
            AngleUnit.Grad -> "grad"
        }
        prefs.edit().putString("angle_unit", key).apply()
    }

    fun precision(): Int = prefs.getInt("precision", 0)

    fun setPrecision(precision: Int) {
        prefs.edit().putInt("precision", precision).apply()
    }

    fun groupingEnabled(): Boolean = prefs.getBoolean("grouping_enabled", true)

    fun setGroupingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("grouping_enabled", enabled).apply()
    }

    fun hapticsEnabled(): Boolean = prefs.getBoolean("haptics_enabled", true)

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("haptics_enabled", enabled).apply()
    }

    fun keepScreenOnGraph(): Boolean = prefs.getBoolean("keep_screen_on_graph", false)

    fun setKeepScreenOnGraph(enabled: Boolean) {
        prefs.edit().putBoolean("keep_screen_on_graph", enabled).apply()
    }

    fun memoryValue(): BigDecimal {
        val raw = prefs.getString("memory_value", "0") ?: "0"
        return runCatching { BigDecimal(raw) }.getOrDefault(BigDecimal.ZERO)
    }

    fun setMemoryValue(value: BigDecimal) {
        prefs.edit().putString("memory_value", value.stripTrailingZeros().toPlainString()).apply()
    }

    fun lastAnswer(): BigDecimal {
        val raw = prefs.getString("last_answer", "0") ?: "0"
        return runCatching { BigDecimal(raw) }.getOrDefault(BigDecimal.ZERO)
    }

    fun setLastAnswer(value: BigDecimal) {
        prefs.edit().putString("last_answer", value.stripTrailingZeros().toPlainString()).apply()
    }
}

class CalcHistoryStore(context: Context) {
    private val file = File(context.filesDir, "history.json")
    private val maxEntries = 200

    fun load(): List<CalcHistoryEntry> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        CalcHistoryEntry(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            expression = obj.optString("expression", ""),
                            result = obj.optString("result", ""),
                            timestampMs = obj.optLong("timestampMs", 0L),
                            pinned = obj.optBoolean("pinned", false),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(entries: List<CalcHistoryEntry>) {
        val capped = entries.take(maxEntries)
        val arr = JSONArray()
        for (e in capped) {
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("expression", e.expression)
                    .put("result", e.result)
                    .put("timestampMs", e.timestampMs)
                    .put("pinned", e.pinned),
            )
        }
        val tmp = File(file.parentFile, "history.json.tmp")
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(arr.toString())
            tmp.delete()
        }
    }

    companion object {
        fun demoEntries(): List<CalcHistoryEntry> {
            val now = System.currentTimeMillis()
            return listOf(
                CalcHistoryEntry("d1", "sin(30) + cos(60)", "1", now - 180_000L, pinned = true),
                CalcHistoryEntry("d2", "248 × 1.13", "280.24", now - 900_000L),
                CalcHistoryEntry("d3", "√(144) + 5²", "37", now - 3_600_000L),
                CalcHistoryEntry("d4", "ln(e^4)", "4", now - 7_200_000L),
                CalcHistoryEntry("d5", "200 + 15%", "230", now - 14_400_000L),
            )
        }
    }
}
