package com.osama.channeleditor

/**
 * تعريب أسماء القنوات:
 * 1) قاموس للقنوات المشهورة (إنجليزي ← عربي)
 * 2) إصلاح النص العربي المشوّه بسبب الترميز الخاطئ
 * 3) تحويل لاتيني ← عربي احتياطي للأسماء غير المعروفة
 * 4) تنظيف الخط ليتوافق مع الريسيفر (حذف التشكيل والتطويل)
 */
object Arabizer {

    /** تطبيع الاسم للمطابقة: أحرف صغيرة وبدون مسافات أو رموز */
    fun normalize(name: String): String {
        val sb = StringBuilder()
        for (ch in name.lowercase()) {
            if (ch in 'a'..'z' || ch in '0'..'9' || ch in '؀'..'ۿ' || ch == 'ـ') sb.append(ch)
        }
        return sb.toString()
    }

    fun hasArabic(s: String): Boolean = s.any { it in '؀'..'ۿ' }

    // لاحقات الجودة التي تُحفظ كما هي بعد التعريب
    private val QUALITY_SUFFIX = Regex("(?i)\\s+(HD|FHD|UHD|4K|SD|\\+1|\\+2)$")

    private val NAMES: Map<String, String> = mapOf(
        // أخبار
        "aljazeera" to "الجزيرة",
        "aljazeeramubasher" to "الجزيرة مباشر",
        "aljazeeradocumentary" to "الجزيرة الوثائقية",
        "aljazeeraenglish" to "الجزيرة الإنجليزية",
        "alarabiya" to "العربية",
        "alhadath" to "الحدث",
        "skynewsarabia" to "سكاي نيوز عربية",
        "skynews" to "سكاي نيوز",
        "bbcarabic" to "بي بي سي عربي",
        "bbcnews" to "بي بي سي نيوز",
        "france24" to "فرانس 24",
        "france24arabic" to "فرانس 24 عربي",
        "rtarabic" to "روسيا اليوم",
        "alhurra" to "الحرة",
        "alalam" to "العالم",
        "almasirah" to "المسيرة",
        "almayadeen" to "الميادين",
        "almanar" to "المنار",
        "presstv" to "برس تي في",
        "euronews" to "يورونيوز",
        "cnn" to "سي إن إن",
        "trtarabic" to "تي آر تي عربي",
        "trtworld" to "تي آر تي العالمية",
        "dwarabic" to "دويتشه فيله عربي",
        "extranews" to "إكسترا نيوز",
        "alekhbariya" to "الإخبارية",
        "alarabiyaalhadath" to "العربية الحدث",
        // مصرية عامة
        "alnahar" to "النهار",
        "alnahardrama" to "النهار دراما",
        "alnaharcinema" to "النهار سينما",
        "alnaharone" to "النهار ون",
        "cbc" to "سي بي سي",
        "cbcdrama" to "سي بي سي دراما",
        "cbcsofra" to "سي بي سي سفرة",
        "cbcextra" to "سي بي سي إكسترا",
        "on" to "أون",
        "ontv" to "أون تي في",
        "ondrama" to "أون دراما",
        "dmc" to "دي إم سي",
        "dmcdrama" to "دي إم سي دراما",
        "alhayah" to "الحياة",
        "alhayat" to "الحياة",
        "alhayatdrama" to "الحياة دراما",
        "alhayat2" to "الحياة 2",
        "alhayatcinema" to "الحياة سينما",
        "alkahera" to "القاهرة",
        "alkaherawalnas" to "القاهرة والناس",
        "sadaelbalad" to "صدى البلد",
        "sadaelbaladdrama" to "صدى البلد دراما",
        "almihwar" to "المحور",
        "alnahar2" to "النهار 2",
        // إم بي سي
        "mbc1" to "إم بي سي 1",
        "mbc2" to "إم بي سي 2",
        "mbc3" to "إم بي سي 3",
        "mbc4" to "إم بي سي 4",
        "mbcaction" to "إم بي سي أكشن",
        "mbcdrama" to "إم بي سي دراما",
        "mbcmasr" to "إم بي سي مصر",
        "mbcmasr2" to "إم بي سي مصر 2",
        "mbcbollywood" to "إم بي سي بوليوود",
        "mbcmasrdrama" to "إم بي سي مصر دراما",
        // روتانا
        "rotanakhalijiah" to "روتانا خليجية",
        "rotanacinema" to "روتانا سينما",
        "rotanaclassic" to "روتانا كلاسيك",
        "rotanamusic" to "روتانا موسيقى",
        "rotanaaflam" to "روتانا أفلام",
        "rotanadrama" to "روتانا دراما",
        "rotanakids" to "روتانا كيدز",
        "rotanaclipt" to "روتانا كليب",
        // خليجية
        "abudhabitv" to "تلفزيون أبوظبي",
        "abudhabidrama" to "أبوظبي دراما",
        "abudhabialoula" to "أبوظبي الأولى",
        "dubaitv" to "تلفزيون دبي",
        "dubaione" to "دبي وان",
        "samadubai" to "سما دبي",
        "alain" to "العين",
        "sharjah" to "الشارقة",
        "ajman" to "عجمان",
        "kuwaittv" to "تلفزيون الكويت",
        "kuwait" to "الكويت",
        "sauditv" to "السعودية",
        "saudi1" to "السعودية 1",
        "saudi2" to "السعودية 2",
        "saudiarabia" to "السعودية",
        "qatartv" to "تلفزيون قطر",
        "bahraintv" to "تلفزيون البحرين",
        "omantv" to "تلفزيون عمان",
        "jordantv" to "التلفزيون الأردني",
        "aloula" to "الأولى",
        "2m" to "دوزيم",
        "2mmonde" to "دوزيم",
        "almaghribia" to "المغربية",
        "arryadia" to "الرياضية المغربية",
        "almaroc" to "المغرب",
        "lebanontv" to "تلفزيون لبنان",
        "lbci" to "إل بي سي",
        "aljadeed" to "الجديد",
        "mtvlebanon" to "إم تي في لبنان",
        "nbn" to "إن بي إن",
        "otvlebanon" to "أو تي في لبنان",
        "alsumaria" to "السومرية",
        "aliraqiya" to "العراقية",
        "alsharqiya" to "الشرقية",
        "alsharqiyanews" to "الشرقية نيوز",
        "rudaw" to "روداو",
        "kurdsat" to "كردسات",
        // يمنية
        "yementv" to "تلفزيون اليمن",
        "yementoday" to "اليمن اليوم",
        "alsaeeda" to "السعيدة",
        "adentv" to "تلفزيون عدن",
        "suhail" to "سهيل",
        "alymania" to "اليمانية",
        "belqees" to "بلقيس",
        "almahrah" to "المهرة",
        "hadramout" to "حضرموت",
        // رياضة
        "beinsports" to "بي إن سبورتس",
        "beinsports1" to "بي إن سبورتس 1",
        "beinsports2" to "بي إن سبورتس 2",
        "beinsports3" to "بي إن سبورتس 3",
        "beinsports4" to "بي إن سبورتس 4",
        "beinsports5" to "بي إن سبورتس 5",
        "beinsports6" to "بي إن سبورتس 6",
        "beinsportspremium1" to "بي إن سبورتس بريميوم 1",
        "beinsportspremium2" to "بي إن سبورتس بريميوم 2",
        "beinsportspremium3" to "بي إن سبورتس بريميوم 3",
        "ssc1" to "إس إس سي 1",
        "ssc2" to "إس إس سي 2",
        "ssc3" to "إس إس سي 3",
        "ssc4" to "إس إس سي 4",
        "ssc5" to "إس إس سي 5",
        "ssc6" to "إس إس سي 6",
        "ssc7" to "إس إس سي 7",
        "sscextra" to "إس إس سي إكسترا",
        "ssc1hd" to "إس إس سي 1",
        "abudhabisports" to "أبوظبي الرياضية",
        "abudhabisports1" to "أبوظبي الرياضية 1",
        "abudhabisports2" to "أبوظبي الرياضية 2",
        "dubaisports" to "دبي الرياضية",
        "dubaisports1" to "دبي الرياضية 1",
        "dubaisports2" to "دبي الرياضية 2",
        "dubaisports3" to "دبي الرياضية 3",
        "alkass" to "الكأس",
        "alkass1" to "الكأس 1",
        "alkass2" to "الكأس 2",
        "alkass3" to "الكأس 3",
        "alkass4" to "الكأس 4",
        "alkass5" to "الكأس 5",
        "alkass6" to "الكأس 6",
        "ontimesports" to "أون تايم سبورتس",
        "ontimesports1" to "أون تايم سبورتس 1",
        "ontimesports2" to "أون تايم سبورتس 2",
        "nilesport" to "نايل سبورت",
        "nilesports" to "نايل سبورت",
        "eurosport" to "يوروسبورت",
        "eurosport1" to "يوروسبورت 1",
        "eurosport2" to "يوروسبورت 2",
        "sharjahsports" to "الشارقة الرياضية",
        "kuwaitsports" to "الكويت الرياضية",
        "omansports" to "عمان الرياضية",
        "jordansports" to "الأردن الرياضية",
        "iraqsports" to "العراقية الرياضية",
        "alarabiya" to "العربية",
        "dubairacing" to "دبي ريسنج",
        "yarmouksport" to "اليرموك الرياضية",
        // أطفال
        "spacetoon" to "سبيستون",
        "majidkids" to "ماجد كيدز",
        "majid" to "ماجد",
        "cnarabic" to "كرتون نتورك بالعربية",
        "cartoonnetwork" to "كرتون نتورك",
        "jeemtv" to "جيم",
        "baraem" to "براعم",
        "ajyal" to "أجيال",
        "babytv" to "بيبي تي في",
        "disneychannel" to "ديزني",
        "disneyjunior" to "ديزني جونيور",
        "nickelodeon" to "نيكلوديون",
        "boomerang" to "بوميرانغ",
        "kokykids" to "كوكي كيدز",
        "noorkids" to "نور كيدز",
        "cn" to "كرتون نتورك",
        "toonavision" to "تونافيجن",
        // دينية
        "iqra" to "اقرأ",
        "almajd" to "المجد",
        "almajdquran" to "المجد قرآن",
        "alafasy" to "العفاسي",
        "alsunnah" to "السنة النبوية",
        "alquran" to "القرآن الكريم",
        "makkahlive" to "مكة مباشر",
        "madinahlive" to "المدينة مباشر",
        "alresalah" to "الرسالة",
        "alnas" to "الناس",
        "alfajr" to "الفجر",
        "noor" to "النور",
        "hudatv" to "الهدى",
        "peacetv" to "بيس تي في",
        "alsafa" to "الصفا",
        "wesaal" to "وصال",
        "alrahma" to "الرحمة",
        "alfath" to "الفتح",
        "alrahman" to "الرحمن",
        "alquds" to "القدس",
        "alaqsa" to "الأقصى",
        // أفلام ومسلسلات
        "zeeaflam" to "زي أفلام",
        "zeealwan" to "زي ألوان",
        "zeetv" to "زي تي في",
        "panoramafilm" to "بانوراما فيلم",
        "panoramadrama" to "بانوراما دراما",
        "panoramafood" to "بانوراما فود",
        "foxmovies" to "فوكس موفيز",
        "fox" to "فوكس",
        "warnertv" to "وارنر تي في",
        "starmovies" to "ستار موفيز",
        "starworld" to "ستار ورلد",
        "osn" to "أو إس إن",
        "hbo" to "إتش بي أو",
        "netflix" to "نتفليكس",
        "shahid" to "شاهد",
        "watchit" to "واتش إت",
        "bollywood" to "بوليوود",
        "filmy" to "فيلمي",
        "b4u" to "بي فور يو",
        "sonytv" to "سوني",
        "set" to "سوني",
        // موسيقى
        "melody" to "ميلودي",
        "mazzika" to "مزيكا",
        "nagham" to "نغم",
        "aghani" to "أغاني",
        "tarab" to "طرب",
        "rotanamousic" to "روتانا موسيقى",
        "mtv" to "إم تي في",
        "vh1" to "في إتش 1",
        // وثائقي
        "natgeo" to "ناشيونال جيوغرافيك",
        "nationalgeographic" to "ناشيونال جيوغرافيك",
        "natgeowild" to "ناشيونال جيوغرافيك وايلد",
        "discovery" to "ديسكفري",
        "discoveryscience" to "ديسكفري ساينس",
        "animalplanet" to "أنيمال بلانيت",
        "history" to "هيستوري",
        "dwdocumentary" to "دويتشه فيله وثائقي",
        // منوعات
        "alarab" to "العرب",
        "alaraby" to "العربي",
        "alarabytv" to "التلفزيون العربي",
        "aljazeera" to "الجزيرة",
        "niletv" to "نايل تي في",
        "nilecomedy" to "نايل كوميدي",
        "niledrama" to "نايل دراما",
        "nilelife" to "نايل لايف",
        "nilecinema" to "نايل سينما",
        "cairodrama" to "القاهرة دراما",
        "cairofilm" to "القاهرة فيلم",
        "cairocomedy" to "القاهرة كوميدي",
        "cairocinema" to "القاهرة سينما",
        "time" to "تايم",
        "timesport" to "تايم سبورت",
        "alnahar" to "النهار",
        "dubai" to "دبي",
        "abudhabi" to "أبوظبي",
        "alkhaleej" to "الخليج",
        "alkhaleejiah" to "الخليجية",
        "alsabah" to "الصباح",
        "alfajer" to "الفجر",
        "alwatan" to "الوطن",
        "alwatantv" to "تلفزيون الوطن",
        "royatv" to "رؤيا",
        "royadram" to "رؤيا دراما",
        "almamlaka" to "المملكة",
        "amman" to "عمان",
        "art" to "إيه آر تي",
        "artcinema" to "إيه آر تي سينما",
        "arthekayat" to "إيه آر تي حكايات",
        "art aflam" to "إيه آر تي أفلام",
        "lbc" to "إل بي سي",
        "lbcinternational" to "إل بي سي الدولية",
        "lbcnews" to "إل بي سي نيوز",
        "futuretv" to "المستقبل",
        "almanartv" to "المنار",
        "aljadeedtv" to "الجديد",
        "alaan" to "الآن",
        "alhurra" to "الحرة",
        "dw" to "دويتشه فيله",
        "tvtv" to "تي في",
        "tva" to "تي في إيه",
        "tv5monde" to "تي في 5 موند",
        "tv5" to "تي في 5",
        "france2" to "فرانس 2",
        "france3" to "فرانس 3",
        "france5" to "فرانس 5",
        "tf1" to "تي إف 1",
        "m6" to "إم 6",
        "canalplus" to "كانال بلس",
        "rai1" to "راي 1",
        "raiuno" to "راي أونو",
        "mediaset" to "ميدياست",
        "canale5" to "كانالي 5",
        "italia1" to "إيطاليا 1",
        "zdf" to "زد دي إف",
        "ard" to "إيه آر دي",
        "rtl" to "آر تي إل",
        "pro7" to "برو 7",
        "sat1" to "سات 1",
        "vox" to "فوكس",
        "kabel1" to "كابل 1",
        "rtl2" to "آر تي إل 2",
        "super" to "سوبر",
        "ntv" to "إن تي في",
        "ntvturkey" to "إن تي في تركيا",
        "atv" to "إيه تي في",
        "showtv" to "شو تي في",
        "kanald" to "كانال دي",
        "startv" to "ستار تي في",
        "trt1" to "تي آر تي 1",
        "trtspor" to "تي آر تي سبور",
        "trtbelgesel" to "تي آر تي بلجيسل",
        "a haber" to "إيه هابر",
        "a spor" to "إيه سبور",
        "aspor" to "إيه سبور",
        "beinsportsturk" to "بي إن سبورتس ترك",
        "lig" to "ليغ تي في",
        "tv8" to "تي في 8",
        "tv85" to "تي في 8.5",
        "kanal7" to "كانال 7",
        "kanal7avrupa" to "كانال 7 أوروبا",
        "beyaz" to "بياز",
        "tgrt" to "تي جي آر تي",
        "tgrthaber" to "تي جي آر تي خبر",
        "cnn turk" to "سي إن إن ترك",
        "ntv" to "إن تي في",
        "haberturk" to "خبر ترك",
        "tele1" to "تيلي 1",
        "halktv" to "هالك تي في",
        "krt" to "كي آر تي",
        "fox" to "فوكس",
        "fox" to "فوكس"
    )

    /** إصلاح نص عربي مشوّه بسبب قراءة UTF-8 كـ Latin-1 */
    fun repairMojibake(name: String): String? {
        if (!name.any { it == 'Ø' || it == 'Ù' || it == 'Ã' || it == 'â' || it == '€' }) return null
        val attempts = listOf(Charsets.UTF_8, charset("windows-1256"))
        for (cs in attempts) {
            try {
                val fixed = String(name.toByteArray(Charsets.ISO_8859_1), cs)
                if (hasArabic(fixed) && fixed.none { it == 'Ø' || it == 'Ù' }) return fixed
            } catch (_: Exception) {
            }
        }
        return null
    }

    /** تحويل لاتيني ← عربي مبسّط (احتياطي) */
    fun transliterate(latin: String): String {
        val s = latin.lowercase()
        val out = StringBuilder()
        var i = 0
        val digraphs = mapOf(
            "sh" to "ش", "ch" to "تش", "th" to "ث", "kh" to "خ", "gh" to "غ",
            "ph" to "ف", "dh" to "ذ", "zh" to "ج", "ou" to "و", "oo" to "و",
            "ee" to "ي", "ai" to "اي", "ay" to "اي", "ei" to "اي", "au" to "او",
            "ck" to "ك", "ss" to "س", "ll" to "ل", "tt" to "ت", "rr" to "ر",
            "mm" to "م", "nn" to "ن", "bb" to "ب", "dd" to "د", "ff" to "ف",
            "gg" to "ج", "jj" to "ج", "zz" to "ز", "cc" to "ك"
        )
        val single = mapOf(
            'a' to "ا", 'b' to "ب", 'c' to "ك", 'd' to "د", 'e' to "ا",
            'f' to "ف", 'g' to "ج", 'h' to "ه", 'i' to "ي", 'j' to "ج",
            'k' to "ك", 'l' to "ل", 'm' to "م", 'n' to "ن", 'o' to "و",
            'p' to "ب", 'q' to "ق", 'r' to "ر", 's' to "س", 't' to "ت",
            'u' to "و", 'v' to "ف", 'w' to "و", 'x' to "كس", 'y' to "ي", 'z' to "ز"
        )
        while (i < s.length) {
            val ch = s[i]
            if (ch in '0'..'9' || ch == ' ' || ch == '-' || ch == '+' || ch == '.') {
                out.append(ch); i++; continue
            }
            if (i + 1 < s.length) {
                val two = s.substring(i, i + 2)
                val d = digraphs[two]
                if (d != null) { out.append(d); i += 2; continue }
            }
            val one = single[ch]
            if (one != null) out.append(one)
            i++
        }
        return out.toString().trim()
    }

    /** تنظيف الاسم ليتوافق مع خط الريسيفر */
    fun cleanForReceiver(name: String, stripTashkeel: Boolean, simplifyAlef: Boolean): String {
        var s = name.trim()
        // إزالة محارف التحكم والمسافات غير المرئية
        s = s.filter { it.code >= 32 || it == '\n' }
        if (stripTashkeel) {
            // حذف التطويل والتشكيل
            s = s.replace("ـ", "")
            val diacritics = Regex("[ً-ٕٓ-ٰٟ]")
            s = diacritics.replace(s, "")
            s = s.replace("ّ", "")
        }
        if (simplifyAlef) {
            s = s.replace(Regex("[أإآٱ]"), "ا")
        }
        // توحيد المسافات
        s = s.replace(Regex("\\s+"), " ").trim()
        return s
    }

    /**
     * تعريب اسم قناة واحدة.
     * يعيد Pair(الاسم المعرب، هل تم التعريب، هل هو تحويل لاتيني)
     */
    fun arabize(rawName: String): Triple<String, Boolean, Boolean> {
        var name = rawName.trim()
        if (name.isEmpty()) return Triple(name, false, false)

        // إصلاح الترميز المشوّه أولاً
        repairMojibake(name)?.let { name = it }

        // الاسم عربي أصلاً: يبقى كما هو
        if (hasArabic(name)) return Triple(name, false, false)

        // فصل لاحقة الجودة (HD / 4K ...)
        val suffixMatch = QUALITY_SUFFIX.find(name)
        val suffix = suffixMatch?.value?.trim() ?: ""
        val base = if (suffix.isNotEmpty()) name.substring(0, suffixMatch!!.range.first).trim() else name

        // مطابقة القاموس
        val key = normalize(base)
        NAMES[key]?.let { return Triple(if (suffix.isEmpty()) it else "$it $suffix", true, false) }

        // مطابقة بدون كلمة TV / Channel في النهاية
        val withoutTv = normalize(base)
            .removeSuffix("tv").removeSuffix("channel").removeSuffix("tvchannel")
        if (withoutTv != key) {
            NAMES[withoutTv]?.let { return Triple(if (suffix.isEmpty()) it else "$it $suffix", true, false) }
        }

        // تحويل لاتيني احتياطي
        val tr = transliterate(base)
        if (tr.isNotEmpty() && hasArabic(tr)) {
            return Triple(if (suffix.isEmpty()) tr else "$tr $suffix", true, true)
        }

        return Triple(name, false, false)
    }
}
