package com.osama.channeleditor

/**
 * أسماء الأقمار من الموقع المداري.
 * الموقع يُحفظ بوحدة 0.1 درجة: موجب = شرق، سالب = غرب.
 * مثال: نايل سات 7.0 غرب = -70 ، هوت بيرد 13.0 شرق = 130
 */
object Satellites {

    private val NAMES = mapOf(
        -70 to "نايل سات",
        -80 to "يوتلسات 8 غرب",
        -50 to "يوتلسات 5 غرب",
        -30 to "ثور",
        -8 to "ثور",
        -15 to "تيلستار 15 غرب",
        -300 to "هيسباسات",
        -310 to "هيسباسات",
        10 to "يوتلسات 1 شرق",
        90 to "يوتلسات 9 شرق",
        130 to "هوت بيرد",
        160 to "يوتلسات 16 شرق",
        192 to "أسترا 19.2",
        235 to "أسترا 23.5",
        260 to "عرب سات (بدر)",
        282 to "أسترا 28.2",
        330 to "يوتلسات 33 شرق",
        360 to "يوتلسات 36 شرق",
        390 to "هيلاس سات",
        420 to "ترك سات",
        450 to "إنتلسات 45 شرق",
        480 to "أسترا 4.8",
        520 to "تركمان عالم",
        530 to "إكسبرس 53 شرق",
        570 to "إن إس إس 57 شرق",
        600 to "إنتلسات 60 شرق",
        685 to "إنتلسات 68.5 شرق",
        700 to "أبس 70 شرق",
        705 to "يوتلسات 70 شرق",
        750 to "أبس 75 شرق",
        800 to "إكسبرس 80 شرق",
        850 to "إنتلسات 85 شرق",
        900 to "أسترا 90 شرق",
        950 to "إن إس إس 95 شرق",
        190 to "بلغاريا سات",
        210 to "ترك سات 21 شرق",
        250 to "يوتلسات 25 شرق",
        3100 to "هيسباسات",
        280 to "أسترا 28 شرق"
    )

    /** اسم القمر من الموقع المداري بوحدة 0.1 درجة (موجب شرق / سالب غرب) */
    fun nameFor(orbitalTenths: Int): String {
        NAMES[orbitalTenths]?.let { return it }
        // أقرب قمر معروف ضمن درجة واحدة
        var best: Map.Entry<Int, String>? = null
        var bestDiff = Int.MAX_VALUE
        for (e in NAMES) {
            val d = kotlin.math.abs(e.key - orbitalTenths)
            if (d < bestDiff) { bestDiff = d; best = e }
        }
        if (best != null && bestDiff <= 10) return best.value
        return if (orbitalTenths >= 0) {
            "قمر ${orbitalTenths / 10.0}° شرق"
        } else {
            "قمر ${-orbitalTenths / 10.0}° غرب"
        }
    }

    /** نص الموقع مثل "7.0°W" أو "13.0°E" */
    fun labelFor(orbitalTenths: Int): String {
        val abs = kotlin.math.abs(orbitalTenths) / 10.0
        return if (orbitalTenths >= 0) "${abs}°E" else "${abs}°W"
    }

    /**
     * من namespace في lamedb إلى الموقع المداري.
     * namespace = (الموقع << 16) حيث الموقع بوحدة 0.1 درجة:
     * 0..1800 = شرق، 1801..3599 = غرب (3600 - القيمة).
     */
    fun orbitalFromNamespace(namespaceHex: String): Int? {
        val ns = namespaceHex.toLongOrNull(16) ?: return null
        val orbital = ((ns shr 16) and 0xFFFF).toInt()
        if (orbital == 0) return null
        return if (orbital <= 1800) orbital else -(3600 - orbital)
    }

    /** تخمين القمر من نص group-title في ملف m3u */
    fun fromGroupTitle(group: String): String {
        val g = group.lowercase()
        return when {
            "nile" in g -> "نايل سات"
            "arab" in g || "badr" in g -> "عرب سات (بدر)"
            "hotbird" in g || "hot bird" in g -> "هوت بيرد"
            "astra" in g -> "أسترا"
            "turk" in g -> "ترك سات"
            "hellas" in g -> "هيلاس سات"
            "thor" in g -> "ثور"
            "hispa" in g -> "هيسباسات"
            "eutelsat" in g -> "يوتلسات"
            "express" in g -> "إكسبرس"
            "intelsat" in g -> "إنتلسات"
            "yamal" in g -> "يامال"
            group.isNotBlank() -> group
            else -> "غير معروف"
        }
    }
}
