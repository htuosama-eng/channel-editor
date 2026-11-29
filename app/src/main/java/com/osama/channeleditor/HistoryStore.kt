package com.osama.channeleditor

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** سجل عملية معالجة واحدة يحفظه التطبيق تلقائياً */
data class HistoryRecord(
    val timeMillis: Long,
    val fileName: String,
    val format: String,
    val total: Int,
    val kept: Int,
    val arabized: Int,
    val removed: Int,
    val removedNames: List<String>,
    /** عينة من الأسماء المعرّبة: (الأصلي، الجديد) */
    val renames: List<Pair<String, String>>,
    /** مسار النسخة المحفوظة تلقائياً (قد يكون فارغاً) */
    val autoSavedPath: String
) {
    fun dateText(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(timeMillis))
}

/**
 * سجل العمليات: يحفظ كل عملية معالجة في ملف JSON داخلي
 * (آخر 50 عملية) ليراجعها المستخدم لاحقاً.
 */
object HistoryStore {
    private const val FILE = "history.json"
    private const val MAX_RECORDS = 50

    fun load(ctx: Context): List<HistoryRecord> {
        return try {
            val f = File(ctx.filesDir, FILE)
            if (!f.exists()) return emptyList()
            val arr = JSONArray(f.readText())
            val out = mutableListOf<HistoryRecord>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val removedNames = mutableListOf<String>()
                val rn = o.optJSONArray("removedNames")
                if (rn != null) for (j in 0 until rn.length()) removedNames.add(rn.getString(j))
                val renames = mutableListOf<Pair<String, String>>()
                val rj = o.optJSONArray("renames")
                if (rj != null) for (j in 0 until rj.length()) {
                    val pair = rj.getJSONObject(j)
                    renames.add(pair.optString("from") to pair.optString("to"))
                }
                out.add(
                    HistoryRecord(
                        timeMillis = o.optLong("time"),
                        fileName = o.optString("fileName"),
                        format = o.optString("format"),
                        total = o.optInt("total"),
                        kept = o.optInt("kept"),
                        arabized = o.optInt("arabized"),
                        removed = o.optInt("removed"),
                        removedNames = removedNames,
                        renames = renames,
                        autoSavedPath = o.optString("autoSavedPath")
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun add(ctx: Context, rec: HistoryRecord) {
        try {
            val list = load(ctx).toMutableList()
            list.add(0, rec)
            val trimmed = list.take(MAX_RECORDS)
            val arr = JSONArray()
            for (r in trimmed) {
                val o = JSONObject()
                o.put("time", r.timeMillis)
                o.put("fileName", r.fileName)
                o.put("format", r.format)
                o.put("total", r.total)
                o.put("kept", r.kept)
                o.put("arabized", r.arabized)
                o.put("removed", r.removed)
                val rn = JSONArray()
                for (n in r.removedNames.take(100)) rn.put(n)
                o.put("removedNames", rn)
                val rj = JSONArray()
                for ((from, to) in r.renames.take(50)) {
                    val pair = JSONObject()
                    pair.put("from", from)
                    pair.put("to", to)
                    rj.put(pair)
                }
                o.put("renames", rj)
                o.put("autoSavedPath", r.autoSavedPath)
                arr.put(o)
            }
            File(ctx.filesDir, FILE).writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    fun clear(ctx: Context) {
        try {
            File(ctx.filesDir, FILE).delete()
        } catch (_: Exception) {
        }
    }
}
