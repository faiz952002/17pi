package com.seventeenpi.core.billing

import android.app.Activity
import com.razorpay.Checkout
import com.razorpay.PaymentData
import com.seventeenpi.core.account.AccountManager
import com.seventeenpi.engine.billing.Subscription
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

/**
 * Starts the ₹29/month subscription in Razorpay's own checkout (UPI AutoPay).
 * The app never decides a payment worked: the 17π server checks Razorpay's signature and asks Razorpay
 * for the subscription state, and only then stores "paid until".
 */
object SubscriptionCheckout {

    sealed interface Result {
        data class Active(val paidUntil: Long) : Result
        data object Pending : Result
        data object Cancelled : Result
        data class Failed(val message: String) : Result
    }

    private var pending: CompletableDeferred<Pair<PaymentData?, String?>>? = null

    suspend fun start(activity: Activity, account: AccountManager): Result {
        val f = account.functions ?: return Result.Failed("Payments are not set up yet.")
        val user = account.account.value ?: return Result.Failed("Sign in with Google first.")
        val created = f.getHttpsCallable("createSubscription").call().await().getData() as? Map<*, *>
            ?: return Result.Failed("Could not start the payment.")
        if (created["alreadyActive"] == true) return Result.Active(account.syncEntitlement())
        val subscriptionId = created["subscriptionId"] as? String ?: return Result.Failed("Could not start the payment.")
        val keyId = created["keyId"] as? String ?: return Result.Failed("Could not start the payment.")

        val wait = CompletableDeferred<Pair<PaymentData?, String?>>()
        pending = wait
        Checkout().apply { setKeyID(keyId) }.open(activity, JSONObject().apply {
            put("subscription_id", subscriptionId)
            put("name", "17π")
            put("description", "17π — ₹${Subscription.PRICE_INR} per month")
            put("theme", JSONObject().put("color", "#22C55E"))
            user.email?.let { put("prefill", JSONObject().put("email", it)) }
        })
        val (data, error) = wait.await()
        pending = null
        if (data == null) return if (error == null) Result.Cancelled else Result.Failed(error)

        val confirmed = f.getHttpsCallable("confirmPayment").call(
            mapOf(
                "paymentId" to data.paymentId,
                "subscriptionId" to (data.data?.optString("razorpay_subscription_id")?.takeIf { it.isNotBlank() } ?: subscriptionId),
                "signature" to data.signature,
            ),
        ).await().getData() as? Map<*, *>
        val until = (confirmed?.get("paidUntil") as? Number)?.toLong() ?: 0L
        account.syncEntitlement()
        return if (until > System.currentTimeMillis()) Result.Active(until) else Result.Pending
    }

    /** Called by MainActivity (Razorpay reports results to the Activity). */
    fun onSuccess(data: PaymentData?) { pending?.complete(data to null) }
    fun onError(code: Int, description: String?) {
        // Checkout.PAYMENT_CANCELED (0) means the user closed the checkout.
        pending?.complete(null to if (code == Checkout.PAYMENT_CANCELED) null else (description ?: "Payment failed."))
    }
}
