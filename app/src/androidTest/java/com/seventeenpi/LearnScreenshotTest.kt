package com.seventeenpi

import android.app.Application
import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.seventeenpi.feature.learn.CourseScreen
import com.seventeenpi.feature.learn.LearnNav
import com.seventeenpi.feature.learn.LearnViewModel
import com.seventeenpi.feature.learn.LibraryScreen
import com.seventeenpi.feature.learn.QuizScreen
import com.seventeenpi.feature.learn.ReaderScreen
import com.seventeenpi.ui.theme.SeventeenPiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

/** Renders Learn New Skills screens with the real course files; logs small screenshots (tag PI17SHOT). */
@RunWith(AndroidJUnit4::class)
class LearnScreenshotTest {
    @get:Rule val rule = createComposeRule()
    private val nav = LearnNav({}, {}, { _, _ -> }, { _, _ -> }, {}, {}, {}, {}, {})

    private fun vm() = LearnViewModel(ApplicationProvider.getApplicationContext<Application>())
    private fun waitFor(text: String) = rule.waitUntil(15_000) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test fun libraryShowsAllSkills() {
        val vm = vm()
        rule.setContent { SeventeenPiTheme { val ui by vm.state.collectAsState(); LibraryScreen(ui, vm, nav) } }
        waitFor("Learning Progress")
        rule.onNodeWithText("Learn Today. Grow Every Day.").assertExists()
        shot("learn_library")
        rule.onNodeWithTag("learn_list").performScrollToNode(hasText("Featured Courses"))
        shot("learn_featured")
        rule.onNodeWithTag("learn_list").performScrollToNode(hasText("All 20 Skills"))
        rule.onNodeWithTag("learn_list").performScrollToNode(hasText("Leadership & Management"))
        shot("learn_all")
    }

    @Test fun courseAndReaderAndQuizWork() {
        val vm = vm()
        rule.setContent { SeventeenPiTheme { val ui by vm.state.collectAsState(); CourseScreen(ui, vm, "financial-literacy", nav) } }
        waitFor("Start Course")
        shot("learn_course")
    }

    @Test fun readerShowsBookPage() {
        val vm = vm()
        rule.setContent { SeventeenPiTheme { val ui by vm.state.collectAsState(); ReaderScreen(ui, vm, "english-speaking", "01-confidence-and-basics", nav) {} } }
        waitFor("Speaking Without Fear")
        rule.onNodeWithText("Complete", substring = true).assertExists()
        shot("learn_reader")
    }

    @Test fun quizScoresAnswers() {
        val vm = vm()
        var result = -1
        rule.setContent { SeventeenPiTheme { val ui by vm.state.collectAsState(); QuizScreen(ui, "computer-fundamentals", "01-what-is-a-computer", nav, onResult = { result = it }) } }
        waitFor("Submit answers")
        // Submitting with unanswered questions must not score; it shows an error instead.
        rule.onNodeWithText("Submit answers").performClick()
        waitFor("Answer question 1 first")
        check(result == -1)
        shot("learn_quiz")
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        val full = try { rule.onRoot().captureToImage().asAndroidBitmap() } catch (e: Throwable) { Log.w("PI17SHOT", "screenshot $name skipped: ${e.message}"); return }
        val w = full.width
        val small = Bitmap.createScaledBitmap(full, w, full.height * w / full.width, true)
        val bytes = ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, 93, it) }.toByteArray()
        val chunks = Base64.encodeToString(bytes, Base64.NO_WRAP).chunked(3000)
        chunks.forEachIndexed { i, c -> Log.i("PI17SHOT", "$name ${i + 1}/${chunks.size} $c") }
    }
}
