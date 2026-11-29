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

    /**
     * تصدير ملف .bin (Sunplus db15S): نسخ بايتات الملف الأصلي مع
     * استبدال أسماء القنوات المُعربة فقط في مواضعها (الأسماء غير
     * المُغيَّرة تُنسخ بايتاتها الأصلية كما هي)، وحذف سجلات القنوات
     * المحذوفة (حجم السجل المكتشف لكل موديل)، وتحديث عدّادي
     * التلفزيون والراديو في الترويسة فقط إن كانت الترويسة موثوقة
     * (ملفات بلا db15S مثل المنيو الذهبي لا تُحدَّث عدّاداتها).
     */
    fun exportBin(
        original: ByteArray,
        channels: List<Channel>,
        binFile: BinParser.BinFile
    ): ByteArray {
        val byOffset = channels.associateBy { it.binOffset }
        val stride = binFile.stride
        val out = java.io.ByteArrayOutputStream(original.size)
        var i = 0
        var removedTv = 0
        var removedRadio = 0
        while (i < original.size) {
            val ch = byOffset[i]
            if (ch != null && ch.binOffset >= 0) {
                if (ch.removed) {
                    if (ch.binIsRadio) removedRadio++ else removedTv++
                    i += stride
                    continue
                }
                out.write(original, i, BinParser.NAME_OFFSET)
                if (ch.cleanName != ch.originalName) {
                    // مُعربة/مُنظَّفة: تُكتب بترميز الملف نفسه
                    out.write(
                        BinParser.encodeName(ch.cleanName, ch.binUtf16, binFile.fileIsUtf8)
                    )
                } else {
                    // غير مُغيَّرة: نسخ حقل الاسم الأصلي بايتاً ببايت
                    out.write(original, i + BinParser.NAME_OFFSET, BinParser.NAME_FIELD)
                }
                out.write(
                    original,
                    i + BinParser.NAME_OFFSET + BinParser.NAME_FIELD,
                    stride - BinParser.NAME_OFFSET - BinParser.NAME_FIELD
                )
                i += stride
            } else {
                out.write(original[i].toInt())
                i++
            }
        }
        val result = out.toByteArray()
        if (binFile.headerTrusted && result.size >= 28) {
            BinParser.writeU32le(result, 12, (binFile.headerTv - removedTv).coerceAtLeast(0))
            BinParser.writeU32le(result, 16, (binFile.headerRadio - removedRadio).coerceAtLeast(0))
        }
        return result
    }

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
        FileFormat.BIN -> "channels_clean.bin"
        else -> "channels_clean.txt"
    }
}
