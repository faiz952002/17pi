// Chrome only: answers model requests from the service worker.
/* global PiClassifier */
chrome.runtime.onMessage.addListener((msg, _sender, send) => {
  if (!msg || msg.target !== 'offscreen' || msg.type !== 'classify') return false;
  PiClassifier.classify(msg.url, !!msg.strict).then(send, (e) => send({ error: String(e && e.message || e) }));
  return true;
});
PiClassifier.load().catch(() => {}); // warm up
