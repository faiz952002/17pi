// Firestore storage for subscriptions. Only the server (Admin SDK) writes here; see firestore.rules.
//   users/{uid}              -> { status, paidUntil, subscriptionId, updatedAt }   (user may read own doc)
//   subscriptions/{subId}    -> { uid, createdAt }                                 (server only)
//   webhookEvents/{eventId}  -> { at }                                             (server only, de-duplication)
export function firestoreStore(db) {
  return {
    async getUser(uid) { const s = await db.collection('users').doc(uid).get(); return s.exists ? s.data() : null; },
    async setUser(uid, data) { await db.collection('users').doc(uid).set(data, { merge: true }); },
    async getSub(id) { const s = await db.collection('subscriptions').doc(id).get(); return s.exists ? s.data() : null; },
    async setSub(id, data) { await db.collection('subscriptions').doc(id).set(data, { merge: true }); },
    /** True the first time an event id is seen; false for a repeat. */
    async markEvent(id) {
      try { await db.collection('webhookEvents').doc(id).create({ at: Date.now() }); return true; }
      catch (e) { if (e?.code === 6 || /already exists/i.test(String(e?.message))) return false; throw e; }
    },
  };
}

/** In-memory store with the same behaviour, for tests. */
export function memoryStore() {
  const users = new Map(), subs = new Map(), events = new Set();
  return {
    users, subs,
    async getUser(uid) { return users.get(uid) ?? null; },
    async setUser(uid, d) { users.set(uid, { ...(users.get(uid) || {}), ...d }); },
    async getSub(id) { return subs.get(id) ?? null; },
    async setSub(id, d) { subs.set(id, { ...(subs.get(id) || {}), ...d }); },
    async markEvent(id) { if (events.has(id)) return false; events.add(id); return true; },
  };
}
