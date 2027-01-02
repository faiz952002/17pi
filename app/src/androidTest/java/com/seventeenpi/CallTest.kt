package com.seventeenpi

import android.Manifest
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
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.seventeenpi.core.call.CallManager
import com.seventeenpi.core.call.CallPhase
import com.seventeenpi.core.call.CallState
import com.seventeenpi.core.community.CallPoll
import com.seventeenpi.core.community.CallSignal
import com.seventeenpi.core.community.ChatMessage
import com.seventeenpi.core.community.IceServer
import com.seventeenpi.core.community.IncomingCall
import com.seventeenpi.core.community.InboxRow
import com.seventeenpi.core.community.Peer
import com.seventeenpi.feature.community.CommunityNav
import com.seventeenpi.feature.talk.CallView
import com.seventeenpi.feature.talk.ChatView
import com.seventeenpi.feature.talk.InboxView
import com.seventeenpi.ui.theme.SeventeenPiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.time.Instant

/** Passes connection details between two call engines in memory, as the community server does. */
private class FakeServer {
    var status = "ringing"; var offer: String? = null; var answer: String? = null
    val ice = mutableListOf<Triple<Long, Boolean, String>>()   // id, from the caller?, candidate
    fun side(caller: Boolean) = object : CallSignal {
        override suspend fun startCall(to: String, video: Boolean, offer: String): Long? { this@FakeServer.offer = offer; return 1 }
        override suspend fun answerCall(id: Long, answer: String): Boolean { this@FakeServer.answer = answer; status = "accepted"; return true }
        override suspend fun addIce(id: Long, candidate: String) { synchronized(ice) { ice += Triple(ice.size + 1L, caller, candidate) } }
        override suspend fun endCall(id: Long) { if (status != "declined") status = if (status == "ringing" && !caller) "declined" else "ended" }
        override suspend fun pollCall(id: Long, afterIce: Long) = CallPoll(status, offer.takeIf { !caller }, answer.takeIf { caller && status == "accepted" },
            synchronized(ice) { ice.filter { it.second != caller && it.first > afterIce }.map { it.first to it.third } })
        override suspend fun iceServers(): List<IceServer> = emptyList()
        override suspend fun wakeForCall(callId: Long) {}
    }
}

@RunWith(AndroidJUnit4::class)
class CallTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    private fun engines(server: FakeServer): Pair<CallManager, CallManager> {
        val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
        listOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA).forEach { ui.grantRuntimePermission(app.packageName, it) }
        return CallManager(app, server.side(true)) to CallManager(app, server.side(false))
    }
    private fun main(f: () -> Unit) = InstrumentationRegistry.getInstrumentation().runOnMainSync(f)
    private fun waitFor(what: String, ms: Long = 30_000, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + ms
        while (!ok()) { assertTrue("timed out: $what", System.currentTimeMillis() < end); Thread.sleep(100) }
    }

    /** Two real WebRTC engines ring, connect, mute and hang up. */
    @Test fun realCallConnectsAndEnds() {
        rule.setContent {}
        for (video in listOf(false, true)) {
            val server = FakeServer(); val (a, b) = engines(server)
            main { a.call(Peer("b", "Sana"), video) }
            waitFor("offer") { server.offer != null }
            assertTrue(server.offer!!.contains("m=audio")); assertEquals(video, server.offer!!.contains("m=video"))
            main { b.incoming(IncomingCall(1, video, Peer("a", "Aman"))) }
            assertEquals(CallPhase.RINGING, b.state.value.phase)
            main { b.accept() }
            waitFor("both connected, a=${a.state.value} b=${b.state.value}") { a.state.value.phase == CallPhase.ACTIVE && b.state.value.phase == CallPhase.ACTIVE }
            Log.i("PI17CALL", "connected video=$video remoteA=${a.remoteVideo.value != null} remoteB=${b.remoteVideo.value != null}")
            main { a.toggleMute() }; assertTrue(a.state.value.muted)
            main { a.end() }
            waitFor("other side ends") { b.state.value.phase == CallPhase.ENDED || b.state.value.phase == CallPhase.IDLE }
            waitFor("idle again") { a.state.value.phase == CallPhase.IDLE && b.state.value.phase == CallPhase.IDLE }
            assertNull(a.localVideo.value)
            main { b.incoming(IncomingCall(1, video, Peer("a", "Aman"))) }
            assertEquals("a finished call never rings again", CallPhase.IDLE, b.state.value.phase)
        }
    }

    @Test fun decliningTellsTheCaller() {
        rule.setContent {}
        val server = FakeServer(); val (a, b) = engines(server)
        main { a.call(Peer("b", "Sana"), false) }
        waitFor("offer") { server.offer != null }
        main { b.incoming(IncomingCall(1, false, Peer("a", "Aman"))); b.end() }
        waitFor("declined") { a.state.value.phase == CallPhase.ENDED }
        assertEquals("Declined", a.state.value.note)
    }

    private val n = {}
    private val nav = CommunityNav({}, n, {}, {}, n, {}, n, n, n, n, n, n, n)
    private val sana = Peer("b", "Sana Khan", "sana", null, true)

    @Test fun chatScreen() {
        var sent = 0
        val now = Instant.now()
        val list = listOf(
            ChatMessage(1, false, false, "Salaam! Aaj physics padhein?", now.minusSeconds(3600), true),
            ChatMessage(2, true, false, "Haan, 8 baje focus room banata hoon", now.minusSeconds(3500), true),
            ChatMessage(3, true, true, "video:ended:754", now.minusSeconds(1800), true),
            ChatMessage(4, false, true, "voice:missed:0", now.minusSeconds(900), true),
            ChatMessage(5, true, false, "Abhi call karta hoon", now, false),
        )
        rule.setContent { SeventeenPiTheme { ChatView(true, sana, list, true, null, "Theek hai", false, { "" }, false, {}, { sent++ }, n, {}, n, {}, { _, _ -> }, n, n) } }
        rule.onNodeWithText("Haan, 8 baje focus room banata hoon").assertExists()
        rule.onNodeWithText("Video call · 12:34", substring = true).assertExists()
        rule.onNodeWithText("Missed voice call", substring = true).assertExists()
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Send")).performClick()
        rule.runOnIdle { assertEquals(1, sent) }
        shot("talk_chat")
    }

    @Test fun inboxScreen() {
        rule.setContent { SeventeenPiTheme { InboxView(true, listOf(InboxRow(sana, false, false, "Salaam! Aaj physics padhein?", Instant.now().minusSeconds(120), 2), InboxRow(Peer("c", "Rahul", "rahul"), true, true, "voice:missed:0", Instant.now().minusSeconds(9000), 0)), emptyList(), null, { "" }, nav) } }
        rule.onNodeWithText("Sana Khan").assertExists()
        rule.onNodeWithText("Voice call: no answer").assertExists()
        shot("talk_inbox")
    }

    @Test fun incomingCallScreen() {
        var answered = 0; var declined = 0
        rule.setContent { SeventeenPiTheme { CallView(CallState(CallPhase.RINGING, sana, true), null, null, null, null, { answered++ }, { declined++ }, n, n, n, n) } }
        rule.onNodeWithText("Incoming video call").assertExists()
        rule.onNodeWithText("Answer").assertExists(); rule.onNodeWithText("Decline").assertExists()
        shot("talk_incoming")
    }

    @Test fun voiceCallScreen() {
        rule.setContent { SeventeenPiTheme { CallView(CallState(CallPhase.CONNECTING, sana, false, muted = true), null, null, null, null, n, n, n, n, n, n) } }
        rule.onNodeWithText("Unmute").assertExists(); rule.onNodeWithText("Hang up").assertExists()
        shot("talk_voice")
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        val full = try { rule.onRoot().captureToImage().asAndroidBitmap() } catch (e: Throwable) { Log.w("PI17SHOT", "screenshot $name skipped: ${e.message}"); return }
        val w = 400
        val small = Bitmap.createScaledBitmap(full, w, full.height * w / full.width, true)
        val bytes = ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, 72, it) }.toByteArray()
        val chunks = Base64.encodeToString(bytes, Base64.NO_WRAP).chunked(3000)
        chunks.forEachIndexed { i, c -> Log.i("PI17SHOT", "$name ${i + 1}/${chunks.size} $c") }
    }
}
