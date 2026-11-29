package com.osama.channeleditor

/** صيغة ملف القنوات */
enum class FileFormat { LAMEDB, M3U, TEXT, BIN, UNKNOWN }

/** قناة واحدة من ملف القنوات */
data class Channel(
    val ref: String,
    val originalName: String,
    var cleanName: String = originalName,
    val satellite: String,
    val orbitalLabel: String,
    /** أول سطر يخص هذه القناة في الملف الأصلي (سطر المرجع أو EXTINF أو الاسم) */
    val startLine: Int,
    /** أول سطر بعد هذه القناة (حصري) */
    val endLine: Int,
    /** سطر الاسم في lamedb، أو سطر EXTINF في m3u، أو سطر الاسم في txt */
    val nameLine: Int,
    val groupTitle: String = "",
    var removed: Boolean = false,
    var arabized: Boolean = false,
    var transliterated: Boolean = false,
    /** ملفات .bin فقط: إزاحة بايت سجل القناة (92 بايت) داخل الملف */
    val binOffset: Int = -1,
    /** ملفات .bin فقط: الاسم الأصلي مخزّن UTF-16LE */
    val binUtf16: Boolean = false,
    /** ملفات .bin فقط: قناة راديو (البادئة 11 02) */
    val binIsRadio: Boolean = false
)

/** نتيجة المعالجة الكاملة */
data class ProcessResult(
    val total: Int,
    val kept: Int,
    val removedCount: Int,
    val arabizedCount: Int,
    val removedNames: List<String>,
    val satellites: List<String>
)
