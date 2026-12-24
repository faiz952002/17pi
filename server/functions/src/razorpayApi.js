// Minimal Razorpay REST client (no SDK). Runs only on the server; the key secret never reaches the app.
const BASE = 'https://api.razorpay.com/v1';

export function razorpayApi({ keyId, keySecret, fetchImpl = fetch }) {
  const auth = 'Basic ' + Buffer.from(`${keyId}:${keySecret}`).toString('base64');
  async function call(method, path, body) {
    const res = await fetchImpl(BASE + path, {
      method,
      headers: { Authorization: auth, 'Content-Type': 'application/json' },
      body: body ? JSON.stringify(body) : undefined,
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(`Razorpay ${res.status}: ${data?.error?.description || 'request failed'}`);
    return data;
  }
  return {
    createSubscription: ({ planId, uid }) =>
      call('POST', '/subscriptions', { plan_id: planId, total_count: 120, customer_notify: 1, notes: { uid } }),
    fetchSubscription: (id) => call('GET', `/subscriptions/${encodeURIComponent(id)}`),
  };
}
