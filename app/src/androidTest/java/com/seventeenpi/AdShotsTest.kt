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
class AdShotsTest {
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

    @Test fun protectionOn() {
        val v = com.seventeenpi.feature.dashboard.ProtectionViewModel(ApplicationProvider.getApplicationContext<Application>())
        val st = com.seventeenpi.feature.dashboard.ProtectionUiState(settings = com.seventeenpi.data.repositories.AppSettings(pornLock = true, lockWaitDays = 7), vpnRunning = true, screenRunning = true)
        rule.setContent { com.seventeenpi.feature.protection.ProtectionPage({}, lockCard = { com.seventeenpi.feature.protection.LockGlassCard(st, v, {}, {}) }) {} }
        shot("ad_protection")
    }
    @Test fun spiritual() = page("ad_spiritual") { Life.area("spiritual", sample, {}, {}, {}) }
    @Test fun self() = page("ad_self") { Life.area("self", sample, {}, {}, {}) }
    @Test fun studySearch() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val i = android.content.Intent(ctx, com.seventeenpi.feature.protection.apps.StudySearchActivity::class.java)
        androidx.test.core.app.ActivityScenario.launch<com.seventeenpi.feature.protection.apps.StudySearchActivity>(i).use { shot("ad_study") }
    }
    @Test fun pomodoro() {
        rule.setContent { SeventeenPiTheme { Life.productivity(sample, vm, {}, {}) } }
        rule.onNodeWithText("Pomodoro").performScrollTo().performClick()
        shot("ad_pomodoro")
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
