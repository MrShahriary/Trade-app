package com.example.cryptoscanner

import android.content.Context
import org.json.JSONArray
import java.io.File

/** ذخیرهٔ کندل‌ها روی حافظهٔ گوشی تا بعد از بستن برنامه هم در دسترس باشند. */
object ChartStore {
    private fun fileFor(context: Context, key: String): File {
        val dir = File(context.filesDir, "charts").apply { mkdirs() }
        val safe = key.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return File(dir, "$safe.json")
    }

    fun save(context: Context, key: String, candles: List<Candle>) {
        val arr = JSONArray()
        for (c in candles) {
            arr.put(JSONArray().put(c.time).put(c.open).put(c.high).put(c.low).put(c.close).put(c.volume))
        }
        val target = fileFor(context, key)
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(target)) {
            target.delete()
            tmp.renameTo(target)
        }
    }

    fun load(context: Context, key: String): List<Candle> {
        val f = fileFor(context, key)
        if (!f.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(f.readText())
            List(arr.length()) { i ->
                val a = arr.getJSONArray(i)
                Candle(a.getLong(0), a.getDouble(1), a.getDouble(2), a.getDouble(3), a.getDouble(4), a.getDouble(5))
            }
        }.getOrDefault(emptyList())
    }
}
