package com.seventeenpi.core.community

import android.content.Context
import com.seventeenpi.BuildConfig
import com.seventeenpi.core.security.LocalCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Small Supabase client (Auth, Data API, Storage) over HTTPS — no extra SDK.
 * Only the public project key ships in the app; what a user can read or change is enforced on the server
 * by Row Level Security. The session's refresh token is stored encrypted with an Android Keystore key.
 */
class Supabase(context: Context, private val crypto: LocalCrypto = LocalCrypto()) {
    val url: String = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val key: String = BuildConfig.SUPABASE_KEY
    val configured: Boolean get() = url.startsWith("https://") && key.isNotBlank()

    class ApiException(val status: Int, message: String) : IOException(message)

    data class Session(val accessToken: String, val refreshToken: String, val expiresAt: Long, val userId: String, val email: String?)

    private val prefs = context.getSharedPreferences("community_session", Context.MODE_PRIVATE)
    private val lock = Mutex()
    private val _session = MutableStateFlow(load())
    val session: StateFlow<Session?> = _session

    // ───── Auth ─────

    /** Exchange a Google ID token (from Credential Manager) for a Supabase session. */
    suspend fun signInWithGoogle(idToken: String, rawNonce: String): Session {
        val body = JSONObject().put("provider", "google").put("id_token", idToken).put("nonce", rawNonce)
        val json = request("POST", "/auth/v1/token?grant_type=id_token", body.toString(), auth = false) as JSONObject
        return save(json)
    }

    suspend fun signOut() {
        runCatching { request("POST", "/auth/v1/logout", null) }
        clear()
    }

    fun clear() {
        prefs.edit().clear().apply()
        _session.value = null
    }

    private suspend fun accessToken(): String = lock.withLock {
        val s = _session.value ?: throw ApiException(401, "Please sign in")
        if (System.currentTimeMillis() < s.expiresAt - 60_000) return s.accessToken
        val body = JSONObject().put("refresh_token", s.refreshToken).toString()
        val json = try {
            request("POST", "/auth/v1/token?grant_type=refresh_token", body, auth = false) as JSONObject
        } catch (e: ApiException) {
            if (e.status in 400..499) clear()
            throw e
        }
        save(json).accessToken
    }

    private fun save(json: JSONObject): Session {
        val user = json.getJSONObject("user")
        val s = Session(
            accessToken = json.getString("access_token"),
            refreshToken = json.getString("refresh_token"),
            expiresAt = System.currentTimeMillis() + json.optLong("expires_in", 3600) * 1000,
            userId = user.getString("id"),
            email = user.optString("email").takeIf { it.isNotBlank() },
        )
        prefs.edit()
            .putString("refresh", crypto.encrypt(s.refreshToken))
            .putString("user", s.userId)
            .putString("email", s.email)
            .apply()
        _session.value = s
        return s
    }

    /** On start only the refresh token is known; the access token is fetched on first use. */
    private fun load(): Session? {
        val enc = prefs.getString("refresh", null) ?: return null
        val refresh = crypto.decrypt(enc) ?: return null
        val user = prefs.getString("user", null) ?: return null
        return Session("", refresh, 0, user, prefs.getString("email", null))
    }

    // ───── Data API ─────

    suspend fun get(path: String): JSONArray = request("GET", "/rest/v1/$path", null) as JSONArray

    suspend fun insert(table: String, row: JSONObject, returning: Boolean = true): JSONObject? {
        val r = request("POST", "/rest/v1/$table", row.toString(), prefer = if (returning) "return=representation" else "return=minimal")
        return (r as? JSONArray)?.optJSONObject(0)
    }

    suspend fun delete(table: String, filter: String) {
        request("DELETE", "/rest/v1/$table?$filter", null, prefer = "return=minimal")
    }

    suspend fun rpc(fn: String, args: JSONObject = JSONObject()): Any? = request("POST", "/rest/v1/rpc/$fn", args.toString())

    /** Calls a Supabase Edge Function as the signed-in member. */
    suspend fun function(name: String, body: JSONObject): Any? = request("POST", "/functions/v1/$name", body.toString())

    // ───── Storage ─────

    suspend fun upload(path: String, bytes: ByteArray, contentType: String) {
        val token = accessToken()
        withContext(Dispatchers.IO) {
            val c = open("POST", "/storage/v1/object/media/$path", token)
            c.setRequestProperty("Content-Type", contentType)
            c.setRequestProperty("x-upsert", "false")
            c.setRequestProperty("cache-control", "3600")
            c.doOutput = true
            c.setFixedLengthStreamingMode(bytes.size)
            c.outputStream.use { it.write(bytes) }
            finish(c)
        }
    }

    /** Deletes files one by one (Android's HTTP client does not send a body with DELETE). */
    suspend fun removeFiles(paths: List<String>) {
        for (p in paths) runCatching { request("DELETE", "/storage/v1/object/media/" + p.split('/').joinToString("/") { enc(it) }, null) }
    }

    fun publicUrl(path: String) = "$url/storage/v1/object/public/media/" + path.split('/').joinToString("/") { enc(it) }

    // ───── HTTP ─────

    private suspend fun request(method: String, path: String, body: String?, auth: Boolean = true, prefer: String? = null): Any? {
        val token = if (auth) accessToken() else null
        return withContext(Dispatchers.IO) {
            val c = open(method, path, token)
            if (prefer != null) c.setRequestProperty("Prefer", prefer)
            if (body != null) {
                c.setRequestProperty("Content-Type", "application/json")
                c.doOutput = true
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            finish(c)
        }
    }

    private fun open(method: String, path: String, token: String?): HttpURLConnection {
        require(configured) { "Community is not set up" }
        val c = URL(url + path).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        c.setRequestProperty("apikey", key)
        c.setRequestProperty("Accept", "application/json")
        if (token != null) c.setRequestProperty("Authorization", "Bearer $token")
        return c
    }

    private fun finish(c: HttpURLConnection): Any? {
        try {
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw ApiException(code, friendly(code, text))
            val t = text.trim()
            return when {
                t.isEmpty() -> null
                t.startsWith("[") -> JSONArray(t)
                t.startsWith("{") -> JSONObject(t)
                else -> t
            }
        } finally {
            c.disconnect()
        }
    }

    private fun friendly(code: Int, body: String): String {
        val msg = runCatching { JSONObject(body).let { it.optString("message").ifBlank { it.optString("msg") }.ifBlank { it.optString("error_description") } } }.getOrNull()
        return when {
            msg != null && msg.contains("Too many", true) -> msg
            msg != null && msg.contains("duplicate key", true) && msg.contains("username", true) -> "This username is already taken."
            code == 401 || code == 403 -> "Not allowed. Please sign in again."
            code == 413 -> "The file is too large."
            code >= 500 -> "The community server is busy. Please try again."
            !msg.isNullOrBlank() -> msg
            else -> "Something went wrong ($code)."
        }
    }

    companion object {
        fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    }
}
