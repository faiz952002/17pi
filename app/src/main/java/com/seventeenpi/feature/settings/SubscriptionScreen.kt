package com.seventeenpi.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
                // The checkout opens only once the 17π server confirms payments are live; never a fake success.
                PrimaryButton("Subscribe with UPI — ₹${Subscription.PRICE_INR}/month", Modifier.fillMaxWidth(), enabled = false) {}
                Note("Payment is confirmed by Razorpay and the 17π server, not by the app.")
            }
        }
        SectionLabel("Good to know")
        PiCard {
            Note("• Renews every month through UPI AutoPay; you can cancel any time in your UPI app.")
            Note("• Payments are handled by Razorpay. 17π never sees your UPI PIN or bank details.")
        }
    }
}
