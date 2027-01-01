package com.seventeenpi.ui.i18n

import android.content.Context

/**
 * Languages other than English and Hindi: assets/i18n/<code>.tsv, one line each, English TAB translation.
 * A line starting with "~" is a template: {0}, {1} stand for the parts that change (numbers, names).
 * "\n" in a line is a new line. Text not in the file stays in English.
 */
object Lang {
    class Dict(val exact: Map<String, String>, templates: List<Pair<String, String>>) {
        private class T(val re: Regex, val order: List<Int>, val out: String)
        private val tpl: List<T> = templates.mapNotNull { (en, out) ->
            runCatching {
                val order = ArrayList<Int>(); val p = StringBuilder(); var last = 0
                Regex("""\{(\d+)\}""").findAll(en).forEach { m ->
                    if (last < m.range.first) p.append(Regex.escape(en.substring(last, m.range.first)))
                    p.append("(.+?)"); order.add(m.groupValues[1].toInt()); last = m.range.last + 1
                }
                if (last < en.length) p.append(Regex.escape(en.substring(last)))
                T(Regex(p.toString(), RegexOption.DOT_MATCHES_ALL), order, out)
            }.getOrNull()
        }
        private val cache = HashMap<String, String>()

        fun of(text: String): String {
            exact[text]?.let { return it }
            synchronized(cache) { cache[text]?.let { return it } }
            var out = text
            if (text.isNotBlank() && text.length < 600) for (t in tpl) {
                val m = t.re.matchEntire(text) ?: continue
                var r = t.out
                t.order.forEachIndexed { i, n -> val part = m.groupValues[i + 1]; r = r.replace("{$n}", exact[part] ?: part) }
                out = r; break
            }
            synchronized(cache) { if (cache.size > 4000) cache.clear(); cache[text] = out }
            return out
        }
    }

    private val dicts = HashMap<String, Dict>()

    fun parse(tsv: String): Dict {
        val exact = HashMap<String, String>(4096); val tpl = ArrayList<Pair<String, String>>()
        tsv.lineSequence().forEach { raw ->
            if (raw.isBlank() || raw.startsWith("#")) return@forEach
            val tab = raw.indexOf('\t'); if (tab <= 0) return@forEach
            var en = raw.substring(0, tab).replace("\\n", "\n"); val out = raw.substring(tab + 1).replace("\\n", "\n")
            if (out.isBlank()) return@forEach
            if (en.startsWith("~")) { en = en.substring(1); tpl.add(en to out) } else exact[en] = out
        }
        return Dict(exact, tpl)
    }

    /** Reads the language file once (about 150 KB). */
    fun prepare(ctx: Context, code: String) {
        if (code == "en" || code == "hi") return
        synchronized(dicts) {
            if (dicts.containsKey(code)) return
            val d = runCatching { ctx.applicationContext.assets.open("i18n/$code.tsv").bufferedReader().use { parse(it.readText()) } }.getOrElse { Dict(emptyMap(), emptyList()) }
            dicts[code] = d
        }
    }

    fun of(code: String, text: String): String = synchronized(dicts) { dicts[code] }?.of(text) ?: text
}
