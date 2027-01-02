package com.seventeenpi

import android.app.Application
import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.seventeenpi.data.db.ActivityKind
import com.seventeenpi.data.db.ActivityRow
import com.seventeenpi.data.db.ExpenseEntity
import com.seventeenpi.data.db.HabitEntity
import com.seventeenpi.data.db.JournalEntity
import com.seventeenpi.data.db.LifeGoalEntity
import com.seventeenpi.data.db.MilestoneEntity
import com.seventeenpi.data.db.TaskEntity
import com.seventeenpi.engine.growth.Days
import com.seventeenpi.engine.growth.Recurrence
import com.seventeenpi.feature.growth.DevelopmentContent
import com.seventeenpi.feature.growth.GrowthNav
import com.seventeenpi.feature.growth.GrowthUi
import com.seventeenpi.feature.growth.life.Life
import com.seventeenpi.feature.growth.life.LifeData
import com.seventeenpi.feature.growth.life.LifeViewModel
import com.seventeenpi.ui.theme.SeventeenPiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.time.LocalDate

/**
 * Personal Development module screens render with recorded-looking data (test data only, built here) and with no
 * data; logs screenshots. The app itself never shows invented numbers.
 */
@RunWith(AndroidJUnit4::class)
class LifeScreensTest {
    @get:Rule val rule = createComposeRule()
    private val vm by lazy { LifeViewModel(ApplicationProvider.getApplicationContext<Application>()) }
    private val today = LocalDate.now().toEpochDay()

    private val sample = LifeData(
        today = today,
        habits = listOf(
            HabitEntity(1, "Read 10 pages", "Learning", false, Days.EVERY_DAY, 21 * 60, today - 20, null),
            HabitEntity(2, "No phone in bed", "Health", true, Days.EVERY_DAY, null, today - 20, null),
        ),
        habitChecks = mapOf(1L to (today - 6..today).toSet(), 2L to setOf(today - 1, today - 2, today - 4)),
        tasks = listOf(TaskEntity(1, "Finish report", 2, today, today, 10 * 60, Recurrence.NONE.name, false, 0, false)),
        journal = listOf(JournalEntity(1, today - 1, "Flows", "Shipped", "", "Family", "Gym", 4, "", 0)),
        lifeGoals = listOf(LifeGoalEntity(1, "Run 5 km", "Health", "MONTH", "Feel stronger", today + 20, today - 5, null)),
        milestones = listOf(MilestoneEntity(1, 1, "Run 1 km", today - 2), MilestoneEntity(2, 1, "Run 3 km", null)),
        expenses = listOf(ExpenseEntity(1, today, 25_000, "Food", "lunch")),
        activities = listOf(ActivityRow(ActivityKind.FOCUS.name, "Pomodoro", today, 50), ActivityRow(ActivityKind.WORKOUT.name, "Walk · 2.0 km", today - 1, 30)),
    )

    @Test fun hubWithData() {
        rule.setContent { SeventeenPiTheme { DevelopmentContent(GrowthUi(), GrowthNav({}, {}, {}, {}), life = sample) } }
        rule.onNodeWithText("Finish report", substring = true).assertExists()
        shot("hub_data")
    }

    @Test fun habits() = page("habits") { Life.habits(sample, vm) {} }.also { rule.onNodeWithText("Read 10 pages").assertExists() }
    @Test fun productivity() = page("productivity") { Life.productivity(sample, vm, {}, {}) }.also { rule.onNodeWithText("Finish report").assertExists() }
    @Test fun goals() = page("goals") { Life.goals(sample, vm, {}, {}, {}) }.also { rule.onNodeWithText("Run 5 km").assertExists() }
    @Test fun money() = page("money") { Life.money(sample, vm, {}, {}) }.also { rule.onNodeWithText("This month", substring = true).assertExists() }
    @Test fun analytics() = page("analytics") { Life.analytics(sample, null, {}) }.also { rule.onNodeWithText("Growth score", substring = true).assertExists() }
    @Test fun fitness() = page("fitness") { Life.fitness(sample, vm, {}, {}) }.also { rule.onNodeWithText("Water").assertExists() }
    @Test fun mind() = page("mind") { Life.mind(sample, vm, {}, {}, {}, {}, {}, {}, {}) }.also { rule.onNodeWithText("Memory training").performScrollTo().assertExists() }
    @Test fun learning() = page("learning") { Life.learning(sample, vm, {}, {}, {}, {}) }.also { rule.onNodeWithText("Reading tracker").assertExists() }
    @Test fun journal() = page("journal") { Life.journal(sample, vm) {} }.also { rule.onNodeWithText("What did I learn today?").assertExists() }
    @Test fun challenges() = page("challenges") { Life.challenges(sample, vm) {} }.also { rule.onNodeWithText("7-day reading").performScrollTo().assertExists() }
    @Test fun career() = page("career") { Life.career(sample, vm, {}, {}, {}) }.also { rule.onNodeWithText("Software developer").performScrollTo().assertExists() }
    @Test fun character() = page("character") { Life.people(true, sample, vm, {}, {}, {}, {}) }.also { rule.onNodeWithText("Today's reflection").assertExists() }
    @Test fun coach() = page("coach") { Life.coach(sample, vm, {}, {}) }.also { rule.onNodeWithText("AI Life Coach").assertExists() }
    @Test fun settings() = page("settings") { Life.settings(sample, vm) {} }.also { rule.onNodeWithText("Daily targets").assertExists() }
    @Test fun emptyStatesRender() = page("analytics_empty") { Life.analytics(LifeData(), null, {}) }.also { rule.onNodeWithText("Growth score: —").assertExists() }

    @Test fun homeScreen() {
        val opened = mutableListOf<String>()
        fun n(k: String): () -> Unit = { opened += k }
        val homeNav = com.seventeenpi.feature.home.HomeNav(n("premium"), n("alerts"), n("focus"), n("plan"), n("progress"), n("all"), { opened += "cat:$it" }, n("community"),
            n("apps"), n("websites"), n("shorts"), n("images"), n("more"))
        val sched = listOf(com.seventeenpi.engine.BlockSchedule(1, "Morning Study", 6 * 60, 8 * 60))
        rule.setContent { SeventeenPiTheme { com.seventeenpi.feature.home.HomeScreen(sample, sched, 1, homeNav) } }
        rule.onNodeWithText("Focus Timer").assertExists()
        rule.onNodeWithText("Finish report").assertExists() // the timed task today comes first
        shot("home")
        rule.onNodeWithText("Start").performClick()
        rule.onNodeWithText("Financial").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        rule.onNodeWithText("Go Premium").performScrollTo().performClick()
        org.junit.Assert.assertEquals(listOf("focus", "cat:money", "premium"), opened)
    }

    @Test fun hindiAndLightTheme() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        com.seventeenpi.ui.components.Appearance.setHindi(ctx, true)
        com.seventeenpi.ui.components.Appearance.setLight(ctx, true)
        try {
            rule.setContent { SeventeenPiTheme { DevelopmentContent(GrowthUi(), GrowthNav({}, {}, {}, {}), life = sample) } }
            rule.onNodeWithText("व्यक्तिगत विकास").assertExists()
            rule.onNodeWithText("आदत ट्रैकर").performScrollTo().assertExists()
            shot("hub_hindi_light")
        } finally {
            com.seventeenpi.ui.components.Appearance.setHindi(ctx, false)
            com.seventeenpi.ui.components.Appearance.setLight(ctx, false)
        }
    }

    @Test fun hindiCoversWholeApp() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        com.seventeenpi.ui.components.Appearance.setHindi(ctx, true)
        try {
            val tr: (String) -> String = { com.seventeenpi.ui.i18n.tr(it) }
            org.junit.Assert.assertEquals("लोकप्रिय श्रेणियाँ", tr("Popular Category"))
            org.junit.Assert.assertEquals("नेतृत्व की बुनियादी बातें", tr("Leadership basics"))
            org.junit.Assert.assertEquals("आज आप 25m बढ़े", tr("You grew 25m today"))
            org.junit.Assert.assertEquals("कदम 2 / 5", tr("Step 2 of 5"))
            org.junit.Assert.assertEquals("Diligent", tr("Diligent"))   // English vocabulary words stay English
            org.junit.Assert.assertEquals("some user text", tr("some user text"))
        } finally { com.seventeenpi.ui.components.Appearance.setHindi(ctx, false) }
    }

    @Test fun urduRightToLeft() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        com.seventeenpi.ui.components.Appearance.setLanguage(ctx, "ur")
        try {
            rule.setContent {
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl) {
                    SeventeenPiTheme { DevelopmentContent(GrowthUi(), GrowthNav({}, {}, {}, {}), life = sample) }
                }
            }
            rule.onNodeWithText("ذاتی ترقی").assertExists()
            shot("hub_urdu")
        } finally { com.seventeenpi.ui.components.Appearance.setLanguage(ctx, "en") }
    }

    @Test fun otherLanguagesLoadFromAssets() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val A = com.seventeenpi.ui.components.Appearance
        try {
            A.setLanguage(ctx, "ur")
            val tr: (String) -> String = { com.seventeenpi.ui.i18n.tr(it) }
            org.junit.Assert.assertTrue(A.rtl)
            org.junit.Assert.assertEquals("اعداد و شمار", tr("Statistics"))
            org.junit.Assert.assertEquals("قدم 2 از 5", tr("Step 2 of 5"))
            org.junit.Assert.assertEquals("some user text", tr("some user text"))
            for (code in A.LANGUAGES.map { it.code }.filter { it != "en" && it != "hi" }) {
                val text = ctx.assets.open("i18n/$code.tsv").bufferedReader().use { it.readText() }
                val d = com.seventeenpi.ui.i18n.Lang.parse(text)
                org.junit.Assert.assertTrue("$code has too few lines: ${d.exact.size}", d.exact.size > 1500)
            }
        } finally { A.setLanguage(ctx, "en") }
    }

    @Test fun journalLockShowsLockedCard() {
        rule.setContent { SeventeenPiTheme { com.seventeenpi.feature.growth.life.LockedJournal(locked = true, onBack = {}) { androidx.compose.material3.Text("SECRET") } } }
        // emulators usually have no screen lock: then the journal opens (cannot lock without one)
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        if (com.seventeenpi.feature.growth.life.JournalLock.canLock(ctx)) rule.onNodeWithText("Your journal is locked").assertExists()
        else rule.onNodeWithText("SECRET").assertExists()
    }

    @Test fun sosScreenOpens() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        androidx.test.core.app.ActivityScenario.launch<com.seventeenpi.feature.growth.SosActivity>(com.seventeenpi.feature.growth.SosActivity.intent(ctx)).use { s ->
            s.onActivity { a -> assert(!a.isFinishing) }
        }
    }

    @Test fun sessionAndWorkoutStart() {
        rule.setContent { SeventeenPiTheme { Life.session("ground", sample, vm) {} } }
        rule.onNodeWithText("Begin").performClick()
        rule.onNodeWithText("Step 1 of", substring = true).assertExists()
        shot("session")
    }

    private fun page(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent { SeventeenPiTheme { content() } }
        rule.waitForIdle()
        shot(name)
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
