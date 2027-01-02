package com.seventeenpi.core.call

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.PowerManager
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.seventeenpi.container
import com.seventeenpi.core.community.Community
import com.seventeenpi.core.community.Talk
import com.seventeenpi.engine.ContactPolling
import com.seventeenpi.feature.talk.CallActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Notices incoming calls and new messages: by asking the server while the app runs, and by Firebase wake-ups when set up. */
class TalkCenter(private val app: Application, private val scope: CoroutineScope, private val community: () -> Community, private val talk: () -> Talk, private val calls: () -> CallManager) {
    private val _unread = MutableStateFlow(0)
    val unread: StateFlow<Int> = _unread
    /** The person whose chat is on screen: no notification for them. */
    @Volatile var openChat: String? = null
    private val prefs = app.getSharedPreferences("talk", Context.MODE_PRIVATE)
    private var visible = 0
    private val nudge = Channel<Unit>(Channel.CONFLATED)
    private val lock = Mutex()
    @Volatile private var failures = 0
    /** True once a real wake-up alert has arrived on this phone: then the app need not ask in the background. */
    private var pushWorks: Boolean get() = prefs.getBoolean("push_works", false); set(v) { prefs.edit().putBoolean("push_works", v).apply() }

    fun start() {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: Activity) { visible++; nudge.trySend(Unit) }
            override fun onActivityStopped(a: Activity) { visible-- }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
        scope.launch {
            if (!community().api.configured) return@launch
            val pm = app.getSystemService(PowerManager::class.java)
            launch { community().session.collect { if (it != null) { failures = 0; registerPush(); nudge.trySend(Unit) } else _unread.value = 0 } }
            while (true) {
                val open = visible > 0
                if (community().isSignedIn() && ContactPolling.shouldAsk(open, pm.isInteractive, pushWorks)) check()
                withTimeoutOrNull(ContactPolling.delayMs(open, pm.isInteractive, pushWorks, failures)) { nudge.receive() }
            }
        }
    }

    suspend fun check() = lock.withLock {
        val s = runCatching { talk().poll() }.onFailure { failures++ }.getOrNull() ?: return@withLock
        failures = 0
        _unread.value = s.unread
        s.call?.let { c -> withContext(Dispatchers.Main) {
            val before = calls().state.value.phase
            calls().incoming(c)
            // the app is open: show the call at once (otherwise the full-screen notification does)
            if (visible > 0 && before != calls().state.value.phase && calls().state.value.phase == CallPhase.RINGING) CallActivity.show(app)
        } }
        s.last?.let { m ->
            if (m.id > prefs.getLong("seen", 0)) {
                prefs.edit().putLong("seen", m.id).apply()
                if (visible == 0 && openChat != m.otherId) CallAlerts.message(app, m.otherId, m.name, m.isCall)
            }
        }
    }

    fun refresh() { failures = 0; nudge.trySend(Unit) }

    // ───── Wake-up alerts (Firebase). Without the owner's set-up nothing is sent and nothing breaks. ─────

    fun onPush() { pushWorks = true; runBlocking { withTimeoutOrNull(9_000) { check() } } }

    fun registerPush(token: String? = null) = scope.launch {
        if (!community().isSignedIn()) return@launch
        runCatching {
            com.seventeenpi.core.account.AccountManager.firebase(app) ?: return@launch
            val t = token ?: FirebaseMessaging.getInstance().token.await()
            talk().registerPush(t)
        }.onFailure { Log.i("17piCall", "alerts not available: ${it.message}") }
    }

    /** Before signing out: this phone must not ring for the old account. */
    suspend fun forgetPush() { runCatching { withTimeoutOrNull(5_000) { if (com.seventeenpi.core.account.AccountManager.firebase(app) != null) talk().forgetPush(FirebaseMessaging.getInstance().token.await()) } } }
}

class PushService : FirebaseMessagingService() {
    override fun onCreate() { runCatching { com.seventeenpi.core.account.AccountManager.firebase(this) }; super.onCreate() }
    override fun onMessageReceived(m: RemoteMessage) { if (container.community.isSignedIn()) container.talkCenter.onPush() }
    override fun onNewToken(token: String) { container.talkCenter.registerPush(token) }
}
