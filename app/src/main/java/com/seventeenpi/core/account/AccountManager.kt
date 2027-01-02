package com.seventeenpi.core.account

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.functions.FirebaseFunctions
import com.seventeenpi.BuildConfig
import com.seventeenpi.data.repositories.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await

/**
 * Google sign-in (through Firebase) so a subscription follows the user to a new phone.
 * Only the account e-mail and a Firebase user id are used; 17π never sees the Google password.
 */
class AccountManager(private val context: Context, private val settings: SettingsRepository) {

    data class Account(val uid: String, val email: String?)

    val isConfigured: Boolean =
        BuildConfig.FIREBASE_API_KEY.isNotBlank() && BuildConfig.FIREBASE_APP_ID.isNotBlank() && BuildConfig.FIREBASE_PROJECT_ID.isNotBlank()
    val canSignIn: Boolean = isConfigured && BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    private val app: FirebaseApp? by lazy { firebase(context) }
    private val auth: FirebaseAuth? get() = app?.let { FirebaseAuth.getInstance(it) }
    val functions: FirebaseFunctions? get() = app?.let { FirebaseFunctions.getInstance(it, REGION) }

    private val _account = MutableStateFlow(auth?.currentUser?.let { Account(it.uid, it.email) })
    val account: StateFlow<Account?> = _account

    /** Opens Google's own account picker. Returns null if the user cancels. */
    suspend fun signIn(activity: Activity): Account? {
        val a = auth ?: error("Sign-in is not set up yet.")
        check(canSignIn) { "Sign-in is not set up yet." }
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build())
            .build()
        val result = try {
            CredentialManager.create(activity).getCredential(activity, request)
        } catch (_: GetCredentialCancellationException) {
            return null
        }
        val google = GoogleIdTokenCredential.createFrom(result.credential.data)
        val user = a.signInWithCredential(GoogleAuthProvider.getCredential(google.idToken, null)).await().user
            ?: error("Sign-in failed.")
        return Account(user.uid, user.email).also { _account.value = it; runCatching { syncEntitlement() } }
    }

    fun signOut() {
        auth?.signOut()
        _account.value = null
    }

    /** Reads "paid until" from the 17π server and stores it. Nothing is ever granted locally. */
    suspend fun syncEntitlement(): Long {
        val f = functions ?: return 0
        if (auth?.currentUser == null) return 0
        val data = f.getHttpsCallable("getEntitlement").call().await().getData() as? Map<*, *>
        val until = (data?.get("paidUntil") as? Number)?.toLong() ?: 0L
        settings.setPaidUntil(until)
        return until
    }

    companion object { const val REGION = "asia-south1" }

    companion object {
        /** The one Firebase app of this process (sign-in, server calls, call alerts); null when not configured. */
        @Synchronized fun firebase(context: Context): FirebaseApp? {
            if (BuildConfig.FIREBASE_API_KEY.isBlank() || BuildConfig.FIREBASE_APP_ID.isBlank() || BuildConfig.FIREBASE_PROJECT_ID.isBlank()) return null
            return FirebaseApp.getApps(context).firstOrNull() ?: FirebaseApp.initializeApp(
                context.applicationContext,
                FirebaseOptions.Builder()
                    .setApiKey(BuildConfig.FIREBASE_API_KEY)
                    .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                    .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                    .setGcmSenderId(BuildConfig.FIREBASE_APP_ID.split(':').getOrElse(1) { "" })
                    .build(),
            )
        }
    }
}
