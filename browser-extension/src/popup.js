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
  const { blockedCount = 0 } = await chrome.storage.local.get('blockedCount');
  document.getElementById('count').textContent = String(blockedCount);
  const incognitoOk = await chrome.extension.isAllowedIncognitoAccess();
  document.getElementById('incognito').hidden = incognitoOk;
}
render();
