# 17π payments server (in progress)

Plan: whole app, ₹29/month, 7-day free trial, Razorpay Subscriptions (UPI AutoPay).

Done: the checks that must never run in the app — webhook signature, checkout signature,
event → paid-until mapping (`lib/razorpay.js`, tests in `test/`).

Still needed (after the owner's Razorpay account is approved):
- hosting choice (Vercel + Firestore, matching the 17π website stack) and HTTP endpoints:
  `POST /api/subscribe` (create subscription), `POST /api/razorpay/webhook`, `GET /api/entitlement`
- secrets set by the owner in the host's settings (never in code or chat):
  `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`
- a way to restore a subscription on a new phone (account or e-mail link)
