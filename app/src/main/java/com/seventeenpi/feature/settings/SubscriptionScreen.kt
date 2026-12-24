package com.seventeenpi.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.seventeenpi.container
import com.seventeenpi.core.billing.SubscriptionCheckout
import com.seventeenpi.ui.components.SecondaryButton
import kotlinx.coroutines.launch
import com.seventeenpi.BuildConfig
import com.seventeenpi.engine.billing.Access
import com.seventeenpi.engine.billing.EntitlementRecord
import com.seventeenpi.engine.billing.Subscription
import com.seventeenpi.feature.dashboard.ProtectionUiState
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.PrimaryButton
import com.seventeenpi.ui.components.SectionLabel
import java.text.DateFormat
import java.util.Date

/** Current access for the subscription, from what the phone has stored. */
fun ProtectionUiState.access(now: Long = System.currentTimeMillis()): Access {
    val s = settings
    val record = EntitlementRecord(
        trialStartedAt = if (s.trialStartedAt > 0) s.trialStartedAt else now,
        paidUntil = s.paidUntil.takeIf { it > 0 },
        maxSeenAt = maxOf(s.maxSeenAt, s.trialStartedAt),
    )
    return Subscription.access(record, now)
}

/** 17π subscription: ₹29/month, first 7 days free. No payment is ever simulated. */
@Composable
fun SubscriptionScreen(state: ProtectionUiState, onBack: () -> Unit) {
    val context = LocalContext.current
    val accounts = context.container.account
    val account by accounts.account.collectAsState()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    fun run(block: suspend () -> String?) {
        if (busy) return
        busy = true; message = null
        scope.launch {
            message = try { block() } catch (e: Exception) { e.message ?: "Something went wrong. Please try again." }
            busy = false
        }
    }
    PiScaffold("Subscription", onBack) {
        PiCard {
            Text("17π — ₹${Subscription.PRICE_INR} per month", style = MaterialTheme.typography.titleMedium)
            Note("All of 17π: website protection, Screen Guard, media scan and Personal Development. First ${Subscription.TRIAL_DAYS} days free.")
        }
        if (!BuildConfig.SUBSCRIPTIONS_LIVE) {
            PiCard {
                Text("Payments are not open yet", style = MaterialTheme.typography.titleMedium)
                Note("17π is free to use until payments start. Nothing will be locked before you can pay, and you will be told in the app first.")
            }
        } else {
            SectionLabel("Your plan")
            PiCard {
                when (val a = state.access()) {
                    is Access.Trial -> Note("Free trial: ${a.daysLeft} day(s) left.")
                    is Access.Paid -> Note("Active until ${DateFormat.getDateInstance().format(Date(a.until))}.")
                    is Access.Grace -> Note("Your payment did not go through. 17π keeps working for ${a.daysLeft} more day(s).", warn = true)
                    Access.Expired -> Note("Your trial or subscription has ended.", warn = true)
                }
                PrimaryButton(
                    if (busy) "Please wait…" else "Subscribe with UPI — ₹${Subscription.PRICE_INR}/month",
                    Modifier.fillMaxWidth(),
                    enabled = account != null && !busy,
                ) {
                    run {
                        when (val r = SubscriptionCheckout.start(context as Activity, accounts)) {
                            is SubscriptionCheckout.Result.Active -> "Thank you! 17π is active until ${DateFormat.getDateInstance().format(Date(r.paidUntil))}."
                            SubscriptionCheckout.Result.Pending -> "Payment received. Waiting for Razorpay to confirm; this can take a few minutes."
                            SubscriptionCheckout.Result.Cancelled -> "Payment cancelled. Nothing was charged."
                            is SubscriptionCheckout.Result.Failed -> r.message
                        }
                    }
                }
                if (account == null) Note("Sign in with Google below first, so your subscription also works on a new phone.")
                Note("Payment is confirmed by Razorpay and the 17π server, not by the app.")
            }
        }
        if (accounts.isConfigured && BuildConfig.SUBSCRIPTIONS_LIVE) {
            SectionLabel("Account")
            PiCard {
                val a = account
                if (a == null) {
                    Note("Sign in with your Google account to keep your subscription on a new phone. 17π gets only your e-mail address, never your password.")
                    if (accounts.canSignIn) {
                        SecondaryButton(if (busy) "Please wait…" else "Sign in with Google", Modifier.fillMaxWidth()) {
                            run { accounts.signIn(context as Activity)?.let { "Signed in as ${it.email ?: "your Google account"}." } }
                        }
                    } else {
                        Note("Google sign-in is not switched on yet.")
                    }
                } else {
                    Note("Signed in as ${a.email ?: "your Google account"}.")
                    SecondaryButton("Restore purchase", Modifier.fillMaxWidth()) {
                        run {
                            val until = accounts.syncEntitlement()
                            if (until > System.currentTimeMillis()) "Subscription found: active until ${DateFormat.getDateInstance().format(Date(until))}."
                            else "No active subscription found for this account."
                        }
                    }
                    SecondaryButton("Sign out", Modifier.fillMaxWidth()) { accounts.signOut(); message = "Signed out." }
                }
            }
        }
        message?.let { PiCard { Note(it) } }
        SectionLabel("Good to know")
        PiCard {
            Note("• Renews every month through UPI AutoPay; you can cancel any time in your UPI app.")
            Note("• Payments are handled by Razorpay. 17π never sees your UPI PIN or bank details.")
        }
    }
}
