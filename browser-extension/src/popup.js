// Shows status and lets the user switch protection off and on (with a confirmation for off).
const RULESETS = ['block', 'safesearch'];

async function render() {
  const enabled = await chrome.declarativeNetRequest.getEnabledRulesets();
  const on = RULESETS.every((r) => enabled.includes(r));
  document.getElementById('dot').className = on ? 'dot on' : 'dot';
  document.getElementById('state').textContent = on ? 'Protection on' : 'Protection off';
  const btn = document.getElementById('toggle');
  btn.textContent = on ? 'Switch off' : 'Switch on';
  btn.className = on ? 'off-button' : '';
  btn.onclick = async () => {
    if (on && !confirm('Switch off 17π website protection in this browser?')) return;
    await chrome.declarativeNetRequest.updateEnabledRulesets(on ? { disableRulesetIds: RULESETS } : { enableRulesetIds: RULESETS });
    render();
  };
  const st = await chrome.storage.local.get({ blockedCount: 0, imagesBlocked: 0, imagesBlurred: 0, imageAI: true, strict: false });
  document.getElementById('count').textContent = String(st.blockedCount);
  document.getElementById('imgBlocked').textContent = String(st.imagesBlocked);
  document.getElementById('imgBlurred').textContent = String(st.imagesBlurred);
  const ai = document.getElementById('imageAI');
  const strict = document.getElementById('strict');
  ai.checked = st.imageAI;
  strict.checked = st.strict;
  ai.onchange = async () => {
    if (!ai.checked && !confirm('Stop checking images in this browser?')) { ai.checked = true; return; }
    await chrome.storage.local.set({ imageAI: ai.checked });
  };
  strict.onchange = () => chrome.storage.local.set({ strict: strict.checked });
  const incognitoOk = await chrome.extension.isAllowedIncognitoAccess();
  document.getElementById('incognito').hidden = incognitoOk;
}
render();
