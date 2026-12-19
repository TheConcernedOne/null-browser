/* Builds a direction page (window.DIR = 'A' | 'B'): live phone, frame sheets (dark + light), spec tables. */
(function () {
  const D = window.DIR, A = D === 'A';
  const NAME = A ? 'A. One page from NOTICE.md' : 'B. List, tap to expand';
  const root = document.getElementById('app');
  const frame = (cap, html) => `<div class="fr"><div class="pw">${html}</div><div class="fc"><b>${cap[0]}</b>${cap[1]}</div></div>`;
  const sheet = (id, cls, frames) => `<div class="sheet ${cls}" id="${id}"><div class="frs">${frames.join('')}</div></div>`;
  const P = (S, o) => phoneHTML(S, D, o);
  function frames(theme) {
    const base = { theme, screen: 'about' };
    const flow = A ? [
      frame(['1. About', 'Two new rows after Website: Privacy notice, Open-source licenses.'], P(base, { hl: 'lib' })),
      frame(['2. Licenses', 'One scrolling page rendered from NOTICE.md. License id sits in a right-hand column.'], P({ theme, screen: 'lib' }, {})),
      frame(['3. License text', 'License texts are rows at the end of the page. A row opens the text on a page of its own, shared with B.'], P({ theme, screen: 'text', txt: 'Apache-2.0' }, {})),
    ] : [
      frame(['1. About', 'Two new rows after Website: Privacy notice, Open-source licenses.'], P(base, { hl: 'lib' })),
      frame(['2. Licenses', 'Alphabetical list. One row open at a time shows copyright, project page and a license link.'], P({ theme, screen: 'lib', open: 'okhttp' }, { to: '.li.open' })),
      frame(['3. License text', 'A page of its own, shared by every library under that license. Back returns to the open row.'], P({ theme, screen: 'text', txt: 'Apache-2.0' }, {})),
    ];
    const ctx = [
      frame(['Privacy notice row', 'Opens PRIVACY.md in a new browser tab, like Website does.'], P(base, { hl: 'privacy', bubble: { top: 590, text: 'Privacy notice. What Zen stores and what it sends. Button. Double tap to open in a browser tab.' } })),
      frame(['Licenses row', 'Title and summary are one TalkBack stop, as for every NavRow.'], P(base, { hl: 'lib', bubble: { top: 590, text: 'Open-source licenses. Libraries Zen is built with. Button.' } })),
      A ? frame(['License text row', 'Plain button row. The text page is one text block, so TalkBack reads it by line or paragraph, not as 40 stops.'], P({ theme, screen: 'lib' }, { to: '.xp', hl: 'xp', bubble: { top: 590, text: 'Apache License 2.0. Button.' } }))
        : frame(['Expanded row', 'Row announces state. Project page is a link (\u201COkHttp project page\u201D), license text is a button.'], P({ theme, screen: 'lib', open: 'okhttp' }, { to: '.li.open', hl: 'row', bubble: { top: 590, text: 'OkHttp. Apache-2.0, Square, Inc. Expanded. Button.' } })),
      frame(['Font 130%', A ? 'Library rows stack: the license id moves under the name so nothing collides.' : 'Names and summaries wrap; rows grow.'], P({ theme, screen: 'lib' }, { big: true, scroll: A ? 150 : 0 })),
      A ? frame(['End of page', 'License text rows, then the Design note.'], P({ theme, screen: 'lib' }, { scroll: 'end' }))
        : frame(['GeckoView row', 'GeckoView is MPL-2.0 and links to the MPL text, not Apache.'], P({ theme, screen: 'lib', open: 'gecko' }, { to: '.li.open' })),
    ];
    return { flow, ctx };
  }
  const F = { dark: frames('dark'), light: frames('light') };

  const spec = A ? `
<table><tr><th>Item</th><th>Direction A: one page</th></tr>
<tr><td>What it is</td><td>A single scrolling page that renders the bundled <code>NOTICE.md</code>: intro, GeckoView, Libraries (name left, license right), License texts as two rows that open the text page, Design.</td></tr>
<tr><td>Source</td><td>One file. <code>NOTICE.md</code> stays the source on GitHub; the app asset is a copy, kept equal by a unit test.</td></tr>
<tr><td>Long text</td><td>Row at the end of the page opens a text page (Apache-2.0, MPL-2.0): one text block, shared with B.</td></tr>
<tr><td>Cost</td><td>One markdown subset renderer (headings, paragraphs, table rows, links), about 80 lines. No dependency.</td></tr></table>` : `
<table><tr><th>Item</th><th>Direction B: list, tap to expand</th></tr>
<tr><td>What it is</td><td>An alphabetical list, 11 rows. Tap a row to open it (one at a time): copyright, project page, link to the license text page.</td></tr>
<tr><td>Source</td><td>A hand-kept <code>licenses.json</code> asset (name, license id, holder, copyright, URL) plus two license text files. <code>NOTICE.md</code> must be edited too, unless it is generated from the JSON.</td></tr>
<tr><td>Long text</td><td>Its own page, one per license id, shared by all libraries that use it.</td></tr>
<tr><td>Cost</td><td>Gson parse (already a dependency), a list with expand state, a text page, one more back-stack level. About 120 lines.</td></tr></table>`;

  root.innerHTML = `<div class="wrap">
<nav class="top"><a href="index.html">Overview</a><a href="a.html" class="${A ? 'cur' : ''}">Direction A</a><a href="b.html" class="${A ? '' : 'cur'}">Direction B</a></nav>
<span class="badge">Mock only, nothing is built</span>
<h1>${NAME}</h1>
<p class="sub">${A ? 'One page that shows NOTICE.md as the app\u2019s license screen. Smallest build and one source of truth.' : 'A list of libraries, each with its license and a tap-to-expand detail. Easier to scan, more data to keep in step.'}</p>
<h2>Try it</h2>
<div class="hero"><div class="ctl">
<div class="grp"><b>Theme</b><span class="seg" id="seg-theme"><button data-v="dark" class="on">Dark</button><button data-v="light">Light</button></span></div>
<div class="btns"><button id="reset">Reset</button></div>
<p class="tip" style="margin-top:12px">Tap Open-source licenses. ${A ? 'Tap a row under License texts to read the full text.' : 'Tap a library to open it, then the license link for the full text.'} Privacy shows what the row will do. The \u201Cnew row\u201D tags only mark this mock.</p>
<p class="tip">1 CSS px is 1 dp, phone 390 dp wide. Version and engine numbers are placeholders.</p></div>
<div id="live"></div></div>
<h2>Flow</h2><p class="tip">Dark</p>${sheet('sheet-flow-dark', 'dk', F.dark.flow)}<p class="tip">Light</p>${sheet('sheet-flow-light', 'lt', F.light.flow)}
<h2>TalkBack and edge states</h2><p class="tip">Dark</p>${sheet('sheet-ctx-dark', 'dk', F.dark.ctx)}<p class="tip">Light</p>${sheet('sheet-ctx-light', 'lt', F.light.ctx)}
<h2>Spec summary</h2>${spec}
<p class="tip">Full copy, behaviour, data source, build risk and the audit notes are in <code>SPEC.md</code>. Chrome (top bar, NavRow, notes) is drawn from <code>SettingsActivity.kt</code>, not from a device screenshot. Nothing here was run on a device.</p>
</div>`;

  applyScroll(root);
  /* ---- live phone ---- */
  const init = () => ({ theme: document.querySelector('#seg-theme .on').dataset.v, screen: 'about', open: null, apache: false, mpl: false, txt: 'Apache-2.0' });
  let S = init(), toast = '', tm;
  const box = document.getElementById('live');
  function draw() {
    const keep = box.querySelector('.sc'), top = keep ? keep.scrollTop : 0;
    box.innerHTML = `<div class="pw">${phoneHTML(S, D, { live: true, bubble: toast ? { top: 640, text: toast } : null })}</div>`;
    box.querySelector('.sc').scrollTop = top;
  }
  const say = t => { toast = t; clearTimeout(tm); tm = setTimeout(() => { toast = ''; draw(); }, 2600); };
  box.addEventListener('click', e => {
    const el = e.target.closest('[data-act]'); if (!el) return;
    const [a, id] = el.dataset.act.split(':');
    if (a === 'lib') { S.screen = 'lib'; box.dataset.reset = 1; }
    else if (a === 'back') { S.screen = S.screen === 'text' ? 'lib' : 'about'; }
    else if (a === 'privacy') say('Opens github.com/TheConcernedOne/zen-android-unofficial/blob/master/PRIVACY.md in a new tab.');
    else if (a === 'site') say('Opens the website in a new tab.');
    else if (a === 'li') S.open = S.open === id ? null : id;
    else if (a === 'xp') { const k = id === 'Apache-2.0' ? 'apache' : 'mpl'; S[k] = !S[k]; }
    else if (a === 'txt') { S.txt = id; S.screen = 'text'; }
    const wasScreen = box.dataset.s; draw();
    if (wasScreen !== S.screen) box.querySelector('.sc').scrollTop = 0;
    box.dataset.s = S.screen;
  });
  document.getElementById('reset').onclick = () => { S = init(); toast = ''; draw(); };
  document.getElementById('seg-theme').onclick = e => {
    const b = e.target.closest('button'); if (!b) return;
    document.querySelectorAll('#seg-theme button').forEach(x => x.classList.toggle('on', x === b)); S.theme = b.dataset.v; draw();
  };
  draw();
})();
