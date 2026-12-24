# 17π payments server (Firebase Cloud Functions)

Plan: whole app, ₹29/month, 7-day free trial, Razorpay Subscriptions (UPI AutoPay). Region: asia-south1 (Mumbai).

## What is built
| Function | Who calls it | What it does |
|---|---|---|
| `createSubscription` | app (signed in) | creates a ₹29 Razorpay subscription for this user |
| `confirmPayment` | app after checkout | checks Razorpay's signature, then asks Razorpay itself if it is active |
| `getEntitlement` | app | returns "paid until" for this user |
| `razorpayWebhook` | Razorpay | renewals, failures, cancels (signature checked, repeats ignored) |

Rules: access is given only from data Razorpay confirms; paid time is never shortened by a late event;
a subscription can't be moved to another account. Firestore rules: a user can read only their own
status, and nobody can write from the app. Tests: `cd functions && node --test test/*.test.mjs`.

## Owner setup (secrets never go in code or chat)
1. Firebase Blaze plan (needed for Functions and calls to Razorpay).
2. Razorpay → Subscriptions → Plans: ₹29, monthly. Put the plan id in `functions/.env`: `RAZORPAY_PLAN_ID=plan_...`
3. `firebase functions:secrets:set RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`
4. `firebase deploy --only functions,firestore:rules`
5. Razorpay → Webhooks: URL of `razorpayWebhook`, events `subscription.*`, same webhook secret.
