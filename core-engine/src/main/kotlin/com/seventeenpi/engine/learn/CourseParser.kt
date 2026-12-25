package com.seventeenpi.engine.learn

/**
 * Parses course and chapter files.
 *
 * File = header lines `key: value`, a line `---`, then Markdown. A chapter may end with `## Quiz`:
 * ```
 * Q: Question text
 * - wrong option
 * * correct option
 * - wrong option
 * > Why the answer is right.
 * ```
 */
object CourseParser {

    class FormatException(message: String) : IllegalArgumentException(message)

    fun parseCourse(id: String, courseFile: String, chapterFiles: List<Pair<String, String>>): Course {
        val (h, body) = split(courseFile, "$id/course.md")
        val sections = LinkedHashMap<String, List<Block>>()
        var name: String? = null
        val buf = StringBuilder()
        fun flush() { name?.let { sections[it] = parseBlocks(buf.toString()) }; buf.clear() }
        for (line in body.lines()) {
            if (line.startsWith("## ")) { flush(); name = line.removePrefix("## ").trim() } else buf.appendLine(line)
        }
        flush()
        val chapters = chapterFiles.sortedBy { it.first }.map { (file, text) -> parseChapter(id, file.substringAfterLast('/').removeSuffix(".md"), text) }
        return Course(
            id = id,
            title = h.req("title", id),
            category = h.req("category", id),
            level = h["level"] ?: "Beginner",
            hours = h["hours"]?.toIntOrNull() ?: 0,
            color = parseColor(h["color"]),
            icon = h["icon"] ?: "school",
            summary = h.req("summary", id),
            featured = h["featured"] == "true",
            sections = sections,
            chapters = chapters,
        )
    }

    fun parseChapter(courseId: String, chapterId: String, text: String): Chapter {
        val where = "$courseId/$chapterId"
        val (h, body) = split(text, where)
        val idx = body.lines().indexOfFirst { it.trim().equals("## Quiz", ignoreCase = true) }
        val lines = body.lines()
        val content = if (idx >= 0) lines.subList(0, idx).joinToString("\n") else body
        val quiz = if (idx >= 0) parseQuiz(lines.subList(idx + 1, lines.size), where) else emptyList()
        return Chapter(
            id = chapterId, courseId = courseId,
            part = h["part"]?.toIntOrNull()?.coerceIn(1, 5) ?: 1,
            title = h.req("title", where),
            minutes = h["minutes"]?.toIntOrNull() ?: 10,
            blocks = parseBlocks(content),
            quiz = quiz,
        )
    }

    fun parseQuiz(lines: List<String>, where: String = "quiz"): List<Question> {
        val out = mutableListOf<Question>()
        var prompt: String? = null
        val options = mutableListOf<String>()
        var correct = -1
        var expl = StringBuilder()
        fun flush() {
            val p = prompt ?: return
            if (options.size < 2) throw FormatException("$where: question \"$p\" needs at least 2 options")
            if (correct < 0) throw FormatException("$where: question \"$p\" has no correct option (mark it with *)")
            out += Question(p, options.toList(), correct, expl.toString().trim())
            prompt = null; options.clear(); correct = -1; expl = StringBuilder()
        }
        for (raw in lines) {
            val line = raw.trim()
            when {
                line.isEmpty() -> Unit
                line.startsWith("Q:") -> { flush(); prompt = line.removePrefix("Q:").trim() }
                line.startsWith("* ") && prompt != null -> {
                    if (correct >= 0) throw FormatException("$where: question \"$prompt\" has two correct options")
                    correct = options.size; options += line.removePrefix("* ").trim()
                }
                line.startsWith("- ") && prompt != null -> options += line.removePrefix("- ").trim()
                line.startsWith(">") && prompt != null -> expl.append(line.removePrefix(">").trim()).append(' ')
                else -> throw FormatException("$where: unexpected quiz line: $line")
            }
        }
        flush()
        return out
    }

    /** Markdown subset: #..#### headings, paragraphs, - bullets, 1. numbers, > callouts, | tables |, ``` code. */
    fun parseBlocks(md: String): List<Block> {
        val out = mutableListOf<Block>()
        val lines = md.lines()
        var i = 0
        val para = StringBuilder()
        fun flushPara() { if (para.isNotBlank()) out += Block.Paragraph(para.toString().trim().replace(Regex("\\s+"), " ")); para.clear() }
        while (i < lines.size) {
            val line = lines[i]
            val t = line.trim()
            when {
                t.isEmpty() -> { flushPara(); i++ }
                t.startsWith("```") -> {
                    flushPara()
                    val code = StringBuilder(); i++
                    while (i < lines.size && !lines[i].trim().startsWith("```")) { code.appendLine(lines[i]); i++ }
                    out += Block.Code(code.toString().trimEnd()); i++
                }
                t.startsWith("#") -> {
                    flushPara()
                    val level = t.takeWhile { it == '#' }.length.coerceIn(1, 4)
                    out += Block.Heading(level, t.drop(level).trim()); i++
                }
                t.startsWith("- ") -> {
                    flushPara()
                    val items = mutableListOf<String>()
                    while (i < lines.size && lines[i].trim().startsWith("- ")) { items += lines[i].trim().removePrefix("- ").trim(); i++ }
                    out += Block.Bullets(items)
                }
                Regex("^\\d+[.)] ").containsMatchIn(t) -> {
                    flushPara()
                    val items = mutableListOf<String>()
                    while (i < lines.size && Regex("^\\d+[.)] ").containsMatchIn(lines[i].trim())) {
                        items += lines[i].trim().replaceFirst(Regex("^\\d+[.)] "), ""); i++
                    }
                    out += Block.Numbered(items)
                }
                t.startsWith(">") -> {
                    flushPara()
                    val sb = StringBuilder()
                    while (i < lines.size && lines[i].trim().startsWith(">")) { sb.append(lines[i].trim().removePrefix(">").trim()).append(' '); i++ }
                    val raw = sb.toString().trim()
                    val m = Regex("^(Note|Tip|Warning|Example|Hindi|Expert tip|Common mistake|Remember):\\s*", RegexOption.IGNORE_CASE).find(raw)
                    val kind = m?.groupValues?.get(1)?.lowercase()?.replace(' ', '_') ?: "note"
                    out += Block.Callout(kind, if (m != null) raw.substring(m.range.last + 1) else raw)
                }
                t.startsWith("|") -> {
                    flushPara()
                    val rows = mutableListOf<List<String>>()
                    while (i < lines.size && lines[i].trim().startsWith("|")) {
                        val cells = lines[i].trim().trim('|').split('|').map { it.trim() }
                        if (!cells.all { it.matches(Regex(":?-{2,}:?")) }) rows += cells
                        i++
                    }
                    if (rows.isNotEmpty()) out += Block.Table(rows.first(), rows.drop(1))
                }
                else -> { para.append(t).append(' '); i++ }
            }
        }
        flushPara()
        return out
    }

    private fun split(text: String, where: String): Pair<Map<String, String>, String> {
        val lines = text.replace("\r\n", "\n").lines()
        val sep = lines.indexOfFirst { it.trim() == "---" }
        if (sep < 0) throw FormatException("$where: missing '---' after the header")
        val header = lines.subList(0, sep).filter { it.isNotBlank() }.associate {
            val k = it.substringBefore(':', "").trim()
            if (k.isEmpty()) throw FormatException("$where: bad header line: $it")
            k to it.substringAfter(':').trim()
        }
        return header to lines.subList(sep + 1, lines.size).joinToString("\n")
    }

    private fun Map<String, String>.req(key: String, where: String) = this[key]?.takeIf { it.isNotBlank() } ?: throw FormatException("$where: missing '$key'")

    private fun parseColor(s: String?): Long {
        val hex = s?.removePrefix("#")?.takeIf { it.length == 6 } ?: return 0xFF1A73E8
        return 0xFF000000 or hex.toLong(16)
    }
}
