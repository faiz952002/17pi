// Counts blocked pages (a number only) and offers a way back.
(async () => {
  try {
    const { blockedCount = 0 } = await chrome.storage.local.get('blockedCount');
    await chrome.storage.local.set({ blockedCount: blockedCount + 1 });
  } catch (_) { /* counting is best-effort */ }
})();
document.getElementById('back').addEventListener('click', () => {
  if (history.length > 1) history.back(); else location.replace('about:blank');
});
