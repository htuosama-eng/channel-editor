package com.osama.channeleditor

/**
 * ملفات .bin لرسيفرات Sunplus — صيغة db15S
 * (ملفات القنوات الشهرية: داكي، فانيلا، أوميجا، ستار نت، تايجر...)
 *
 * البنية المثبتة بالفحص:
 * - ترويسة 28 بايت: "db15S" ثم عدّادات (LE u32):
 *   [8]=عدد الترددات، [12]=عدد قنوات التلفزيون، [16]=عدد قنوات الراديو،
 *   [20]=عدد الأقمار، [24]=ثابت 2590
 * - جدول الأقمار: سجل 32 أو 36 بايت، يبدأ بـ 0x02، الاسم windows-1256
 *   مع تطويل، الموقع المداري u32 عند +20، والعلامة 16 26 68 29 عند +24
 * - جدول الترددات: سجل 36 بايت (الاسم + التردد MHz عند +16)
 * - جدول القنوات: سجل 92 بايت يبدأ بـ 11 01 (تلفزيون) أو 11 02 (راديو)،
 *   والاسم حقل 32 بايت عند +2: إما أحادي البايت (ASCII أو windows-1256،
 *   والأسماء العربية تبدأ ببايت 0x02) أو UTF-16LE
 * - قسم القنوات في نهاية الملف: يبدأ عند (حجم الملف - (تلفزيون+راديو) × 92)
 */
object BinParser {

    const val RECORD_SIZE = 92
    const val NAME_FIELD = 32
    const val NAME_OFFSET = 2

    private val MAGIC = "db15S".toByteArray(Charsets.US_ASCII)
    private val SAT_MARKER = byteArrayOf(0x16, 0x26, 0x68, 0x29)

    data class DecodedName(val text: String, val utf16: Boolean)
    data class BinFile(
        val channels: List<Channel>,
        val satellites: List<String>,
        val tvCount: Int,
        val radioCount: Int,
        val bytes: ByteArray
    )

    fun isBin(bytes: ByteArray): Boolean =
        bytes.size >= 28 && bytes.copyOfRange(0, 5).contentEquals(MAGIC)

    fun u32le(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)

    fun writeU32le(b: ByteArray, off: Int, value: Int) {
        b[off] = (value and 0xFF).toByte()
        b[off + 1] = ((value ushr 8) and 0xFF).toByte()
        b[off + 2] = ((value ushr 16) and 0xFF).toByte()
        b[off + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    /** هل حقل الاسم مخزّن UTF-16LE؟ (حرف + بايت 0x00 متناوباً) */
    private fun isUtf16(field: ByteArray): Boolean {
        var pairs = 0
        for (i in 0 until NAME_FIELD step 2) {
            val lo = field[i].toInt() and 0xFF
            val hi = field[i + 1].toInt() and 0xFF
            if (lo == 0 && hi == 0) continue
            if (hi != 0 || lo == 0 || lo >= 0x80) return false
            pairs++
        }
        return pairs >= 2
    }

    /** فك اسم قناة من حقل 32 بايت */
    fun decodeName(field: ByteArray): DecodedName {
        if (isUtf16(field)) {
            val end = (0 until NAME_FIELD step 2).firstOrNull {
                field[it] == 0.toByte() && field[it + 1] == 0.toByte()
            } ?: NAME_FIELD
            var text = String(field.copyOfRange(0, end), Charsets.UTF_16LE).trim()
            // أسماء UTF-16LE تبدأ ببادئة 0x11 0x00 في الملف — تُزال للعرض
            if (text.startsWith('\u0011')) text = text.substring(1)
            return DecodedName(text, true)
        }
        // أحادي البايت: إزالة الأصفار اللاحقة وبادئة 0x02 للأسماء العربية
        var raw = field
        val nul = raw.indexOf(0.toByte())
        if (nul >= 0) raw = raw.copyOfRange(0, nul)
        if (raw.isNotEmpty() && raw[0] == 0x02.toByte()) raw = raw.copyOfRange(1, raw.size)
        val text = try {
            String(raw, Charset.forName("windows-1256")).trim()
        } catch (_: Exception) {
            String(raw, Charsets.US_ASCII).trim()
        }
        return DecodedName(text, false)
    }

    /** هل النص اسم معقول لقناة؟ (يستبعد الإيجابيات الكاذبة عند المسح) */
    private fun plausibleName(field: ByteArray): Boolean {
        val d = decodeName(field)
        val t = d.text
        if (t.isEmpty() || t.length > 30) return false
        // لا رموز تحكم داخل الاسم
        if (t.any { it.code < 0x20 }) return false
        return true
    }

    /**
     * ترميز اسم جديد في حقل 32 بايت بنفس ترميز الاسم الأصلي.
     * الأسماء العربية أحادية البايت تُكتب ببادئة 0x02 كما في الملف الأصلي.
     */
    fun encodeName(text: String, utf16: Boolean): ByteArray {
        val field = ByteArray(NAME_FIELD)
        if (utf16) {
            // بادئة 0x11 0x00 كما في الملف الأصلي، ثم الاسم UTF-16LE (15 حرفاً كحد أقصى)
            val b = text.take(15).toByteArray(Charsets.UTF_16LE)
            field[0] = 0x11
            field[1] = 0x00
            b.copyInto(field, 2, 0, minOf(b.size, NAME_FIELD - 2))
        } else {
            val isArabic = text.any { it in '\u0600'..'\u06FF' }
            val raw: ByteArray = if (isArabic) {
                val b = try {
                    text.toByteArray(Charset.forName("windows-1256"))
                } catch (_: Exception) {
                    text.toByteArray(Charsets.US_ASCII)
                }
                val use = if (b.size > NAME_FIELD - 1) b.copyOf(NAME_FIELD - 1) else b
                byteArrayOf(0x02) + use
            } else {
                text.toByteArray(Charsets.US_ASCII)
            }
            val use = if (raw.size > NAME_FIELD) raw.copyOf(NAME_FIELD) else raw
            use.copyInto(field)
        }
        return field
    }

    /** قراءة أسماء الأقمار من جدول الأقمار (عبر العلامة 16 26 68 29) */
    fun parseSatellites(bytes: ByteArray): List<String> {
        val out = LinkedHashMap<Int, String>()
        var i = 0
        while (i + 4 <= bytes.size) {
            if (bytes[i] == SAT_MARKER[0] && bytes[i + 1] == SAT_MARKER[1] &&
                bytes[i + 2] == SAT_MARKER[2] && bytes[i + 3] == SAT_MARKER[3]
            ) {
                val start = i - 24
                if (start >= 0 && bytes[start] == 0x02.toByte()) {
                    val orbital = u32le(bytes, start + 20)
                    val nameField = bytes.copyOfRange(start + 1, start + 17)
                    val name = try {
                        String(nameField, Charset.forName("windows-1256"))
                            .replace("ـ", "").trim()
                            .split(0.toChar())[0].trim()
                    } catch (_: Exception) { "" }
                    if (orbital in 1..3600 && name.length >= 3) {
                        out.putIfAbsent(orbital, name)
                    }
                }
                i += 4
            } else {
                i++
            }
        }
        return out.values.toList()
    }

    /** بداية قسم القنوات: من العدّادات، مع تحقق، ثم مسح احتياطي */
    private fun channelSectionStart(bytes: ByteArray, tv: Int, radio: Int): Int {
        val total = tv + radio
        if (total > 0) {
            val start = bytes.size - total * RECORD_SIZE
            if (start >= 28 && start + RECORD_SIZE <= bytes.size) {
                val p0 = bytes[start].toInt() and 0xFF
                val p1 = bytes[start + 1].toInt() and 0xFF
                val p2 = bytes[start + RECORD_SIZE].toInt() and 0xFF
                if (p0 == 0x11 && (p1 == 0x01 || p1 == 0x02) &&
                    plausibleName(bytes.copyOfRange(start + NAME_OFFSET, start + NAME_OFFSET + NAME_FIELD)) &&
                    p2 == 0x11
                ) {
                    return start
                }
            }
        }
        // احتياطي: أطول سلسلة سجلات متتالية بفارق 92 بايت
        var bestStart = -1
        var bestLen = 0
        var i = 0
        while (i + RECORD_SIZE <= bytes.size) {
            val p0 = bytes[i].toInt() and 0xFF
            val p1 = bytes[i + 1].toInt() and 0xFF
            if (p0 == 0x11 && (p1 == 0x01 || p1 == 0x02) &&
                plausibleName(bytes.copyOfRange(i + NAME_OFFSET, i + NAME_OFFSET + NAME_FIELD))
            ) {
                var len = 1
                var j = i + RECORD_SIZE
                while (j + RECORD_SIZE <= bytes.size) {
                    val q0 = bytes[j].toInt() and 0xFF
                    val q1 = bytes[j + 1].toInt() and 0xFF
                    if (q0 != 0x11 || (q1 != 0x01 && q1 != 0x02)) break
                    if (!plausibleName(bytes.copyOfRange(j + NAME_OFFSET, j + NAME_OFFSET + NAME_FIELD))) break
                    len++
                    j += RECORD_SIZE
                }
                if (len >= 3 && len > bestLen) {
                    bestLen = len
                    bestStart = i
                    i = j
                } else {
                    i++
                }
            } else {
                i++
            }
        }
        return bestStart
    }

    /** تحليل ملف .bin كامل — يعيد null إن لم يكن ملف قنوات Sunplus صالحاً */
    fun parse(bytes: ByteArray): BinFile? {
        if (!isBin(bytes)) return null
        val tv = u32le(bytes, 12)
        val radio = u32le(bytes, 16)
        if (tv <= 0 || tv > 20000 || radio < 0 || radio > 5000) return null
        val start = channelSectionStart(bytes, tv, radio)
        if (start < 0) return null
        val satellites = parseSatellites(bytes)
        val satName = if (satellites.size == 1) satellites[0] else "كل الأقمار"
        val channels = mutableListOf<Channel>()
        val total = tv + radio
        var off = start
        var read = 0
        while (read < total && off + RECORD_SIZE <= bytes.size) {
            val p0 = bytes[off].toInt() and 0xFF
            val p1 = bytes[off + 1].toInt() and 0xFF
            if (p0 != 0x11 || (p1 != 0x01 && p1 != 0x02)) break
            val field = bytes.copyOfRange(off + NAME_OFFSET, off + NAME_OFFSET + NAME_FIELD)
            val decoded = decodeName(field)
            if (decoded.text.isNotEmpty()) {
                channels.add(
                    Channel(
                        ref = "",
                        originalName = decoded.text,
                        satellite = satName,
                        orbitalLabel = "",
                        startLine = -1,
                        endLine = -1,
                        nameLine = -1,
                        binOffset = off,
                        binUtf16 = decoded.utf16,
                        binIsRadio = p1 == 0x02
                    )
                )
            }
            off += RECORD_SIZE
            read++
        }
        if (channels.isEmpty()) return null
        return BinFile(channels, satellites, tv, radio, bytes)
    }
}
