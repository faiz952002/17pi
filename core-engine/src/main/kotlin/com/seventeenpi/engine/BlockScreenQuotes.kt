package com.seventeenpi.engine

/** 17π's own short lines for the block screen (written for 17π). The person can set their own instead. */
object BlockScreenQuotes {
    val builtIn: List<String> = listOf(
        "This urge will pass. You are stronger than it.\nYe pal guzar jayega. Aap isse zyada mazboot ho.",
        "Every time you walk away, you get stronger.\nHar baar peeche hatne se aap aur mazboot bante ho.",
        "Do something good for future you right now.\nAbhi kuch aisa karo jiske liye kal aap shukriya kaho.",
        "Breathe in slowly. Drink water. Take a short walk.\nDheere saans lo. Paani piyo. Thoda tehlo.",
        "Your goals matter more than this moment.\nAapke goals is pal se zyada keemti hain.",
    )

    /** One line per day of the year, so it changes daily but stays the same within a day. */
    fun forDay(dayOfYear: Int, custom: String?): String =
        custom?.trim()?.takeIf { it.isNotEmpty() } ?: builtIn[Math.floorMod(dayOfYear, builtIn.size)]
}
