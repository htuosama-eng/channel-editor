package com.osama.channeleditor

/** صيغة ملف القنوات */
enum class FileFormat { LAMEDB, M3U, TEXT, UNKNOWN }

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
    var transliterated: Boolean = false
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
