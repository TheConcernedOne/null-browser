/* Builds a direction page (window.DIR = 'A' | 'B'): live phone, frame sheets (dark + light), spec tables. */
(function () {
  const D = window.DIR, A = D === 'A';
  const NAME = A ? 'A. Pinned shelf' : 'B. Pinned in place';
  const root = document.getElementById('app');
  const sheet = (id, cls, title, frames) => `<div class="sheet ${cls}" id="${id}"><div class="shd">${title}</div><div class="frs">${frames.join('')}</div></div>`;
  const F = { dark: framesFor(D, 'dark'), light: framesFor(D, 'light') };

  const spec = A ? `
<table><tr><th>Item</th><th>Direction A: Pinned shelf</th></tr>
<tr><td>Tray</td><td>Pinned tabs sit in a <b>Pinned</b> section above the grid: compact tiles (56 dp tall, 3 per row, 8 dp gap, 16 dp radius, Tile fill, favicon 24 dp + title). A <b>Tabs</b> label starts the normal grid. Both labels are Title Small, muted ink, and only show when at least one tab is pinned.</td></tr>
<tr><td>Current tab</td><td>Same as today: Tile Strong with a 2 dp accent outline.</td></tr>
<tr><td>Close</td><td>No X, swipe is blocked (18 dp nudge + snackbar). To close: long-press, select, Close tabs, then one confirm dialog (&ldquo;Close pinned tab?&rdquo;). Undo snackbar after, as today.</td></tr>
<tr><td>Strip (tablet)</td><td>48 dp favicon-only tabs at the start, 1 dp divider, then normal tabs. Title in tooltip and TalkBack.</td></tr>
<tr><td>Cost</td><td>New shelf composable in <code>TabTray.kt</code> (memory-wave lock), new compact tile, strip variant in <code>TabStrip.kt</code>. Select mode needs a pinned-in-selection check.</td></tr></table>` : `
<table><tr><th>Item</th><th>Direction B: Pinned in place</th></tr>
<tr><td>Tray</td><td>Pinned tabs are normal cards at the front of the same grid. No section labels. The trailing control on a pinned card is a <b>filled pin</b> button (48 dp target) instead of the close X.</td></tr>
<tr><td>Current tab</td><td>Same as today.</td></tr>
<tr><td>Close</td><td>No prompt. Swipe is blocked (nudge + snackbar &ldquo;Unpin to close&rdquo;). Tap the pin to unpin (snackbar), then close as normal with Undo. Closing is always two deliberate steps.</td></tr>
<tr><td>Strip (tablet)</td><td>Pinned tabs keep their title; X becomes a filled pin that unpins. Divider after the last pinned tab.</td></tr>
<tr><td>Cost</td><td>Smaller: <code>TrailingControl</code> (<code>TabTray.kt:1036</code>) and the strip tab's close X swap by <code>isPinned</code>; sort pinned first. Same tile everywhere.</td></tr></table>`;

  root.innerHTML = `<div class="wrap">
<nav class="top"><a href="index.html">Overview</a><a href="a.html" class="${A ? 'cur' : ''}">Direction A</a><a href="b.html" class="${A ? '' : 'cur'}">Direction B</a></nav>
<span class="badge">Mock only, nothing is built</span>
<h1>${NAME}</h1>
<p class="sub">${A ? 'Pinned tabs get their own compact shelf at the top of the tray, like Zen desktop\u2019s pinned area. Closing one is a deliberate act with one confirm.' : 'Pinned tabs stay full cards in the same grid, first in order. The close X turns into a pin that unpins. Closing takes two plain steps and needs no dialog.'}</p>

<h2>Try it</h2>
<div class="hero"><div class="ctl">
<div class="grp"><b>Theme</b><span class="seg" id="seg-theme"><button data-v="dark" class="on">Dark</button><button data-v="light">Light</button></span></div>
<div class="btns"><button id="reset">Reset</button></div>
<p class="tip" style="margin-top:12px">Page menu (three dots) &rarr; Pin tab / Unpin tab. Tab count ring opens the tray. ${A ? 'In the tray: tap a tile to open it, double-click a pinned tile to try the close prompt, X closes normal tabs.' : 'In the tray: tap a card to open it, tap the filled pin to unpin, X closes normal tabs.'} Tray menu (three dots, bottom): Close all.</p>
<p class="tip">1 CSS px is 1 dp. Phone is 390 dp wide as briefed; the owner\u2019s phone is 360 dp, so check reflow on the device (3 shelf tiles go from 116 dp to 106 dp wide).</p></div>
<div id="live"></div></div>

<h2>Flow</h2><p class="tip">Dark</p>${sheet('sheet-flow-dark', 'dk', 'Flow, dark', F.dark.flow)}<p class="tip">Light</p>${sheet('sheet-flow-light', 'lt', 'Flow, light', F.light.flow)}
<h2>Close protection</h2><p class="tip">Dark</p>${sheet('sheet-prot-dark', 'dk', 'Close protection, dark', F.dark.pr)}<p class="tip">Light</p>${sheet('sheet-prot-light', 'lt', 'Close protection, light', F.light.pr)}
<h2>Edge and empty states</h2><p class="tip">Dark (private frames are plum)</p>${sheet('sheet-edge-dark', 'dk', 'Edges, dark', F.dark.ed)}<p class="tip">Light</p>${sheet('sheet-edge-light', 'lt', 'Edges, light', F.light.ed)}
<h2>Tablet strip</h2>${sheet('sheet-strip-dark', 'dk', 'Strip, dark', F.dark.strips)}${sheet('sheet-strip-light', 'lt', 'Strip, light', F.light.strips)}
<h2>Spec summary</h2>${spec}
<p class="tip">Full copy, behaviours and a11y labels are in <code>SPEC.md</code>. Page contents are made-up skeleton sites. The tray chrome (top bar, bottom bar, dropdown) is drawn from the code, not from a device screenshot: check proportions on the phone.</p>
</div>`;

  /* ---- live phone ---- */
  const init = () => ({ ...mk(['inbox', 'cal'], 'soup', { theme: document.querySelector('#seg-theme .on').dataset.v }), screen: 'page', ov: {}, snackTxt: '' });
  let S = init(), tm;
  const box = document.getElementById('live');
  function draw() {
    const o = { live: true, ...S.ov };
    if (S.snackTxt) o.snack = snack(S.snackTxt, S.screen === 'tray' ? 'tray' : 'page');
    if (S.ov.dlgKind === 'closeall') o.dlg = closeAllDialog(S);
    if (S.ov.dlgKind === 'closepinned') o.dlg = dialog('Close pinned tab?', `Close \u201C${S.tabs.find(t => t.id === S.ov.pid).t}\u201D anyway? It is pinned. You can undo this right after.`, 'Close');
    box.innerHTML = `<div class="pw" style="width:390px;height:780px"><div style="transform-origin:0 0">${phoneHTML(S, D, S.screen, o)}</div></div>`;
  }
  const say = t => { S.snackTxt = t; clearTimeout(tm); tm = setTimeout(() => { S.snackTxt = ''; draw(); }, 2400); };
  const cur = () => S.tabs.find(t => t.id === S.cur);
  const reorder = () => { const p = S.tabs.filter(t => t.p), r = S.tabs.filter(t => !t.p); S.tabs = [...p, ...r]; };
  const closeTab = id => { const i = S.tabs.findIndex(t => t.id === id); if (i < 0) return; S.tabs.splice(i, 1); if (S.cur === id) S.cur = (S.tabs[i] || S.tabs[i - 1] || {}).id; };
  box.addEventListener('click', e => {
    const el = e.target.closest('[data-act]'); if (!el) return;
    const [a, id] = el.dataset.act.split(':');
    if (a === 'menu') S.ov = { menu: true };
    else if (a === 'close') S.ov = {};
    else if (a === 'pin') { const t = cur(); t.p = t.p ? 0 : 1; if (t.p) { S.tabs = S.tabs.filter(x => x !== t); const n = S.tabs.filter(x => x.p).length; S.tabs.splice(n, 0, t); say('Tab pinned'); } else { reorder(); say('Tab unpinned'); } S.ov = {}; }
    else if (a === 'tray') { S.screen = 'tray'; S.ov = {}; }
    else if (a === 'open') { if (S.mode === 'normal') S.cur = id; else S.cur = id; S.screen = 'page'; S.ov = {}; }
    else if (a === 'mode') { S.mode = id; S.cur = (id === 'private' ? S.priv : S.tabs)[0].id; }
    else if (a === 'overflow') S.ov = { overflow: true };
    else if (a === 'closeall') S.ov = { dlgKind: 'closeall' };
    else if (a === 'confirm') {
      if (S.ov.dlgKind === 'closeall') { const keep = S.tabs.filter(t => t.p); const n = S.tabs.length - keep.length; S.tabs = keep.length ? keep : [{ id: 'nt', t: 'New tab', h: 'about:newtab', c: '#888', l: '+' }]; if (!S.tabs.some(t => t.id === S.cur)) S.cur = (S.tabs[0] || {}).id; say(`${n} tab${n === 1 ? '' : 's'} closed`); }
      else if (S.ov.dlgKind === 'closepinned') { closeTab(S.ov.pid); say('Tab closed'); }
      S.ov = {};
    }
    else if (a === 'unpin') { const t = S.tabs.find(x => x.id === id); t.p = 0; reorder(); say(`${t.t} unpinned`); }
    draw();
  });
  /* X buttons use data-act "close:<id>", handled separately (the generic 'close' above is the scrim) */
  box.addEventListener('click', e => {
    const el = e.target.closest('[data-act^="close:"]'); if (!el) return; e.stopPropagation();
    const id = el.dataset.act.split(':')[1]; closeTab(id); say('Tab closed'); draw();
  }, true);
  if (A) box.addEventListener('dblclick', e => {
    const el = e.target.closest('.st'); if (!el) return; const id = el.dataset.act.split(':')[1];
    S.ov = { dlgKind: 'closepinned', pid: id }; draw();
  });
  document.getElementById('reset').onclick = () => { S = init(); draw(); };
  document.getElementById('seg-theme').onclick = e => {
    const b = e.target.closest('button'); if (!b) return;
    document.querySelectorAll('#seg-theme button').forEach(x => x.classList.toggle('on', x === b)); S.theme = b.dataset.v; draw();
  };
  draw();
})();
