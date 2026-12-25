package com.seventeenpi.engine.learn

/** One skill course, loaded from `assets/learn/<id>/course.md` plus its chapter files. */
data class Course(
    val id: String,
    val title: String,
    val category: String,
    val level: String,
    val hours: Int,
    val color: Long,
    val icon: String,
    val summary: String,
    val featured: Boolean,
    /** Sections of course.md: Introduction, What you will learn, Who should learn this, Skills you will gain, Final project. */
    val sections: Map<String, List<Block>>,
    val chapters: List<Chapter>,
) {
    val introduction: List<Block> get() = sections["Introduction"].orEmpty()
    val project: List<Block> get() = sections["Final project"].orEmpty()
    fun bullets(section: String): List<String> = sections[section].orEmpty().filterIsInstance<Block.Bullets>().flatMap { it.items }
    val totalMinutes: Int get() = chapters.sumOf { it.minutes }
    fun chapter(id: String): Chapter? = chapters.firstOrNull { it.id == id }
    fun next(id: String): Chapter? = chapters.indexOfFirst { it.id == id }.let { if (it >= 0) chapters.getOrNull(it + 1) else null }
    fun previous(id: String): Chapter? = chapters.indexOfFirst { it.id == id }.let { if (it > 0) chapters[it - 1] else null }

    /** Final exam: questions taken in turn from every chapter quiz, so it covers the whole course. */
    fun finalExam(max: Int = 15): List<Question> {
        val pools = chapters.map { it.quiz.toMutableList() }.filter { it.isNotEmpty() }
        val out = mutableListOf<Question>()
        var i = 0
        while (out.size < max && pools.any { it.isNotEmpty() }) {
            val pool = pools[i % pools.size]
            if (pool.isNotEmpty()) out += pool.removeAt(pool.size - 1) // last questions are usually the harder ones
            i++
        }
        return out
    }
}

data class Chapter(
    val id: String,
    val courseId: String,
    val part: Int,
    val title: String,
    val minutes: Int,
    val blocks: List<Block>,
    val quiz: List<Question>,
) {
    val partName: String get() = PARTS.getOrElse(part - 1) { "Part $part" }
    val plainText: String by lazy { blocks.joinToString("\n") { it.text } }

    companion object {
        val PARTS = listOf("Part 1 – Foundation", "Part 2 – Beginner", "Part 3 – Intermediate", "Part 4 – Advanced", "Part 5 – Professional Practice")
    }
}

/** A multiple-choice question with exactly one correct option. */
data class Question(val prompt: String, val options: List<String>, val correct: Int, val explanation: String)

/** Book content, parsed from a small Markdown subset (rendered by the app). */
sealed interface Block {
    val text: String
    data class Heading(val level: Int, override val text: String) : Block
    data class Paragraph(override val text: String) : Block
    data class Bullets(val items: List<String>) : Block { override val text get() = items.joinToString("\n") }
    data class Numbered(val items: List<String>) : Block { override val text get() = items.joinToString("\n") }
    /** "> Note: ..." style call-out. kind = note | tip | warning | example | hindi */
    data class Callout(val kind: String, override val text: String) : Block
    data class Table(val header: List<String>, val rows: List<List<String>>) : Block {
        override val text get() = (listOf(header) + rows).joinToString("\n") { it.joinToString(" | ") }
    }
    data class Code(override val text: String) : Block
}
