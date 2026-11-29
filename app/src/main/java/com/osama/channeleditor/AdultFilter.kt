package com.osama.channeleditor

/** حذف القنوات الإباحية / للكبار من قائمة القنوات */
object AdultFilter {

    // كلمات تُطابق ككلمة كاملة (قصيرة وقد تظهر داخل كلمات بريئة مثل Essex)
    private val WHOLE_WORDS = setOf(
        "xxx", "sex", "porn", "milf", "anal", "nude", "naked",
        "bdsm", "fetish", "hardcore", "softcore", "strip", "escort",
        "sexy", "erotic", "erotica", "xhamster", "pornhub", "brazzers",
        "redlight", "playboy", "hustler", "penthouse", "private", "dorcel",
        "onlyfans", "babes", "porno", "sexo", "adult", "adults"
    )

    // كلمات تُطابق كجزء من الاسم
    private val SUBSTRINGS = listOf(
        "porn", "xxx", "adult", "erotic", "playboy", "hustler",
        "redlight", "red light", "blue movie", "xhamster", "pornhub",
        "brazzers", "onlyfans", "dorcel", "18+", "18 +",
        "اباح", "إباح", "اباحي", "إباحي", "اباحية", "إباحية",
        "للكبار", "للبالغين", "للبالغين فقط", "للكبار فقط",
        "جنس", "سكس", "سكسى", "سكسي", "عاري", "عارية", "اباحيه"
    )

    /** هل اسم القناة يدل على محتوى للكبار؟ */
    fun isAdult(name: String): Boolean {
        val lower = name.lowercase()
        // مطابقة كلمات كاملة
        val words = lower.split(Regex("[^a-z0-9؀-ۿ]+")).filter { it.isNotEmpty() }
        for (w in words) {
            if (w in WHOLE_WORDS) return true
        }
        // مطابقة أجزاء
        for (s in SUBSTRINGS) {
            if (lower.contains(s)) return true
        }
        // عربي: كلمة "جنس" أو "سكس" كجزء من كلمة أطول مثل "الجنس"
        return false
    }
}
