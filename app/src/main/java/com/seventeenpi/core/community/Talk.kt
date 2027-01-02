package com.seventeenpi.core.community

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.OffsetDateTime

/** Someone I talk to. */
data class Peer(val id: String, val name: String, val username: String = "", val avatarPath: String? = null, val verified: Boolean = false)
data class ChatMessage(val id: Long, val mine: Boolean, val isCall: Boolean, val body: String, val at: Instant, val read: Boolean)
data class ChatThread(val canContact: Boolean, val messages: List<ChatMessage>)
data class InboxRow(val peer: Peer, val mine: Boolean, val isCall: Boolean, val body: String, val at: Instant, val unread: Int)
data class IncomingCall(val id: Long, val video: Boolean, val peer: Peer)
data class LastUnread(val id: Long, val otherId: String, val name: String, val isCall: Boolean)
data class ContactState(val unread: Int, val last: LastUnread?, val call: IncomingCall?)
data class CallPoll(val status: String, val offer: String?, val answer: String?, val ice: List<Pair<Long, String>>)
data class IceServer(val urls: List<String>, val username: String, val credential: String)
data class MessageReport(val id: Long, val body: String, val reason: String, val at: Instant, val reportedId: String, val reportedUsername: String, val reporterUsername: String)

/** What a call needs from the server: pass the connection details on, nothing else. */
interface CallSignal {
    suspend fun startCall(to: String, video: Boolean, offer: String): Long?
    suspend fun answerCall(id: Long, answer: String): Boolean
    suspend fun addIce(id: Long, candidate: String)
    suspend fun endCall(id: Long)
    suspend fun pollCall(id: Long, afterIce: Long): CallPoll
    suspend fun iceServers(): List<IceServer>
    suspend fun wakeForCall(callId: Long)
}

/**
 * Direct messages and call signalling on the community server. Who may contact whom is decided there
 * (both must follow each other, no blocks). Call sound and video never pass through the server.
 */
class Talk(private val api: Supabase) : CallSignal {
    private fun args(vararg p: Pair<String, Any?>) = JSONObject().apply { p.forEach { (k, v) -> put(k, v ?: JSONObject.NULL) } }
    private fun <T> JSONArray?.list(f: (JSONObject) -> T): List<T> = if (this == null) emptyList() else (0 until length()).map { f(getJSONObject(it)) }
    private fun time(s: String): Instant = OffsetDateTime.parse(s).toInstant()

    suspend fun send(to: String, body: String): Long {
        val t = body.trim()
        require(t.length in 1..2000) { "Message: 1–2000 characters." }
        return api.rpc("dm_send", args("p_to" to to, "p_body" to t)).toString().trim('"').toLong()
    }

    suspend fun thread(other: String, before: Long? = null): ChatThread {
        val o = api.rpc("dm_thread", args("p_other" to other, "p_before" to before)) as JSONObject
        return ChatThread(o.optBoolean("can_contact"), o.optJSONArray("messages").list {
            ChatMessage(it.getLong("id"), it.optBoolean("mine"), it.optString("kind") == "call", it.getString("body"), time(it.getString("created_at")), it.optBoolean("read"))
        })
    }

    suspend fun inbox(): List<InboxRow> = (api.rpc("dm_inbox") as? JSONArray).list {
        InboxRow(
            Peer(it.getString("other"), it.optString("display_name"), it.optString("username"), it.str("avatar_path"), it.optBoolean("verified")),
            it.optBoolean("mine"), it.optString("kind") == "call", it.getString("body"), time(it.getString("created_at")), it.optInt("unread"),
        )
    }

    suspend fun delete(id: Long) { api.rpc("dm_delete", args("p_id" to id)) }
    suspend fun report(id: Long, reason: String) { api.rpc("dm_report", args("p_id" to id, "p_reason" to reason)) }

    suspend fun reports(): List<MessageReport> = (api.rpc("admin_message_reports") as? JSONArray).list {
        MessageReport(it.getLong("id"), it.getString("body"), it.getString("reason"), time(it.getString("created_at")), it.getString("reported"), it.optString("reported_username"), it.optString("reporter_username"))
    }

    suspend fun poll(): ContactState {
        val o = api.rpc("contact_poll") as JSONObject
        return ContactState(
            o.optInt("unread"),
            o.optJSONObject("last")?.let { LastUnread(it.getLong("id"), it.getString("other"), it.optString("name"), it.optString("kind") == "call") },
            o.optJSONObject("call")?.let { IncomingCall(it.getLong("id"), it.optBoolean("video"), Peer(it.getString("other"), it.optString("name"), it.optString("username"), it.str("avatar_path"))) },
        )
    }

    /** The new call's id, or null when the other person is busy. */
    override suspend fun startCall(to: String, video: Boolean, offer: String): Long? =
        (api.rpc("call_start", args("p_to" to to, "p_video" to video, "p_offer" to offer)) as JSONObject).long("id")

    override suspend fun answerCall(id: Long, answer: String): Boolean = api.rpc("call_answer", args("p_call" to id, "p_answer" to answer))?.toString() == "true"
    override suspend fun addIce(id: Long, candidate: String) { api.rpc("call_ice_add", args("p_call" to id, "p_candidate" to candidate)) }
    override suspend fun endCall(id: Long) { api.rpc("call_end", args("p_call" to id)) }

    override suspend fun pollCall(id: Long, afterIce: Long): CallPoll {
        val o = api.rpc("call_poll", args("p_call" to id, "p_after" to afterIce)) as JSONObject
        return CallPoll(o.getString("status"), o.str("offer"), o.str("answer"), o.optJSONArray("ice").list { it.getLong("id") to it.getString("c") })
    }

    suspend fun registerPush(token: String) { api.rpc("push_register", args("p_token" to token)) }
    suspend fun forgetPush(token: String) { api.rpc("push_forget", args("p_token" to token)) }

    /** Relay addresses for hard networks. Falls back to plain STUN when the server function is not set up. */
    override suspend fun iceServers(): List<IceServer> = runCatching {
        val a = (api.function("calls", args("action" to "ice")) as JSONObject).getJSONArray("iceServers")
        a.list { o ->
            val u = o.get("urls")
            IceServer(if (u is JSONArray) (0 until u.length()).map(u::getString) else listOf(u.toString()), o.str("username").orEmpty(), o.str("credential").orEmpty())
        }
    }.getOrNull()?.takeIf { it.isNotEmpty() } ?: DEFAULT_ICE

    /** Wakes the other phone. Silently does nothing until the project owner sets up alerts. */
    override suspend fun wakeForCall(callId: Long) { runCatching { api.function("calls", args("action" to "push", "call_id" to callId)) } }
    suspend fun wakeForMessage(messageId: Long) { runCatching { api.function("calls", args("action" to "push", "message_id" to messageId)) } }

    companion object { val DEFAULT_ICE = listOf(IceServer(listOf("stun:stun.cloudflare.com:3478", "stun:stun.l.google.com:19302"), "", "")) }
}
