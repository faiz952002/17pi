package com.seventeenpi.engine

import com.seventeenpi.engine.learn.CourseParser
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the real course files shipped in the Android app: all 20 parse, quizzes are valid, no placeholders. */
class LearnContentTest {
    private val root = File("../app/src/main/assets/learn")

    @Test fun allCoursesAreCompleteAndValid() {
        assertTrue("missing ${root.absolutePath}", root.isDirectory)
        val dirs = root.listFiles { f -> f.isDirectory }!!.sortedBy { it.name }
        val ids = File(root, "index.txt").readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        assertEquals("index.txt lists every course folder", dirs.map { it.name }.toSet(), ids.toSet())
        assertEquals(20, ids.size)
        val banned = Regex("lorem ipsum|coming soon|content will be added", RegexOption.IGNORE_CASE)
        val markers = Regex("\\bTODO\\b|\\bTBD\\b") // case-sensitive: Hindi "todo" (break) is fine
        for (id in ids) {
            val dir = File(root, id)
            val chapters = dir.listFiles { f -> f.name != "course.md" && f.name.endsWith(".md") }!!.map { it.name to it.readText() }
            val c = CourseParser.parseCourse(id, File(dir, "course.md").readText(), chapters)
            for (s in listOf("Introduction", "What you will learn", "Who should learn this", "Skills you will gain", "Final project")) {
                assertTrue("$id: section '$s'", c.sections[s].orEmpty().isNotEmpty())
            }
            assertTrue("$id: at least 2 chapters", c.chapters.size >= 2)
            for (ch in c.chapters) {
                assertTrue("$id/${ch.id}: at least 5 quiz questions", ch.quiz.size >= 5)
                assertTrue("$id/${ch.id}: real article (${ch.plainText.length} chars)", ch.plainText.length >= 2500)
                for (h in listOf("Learning objectives", "Summary", "Key points", "Practice")) {
                    assertTrue("$id/${ch.id}: has '$h'", ch.blocks.any { it.text.contains(h, ignoreCase = true) })
                }
            }
            val all = File(dir, "course.md").readText() + chapters.joinToString { it.second }
            assertFalse("$id: placeholder text", banned.containsMatchIn(all) || markers.containsMatchIn(all))
        }
    }
}
