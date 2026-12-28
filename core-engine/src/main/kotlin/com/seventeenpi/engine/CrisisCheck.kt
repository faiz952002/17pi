package com.seventeenpi.engine

/**
 * Shows crisis help at once, before (and whatever) the AI answers, when a message speaks of suicide or self-harm.
 * Errs on the side of showing help: a wrong match only adds a helpline card.
 */
object CrisisCheck {
    private val phrases = listOf(
        "suicide", "kill myself", "end my life", "want to die", "self harm", "self-harm", "hurt myself", "cut myself",
        "no reason to live", "better off dead",
        "khudkushi", "aatmahatya", "atmahatya", "mar jana", "marna chahta", "marna chahti", "mar jaun", "jeena nahi", "jina nahi",
        "zindagi khatam", "apne aap ko nuksan",
        "आत्महत्या", "खुदकुशी", "मरना चाहता", "मरना चाहती", "मर जाना", "जीना नहीं",
    )

    fun needsHelp(text: String): Boolean {
        val t = text.lowercase().replace(Regex("\\s+"), " ")
        return phrases.any { it in t }
    }

    const val HELP = "Tele-MANAS 14416 (free, 24×7, India) · Emergency 112"
}
