package com.seventeenpi.ui.components

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Theme (dark navy or light) and app language. Saved on this phone; screens redraw at once. */
object Appearance {
    /** Code, name in its own script, English name, written right to left. */
    data class Language(val code: String, val native: String, val english: String, val rtl: Boolean = false)

    val LANGUAGES = listOf(
        Language("en", "English", "English"),
        Language("hi", "हिन्दी", "Hindi"),
        Language("ur", "اردو", "Urdu", rtl = true),
        Language("bn", "বাংলা", "Bangla"),
        Language("te", "తెలుగు", "Telugu"),
        Language("ta", "தமிழ்", "Tamil"),
        Language("kn", "ಕನ್ನಡ", "Kannada"),
        Language("mr", "मराठी", "Marathi"),
        Language("gu", "ગુજરાતી", "Gujarati"),
        Language("ml", "മലയാളം", "Malayalam"),
        Language("pa", "ਪੰਜਾਬੀ", "Punjabi"),
        Language("or", "ଓଡ଼ିଆ", "Odia"),
    )

    var light by mutableStateOf(false)
        private set
    var lang by mutableStateOf("en")
        private set
    val hindi: Boolean get() = lang == "hi"
    val rtl: Boolean get() = LANGUAGES.firstOrNull { it.code == lang }?.rtl == true

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("appearance", Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        val p = prefs(ctx)
        light = p.getBoolean("light", false)
        val saved = p.getString("lang", null) ?: if (p.getBoolean("hindi", false)) "hi" else "en"
        lang = if (LANGUAGES.any { it.code == saved }) saved else "en"
        com.seventeenpi.ui.i18n.Lang.prepare(ctx, lang)
    }

    fun setLight(ctx: Context, on: Boolean) { light = on; prefs(ctx).edit().putBoolean("light", on).apply() }
    fun setLanguage(ctx: Context, code: String) {
        if (LANGUAGES.none { it.code == code }) return
        com.seventeenpi.ui.i18n.Lang.prepare(ctx, code)
        lang = code
        prefs(ctx).edit().putString("lang", code).putBoolean("hindi", code == "hi").apply()
    }
    fun setHindi(ctx: Context, on: Boolean) = setLanguage(ctx, if (on) "hi" else "en")
}
