package com.osama.channeleditor

/** كتابة الملف النظيف بنفس صيغة الملف الأصلي */
object Exporter {

    /**
     * تصدير lamedb: نسخ الأسطر الأصلية مع استبدال أسماء القنوات
     * وحذف القنوات المحذوفة بالكامل (المرجع + الاسم + أسطر p: التابعة لها)
     */
    fun exportLamedb(originalLines: List<String>, channels: List<Channel>): List<String> {
        val removedRanges = channels.filter { it.removed }
            .map { it.startLine to it.endLine }
        val nameReplacements = channels.filter { !it.removed && it.nameLine >= 0 }
            .associate { it.nameLine to it.cleanName }
        val out = ArrayList<String>(originalLines.size)
        var i = 0
        while (i < originalLines.size) {
            val inRemoved = removedRanges.any { (s, e) -> i in s until e }
            if (inRemoved) {
                // تخطَّ نطاق القناة المحذوفة كاملاً
                val range = removedRanges.first { (s, e) -> i in s until e }
                i = range.second
                continue
            }
            val replacement = nameReplacements[i]
            out.add(replacement ?: originalLines[i])
            i++
        }
        return out
    }

    /** تصدير m3u: تحديث سطر EXTINF بالاسم الجديد وحذف المحذوفة مع رابطها */
    fun exportM3u(originalLines: List<String>, channels: List<Channel>): List<String> {
        val removedRanges = channels.filter { it.removed }
            .map { it.startLine to it.endLine }
        val out = ArrayList<String>(originalLines.size)
        var i = 0
        while (i < originalLines.size) {
            val range = removedRanges.firstOrNull { (s, e) -> i in s until e }
            if (range != null) { i = range.second; continue }
            val ch = channels.firstOrNull { !it.removed && it.nameLine == i }
            if (ch != null) {
                val line = originalLines[i]
                val comma = line.lastIndexOf(',')
                var newLine = line
                if (comma >= 0) {
                    newLine = line.substring(0, comma + 1) + ch.cleanName
                }
                // تحديث tvg-name أيضاً إن وجد
                if (newLine.contains("tvg-name=\"")) {
                    newLine = newLine.replace(
                        Regex("tvg-name=\"[^\"]*\""),
                        "tvg-name=\"${ch.cleanName}\""
                    )
                }
                out.add(newLine)
            } else {
                out.add(originalLines[i])
            }
            i++
        }
        return out
    }

    /** تصدير نص عادي: اسم نظيف في كل سطر */
    fun exportText(channels: List<Channel>): List<String> =
        channels.filter { !it.removed }.map { it.cleanName }

    fun export(format: FileFormat, originalLines: List<String>, channels: List<Channel>): List<String> {
        return when (format) {
            FileFormat.LAMEDB -> exportLamedb(originalLines, channels)
            FileFormat.M3U -> exportM3u(originalLines, channels)
            else -> exportText(channels)
        }
    }

    fun defaultFileName(format: FileFormat): String = when (format) {
        FileFormat.LAMEDB -> "channels_clean.lamedb"
        FileFormat.M3U -> "channels_clean.m3u"
        else -> "channels_clean.txt"
    }
}
