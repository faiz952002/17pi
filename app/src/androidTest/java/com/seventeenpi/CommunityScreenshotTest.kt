package com.seventeenpi

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.seventeenpi.core.community.FeedMode
import com.seventeenpi.core.community.Post
import com.seventeenpi.core.community.Reaction
import com.seventeenpi.core.community.Topic
import com.seventeenpi.core.community.Visibility
import com.seventeenpi.feature.community.CommunityNav
import com.seventeenpi.feature.community.FeedTabs
import com.seventeenpi.feature.community.Header
import com.seventeenpi.feature.community.LightBackground
import com.seventeenpi.feature.community.PostActions
import com.seventeenpi.feature.community.PostCard
import com.seventeenpi.feature.community.ProtectionBanner
import com.seventeenpi.ui.theme.SeventeenPiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.time.Instant

/** Renders the community home parts with a test post (test data only, never shown in the app) and logs a screenshot. */
@RunWith(AndroidJUnit4::class)
class CommunityScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun homePartsRender() {
        val n = {}
        val nav = CommunityNav({}, n, {}, {}, n, {}, n, n, n, n, n, n, n)
        val post = Post(
            1, "a", "Learning something new every day #growth", Topic.SELF_GROWTH, emptyList(), Visibility.PUBLIC, "Patna", false, false,
            Instant.now().minusSeconds(7200), "test_user", "Test User", null, true, 12, listOf(Reaction.LIKE, Reaction.LOVE), null, 3, 1, false, false,
        )
        val actions = PostActions({ _, _ -> }, {}, {}, {}, {}, {}, { _, _, _ -> }, {}, {}, { _, _ -> })
        rule.setContent {
            SeventeenPiTheme {
                LightBackground {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Header(nav, 3, true)
                        ProtectionBanner(2, 1, n)
                        FeedTabs(FeedMode.LATEST) {}
                        PostCard(post, { "" }, "me", false, actions)
                    }
                }
            }
        }
        rule.onNodeWithText("Protection: 2 of 4 layers active").assertExists()
        rule.onNodeWithText("Follow").assertExists()
        rule.onNodeWithText("Comment").assertExists()
        shot("community")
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
