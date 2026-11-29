package com.osama.channeleditor

import java.nio.charset.Charset

/**
 * ملفات .bin لرسيفرات Sunplus — صيغة db15S
 * (ملفات القنوات الشهرية: داكي، فانيلا، أوميجا، ستار نت، تايجر، رد لاين...)
 *
 * البنية المثبتة بالفحص على 42 ملفاً حقيقياً:
 * - الترويسة 28 بايت (إن وجدت): "db15S" ثم عدّادات (LE u32):
 *   [8]=عدد الترددات، [12]=عدد قنوات التلفزيون، [16]=عدد قنوات الراديو،
 *   [20]=عدد الأقمار، [24]=ثابت 2590. بعض الملفات (المنيو الذهبي) بلا
 *   ترويسة db15S — عدّاداتها غير موثوقة ولا تُحدَّث عند التصدير.
 * - جدول الأقمار: يبدأ بـ 0x02، الاسم ISO-8859-6 أو UTF-8 مع تطويل،
 *   الموقع المداري u32 عند +20، والعلامة 16 26 68 29 عند +24.
 * - جدول القنوات: سجل = [علامة][01 تلفزيون / 02 راديو][اسم 32 بايت][ذيل]،
 *   والاسم يبدأ عند +2. حجم السجل والعلامة يختلفان حسب موديل الرسيفر
 *   (يُكتشفان تلقائياً بمسح أطول سلسلة سجلات تنتهي بنهاية الملف):
 *   88/0x01: أوميجا، ستار نت، فانيلا الجديد، المنيو الرمادي والذهبي
 *   92/0x11: داكي DK-1506g — 92/0x01: فانيلا القديم، HSP_V3_EG
 *   96: مالتي ستريم 1، HSP_V3_JD — 100: مالتي ستريم 2
 *   104: مالتي ستريم 3، رد لاين — 120: مالتي ستريم 4
 * - ترميز الأسماء: الأسماء العربية أحادية البايت بـ ISO-8859-6
 *   (ليست windows-1256 — فهي تُظهر الأسماء مشوّهة)، وبعضها UTF-16LE
 *   (بادئة 11 00)، وملفات رد لاين UTF-8. حقل الاسم قد يبدأ ببايت
 *   أو أكثر من بايتات العلامة (< 0x20) تُزال عند العرض.
 * - ملفات الكومبو (DK_Combo، HSP_Combo، 2507l، RedLine القديم) لها
 *   بنية مختلفة ولا يدعمها هذا الإصدار بعد.
 */
object BinParser {

    const val NAME_FIELD = 32
    const val NAME_OFFSET = 2

    private val MAGIC = "db15S".toByteArray(Charsets.US_ASCII)
    private val SAT_MARKER = byteArrayOf(0x16, 0x26, 0x68, 0x29)
    private val ARABIC_CHARSET = Charset.forName("ISO-8859-6")
    private val STRIDES = intArrayOf(88, 92, 96, 100, 104, 120)
    private val MARKERS = intArrayOf(0x01, 0x11)

    data class DecodedName(val text: String, val utf16: Boolean, val utf8: Boolean)
    data class Layout(val count: Int, val stride: Int, val marker: Int, val start: Int)
    data class BinFile(
        val channels: List<Channel>,
        val satellites: List<String>,
        val tvCount: Int,
        val radioCount: Int,
        val bytes: ByteArray,
        val stride: Int,
        val marker: Int,
        val headerTrusted: Boolean,
        val headerTv: Int,
        val headerRadio: Int,
        val fileIsUtf8: Boolean
    )

    fun isBin(bytes: ByteArray): Boolean =
        bytes.size >= 28 &&
            (bytes.copyOfRange(0, 5).contentEquals(MAGIC) || detectLayout(bytes) != null)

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

    /**
     * اكتشاف تخطيط سجلات القنوات: أطول سلسلة سجلات متتالية
     * (علامة + نوع 01/02) تنتهي تماماً بنهاية الملف.
     * يعيد null إن لم توجد سلسلة من 3 سجلات على الأقل.
     */
    fun detectLayout(bytes: ByteArray): Layout? {
        var best: Layout? = null
        for (stride in STRIDES) {
            for (marker in MARKERS) {
                var n = 0
                var pos = bytes.size - stride
                while (pos >= 0 &&
                    (bytes[pos].toInt() and 0xFF) == marker &&
                    (bytes[pos + 1].toInt() and 0xFF) in 1..2
                ) {
                    n++
                    pos -= stride
                }
                if (n >= 3 && (best == null || n > best.count)) {
                    best = Layout(n, stride, marker, pos + stride)
                }
            }
        }
        return best
    }

    /** هل حقل الاسم مخزّن UTF-16LE؟ أسماء UTF-16LE في هذه الملفات
     * تبدأ دائماً ببادئة 11 00 — وهذا هو الكشف الموثوق، لأن فحص
     * التناوب (حرف + 0x00) يفشل مع الحروف العربية UTF-16LE
     * (بايتها العالي 0x06 لا 0x00)، فيُقرأ الاسم العربي المُعاد
     * ترميزه خطأً عند إعادة التحليل. */
    private fun isUtf16(field: ByteArray): Boolean {
        if (field.size >= 2 && field[0] == 0x11.toByte() && field[1] == 0.toByte()) return true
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

    /** فك اسم أحادي البايت: جرّب UTF-8 أولاً (رد لاين)، ثم ISO-8859-6 */
    private fun decodeSingleByte(raw: ByteArray): DecodedName {
        var b = raw
        val nul = b.indexOf(0.toByte())
        if (nul >= 0) b = b.copyOfRange(0, nul)
        // إزالة كل بايتات العلامة في بداية الحقل (< 0x20)
        var start = 0
        while (start < b.size && (b[start].toInt() and 0xFF) < 0x20) start++
        if (start > 0) b = b.copyOfRange(start, b.size)
        if (b.isEmpty()) return DecodedName("", false, false)
        // UTF-8 صالح؟ (أسماء رد لاين العربية UTF-8؛ أسماء ISO-8859-6
        // العربية تفشل في فك UTF-8 الصارم فتسقط للفرع التالي)
        try {
            val text = String(b, Charsets.UTF_8)
            if (text.none { it.code < 0x20 || it == '\uFFFD' }) {
                val hasNonAscii = text.any { it.code >= 0x80 }
                return DecodedName(text.trim(), false, hasNonAscii)
            }
        } catch (_: Exception) {
            // ليس UTF-8 — أكمل إلى ISO-8859-6
        }
        val text = try {
            String(b, ARABIC_CHARSET)
        } catch (_: Exception) {
            String(b, Charsets.US_ASCII)
        }
        // تنظيف: إزالة رموز التحكم وعلامة الاستبدال من البايتات غير المعرّفة
        val clean = text.filter { it.code >= 0x20 && it != '\uFFFD' }.trim()
        return DecodedName(clean, false, false)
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
            val clean = text.filter { it.code >= 0x20 && it != '\uFFFD' }.trim()
            return DecodedName(clean, true, false)
        }
        return decodeSingleByte(field)
    }

    /**
     * ترميز اسم جديد في حقل 32 بايت بنفس ترميز الملف.
     * utf16: بادئة 0x11 0x00 ثم UTF-16LE (15 حرفاً كحد أقصى).
     * utf8 (رد لاين): UTF-8 بلا بادئة، مع قصّ عند حدود الحروف ليتسع في 32 بايتاً.
     * غير ذلك: الأسماء العربية بـ ISO-8859-6 مع بادئة 0x02، واللاتينية ASCII.
     */
    fun encodeName(text: String, utf16: Boolean, utf8: Boolean): ByteArray {
        val field = ByteArray(NAME_FIELD)
        if (utf16) {
            val b = text.take(15).toByteArray(Charsets.UTF_16LE)
            field[0] = 0x11
            field[1] = 0x00
            b.copyInto(field, 2, 0, minOf(b.size, NAME_FIELD - 2))
        } else if (utf8) {
            // قصّ حسب البايتات مع عدم كسر حرف متعدد البايتات
            var used = 0
            var end = 0
            for (ch in text) {
                val bl = ch.toString().toByteArray(Charsets.UTF_8).size
                if (used + bl > NAME_FIELD) break
                used += bl
                end++
            }
            val b = text.take(end).toByteArray(Charsets.UTF_8)
            b.copyInto(field, 0, 0, minOf(b.size, NAME_FIELD))
        } else {
            val isArabic = text.any { it in '\u0600'..'\u06FF' }
            val raw: ByteArray = if (isArabic) {
                val b = try {
                    text.toByteArray(ARABIC_CHARSET)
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
                    val name = decodeSingleByte(nameField).text
                        .replace("ـ", "").trim()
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

    /** تحليل ملف .bin كامل — يعيد null إن لم يكن ملف قنوات Sunplus صالحاً */
    fun parse(bytes: ByteArray): BinFile? {
        val layout = detectLayout(bytes) ?: return null
        val hasMagic = bytes.size >= 28 && bytes.copyOfRange(0, 5).contentEquals(MAGIC)
        val headerTv = if (hasMagic) u32le(bytes, 12) else -1
        val headerRadio = if (hasMagic) u32le(bytes, 16) else -1
        // الترويسة موثوقة فقط إن كانت db15S وعدّاداتها تطابق السلسلة المكتشفة
        val headerTrusted = hasMagic && headerTv + headerRadio == layout.count
        val satellites = parseSatellites(bytes)
        val satName = if (satellites.size == 1) satellites[0] else "كل الأقمار"
        val channels = mutableListOf<Channel>()
        var fileIsUtf8 = false
        var tvCount = 0
        var radioCount = 0
        var off = layout.start
        var read = 0
        while (read < layout.count && off + layout.stride <= bytes.size) {
            val p0 = bytes[off].toInt() and 0xFF
            val p1 = bytes[off + 1].toInt() and 0xFF
            if (p0 != layout.marker || (p1 != 0x01 && p1 != 0x02)) break
            val isRadio = p1 == 0x02
            if (isRadio) radioCount++ else tvCount++
            val field = bytes.copyOfRange(off + NAME_OFFSET, off + NAME_OFFSET + NAME_FIELD)
            val decoded = decodeName(field)
            if (decoded.utf8) fileIsUtf8 = true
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
                        binIsRadio = isRadio
                    )
                )
            }
            off += layout.stride
            read++
        }
        if (channels.isEmpty()) return null
        return BinFile(
            channels, satellites, tvCount, radioCount, bytes,
            layout.stride, layout.marker, headerTrusted,
            headerTv, headerRadio, fileIsUtf8
        )
    }
}
