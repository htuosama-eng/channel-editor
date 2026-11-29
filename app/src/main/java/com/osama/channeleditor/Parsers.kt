package com.osama.channeleditor

/** قراءة ملفات القنوات: lamedb (إنيغما2) و m3u ونص عادي */
object Parsers {

    private fun isHex(s: String): Boolean =
        s.isNotEmpty() && s.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }

    /** هل هذا السطر مرجع خدمة في lamedb؟ */
    private fun isServiceRef(line: String): Boolean {
        val parts = line.trim().split(":")
        if (parts.size < 7) return false
        return parts.take(7).all { isHex(it) }
    }

    fun detectFormat(lines: List<String>): FileFormat {
        var sawServices = false
        for (line in lines) {
            val t = line.trim()
            if (t == "services") sawServices = true
            if (sawServices && isServiceRef(t)) return FileFormat.LAMEDB
            if (t.startsWith("#EXTM3U") || t.startsWith("#EXTINF:")) return FileFormat.M3U
        }
        return FileFormat.TEXT
    }

    /** تحليل ملف lamedb — يعيد القنوات مع مواقع أسطرها الأصلية */
    fun parseLamedb(lines: List<String>): List<Channel> {
        val out = mutableListOf<Channel>()
        var i = 0
        // الوصول إلى قسم services
        while (i < lines.size && lines[i].trim() != "services") i++
        if (i >= lines.size) return out
        i++ // تجاوز سطر services
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line == "end") break
            if (!isServiceRef(line)) { i++; continue }
            val refLine = i
            val parts = line.split(":")
            val namespaceHex = if (parts.size > 6) parts[6] else ""
            val orbital = Satellites.orbitalFromNamespace(namespaceHex)
            val (satName, orbitalLabel) = if (orbital == null) {
                "قنوات أرضية" to ""
            } else {
                Satellites.nameFor(orbital) to Satellites.labelFor(orbital)
            }
            // الاسم في السطر التالي
            var nameLine = -1
            var name = ""
            if (i + 1 < lines.size) {
                val next = lines[i + 1]
                if (next.trim() != "end" && !isServiceRef(next.trim())) {
                    nameLine = i + 1
                    name = next.trim()
                }
            }
            // نهاية القناة: بداية المرجع التالي أو سطر end
            var j = if (nameLine >= 0) nameLine + 1 else refLine + 1
            while (j < lines.size) {
                val t = lines[j].trim()
                if (t == "end" || isServiceRef(t)) break
                j++
            }
            if (name.isNotEmpty()) {
                out.add(
                    Channel(
                        ref = line,
                        originalName = name,
                        satellite = satName,
                        orbitalLabel = orbitalLabel,
                        startLine = refLine,
                        endLine = j,
                        nameLine = nameLine
                    )
                )
            }
            i = j
        }
        return out
    }

    /** تحليل قائمة m3u */
    fun parseM3u(lines: List<String>): List<Channel> {
        val out = mutableListOf<Channel>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (!line.startsWith("#EXTINF:")) { i++; continue }
            val extinfLine = i
            // الاسم المعروض بعد آخر فاصلة
            val comma = line.lastIndexOf(',')
            var display = if (comma >= 0) line.substring(comma + 1).trim() else ""
            // tvg-name إن وجد
            val tvgName = Regex("tvg-name=\"([^\"]*)\"").find(line)?.groupValues?.getOrNull(1) ?: ""
            val group = Regex("group-title=\"([^\"]*)\"").find(line)?.groupValues?.getOrNull(1) ?: ""
            if (display.isEmpty()) display = tvgName
            // سطر الرابط التالي (أول سطر غير فارغ وليس تعليقاً)
            var j = i + 1
            while (j < lines.size && lines[j].isBlank()) j++
            val endLine = if (j < lines.size && !lines[j].trim().startsWith("#")) j + 1 else j
            if (display.isNotEmpty()) {
                val sat = Satellites.fromGroupTitle(group)
                out.add(
                    Channel(
                        ref = tvgName,
                        originalName = display,
                        satellite = sat,
                        orbitalLabel = "",
                        startLine = extinfLine,
                        endLine = endLine,
                        nameLine = extinfLine,
                        groupTitle = group
                    )
                )
            }
            i = endLine
        }
        return out
    }

    /** تحليل ملف نصي: قناة في كل سطر */
    fun parseText(lines: List<String>): List<Channel> {
        val out = mutableListOf<Channel>()
        for ((idx, raw) in lines.withIndex()) {
            val name = raw.trim()
            if (name.isEmpty() || name.startsWith("#")) continue
            out.add(
                Channel(
                    ref = "",
                    originalName = name,
                    satellite = "غير معروف",
                    orbitalLabel = "",
                    startLine = idx,
                    endLine = idx + 1,
                    nameLine = idx
                )
            )
        }
        return out
    }

    fun parse(lines: List<String>): Pair<FileFormat, List<Channel>> {
        return when (detectFormat(lines)) {
            FileFormat.LAMEDB -> FileFormat.LAMEDB to parseLamedb(lines)
            FileFormat.M3U -> FileFormat.M3U to parseM3u(lines)
            else -> FileFormat.TEXT to parseText(lines)
        }
    }
}
