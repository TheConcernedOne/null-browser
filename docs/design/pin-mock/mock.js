/* Render library for the pin-tab mock. Pure string renderers; nothing here is app code. */
const IC = {
  back: '<path d="M19 12H5M12 19l-7-7 7-7"/>',
  fwd: '<path d="M5 12h14M12 5l7 7-7 7"/>',
  dots: '<circle cx="12" cy="5" r="1.6" fill="currentColor"/><circle cx="12" cy="12" r="1.6" fill="currentColor"/><circle cx="12" cy="19" r="1.6" fill="currentColor"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  x: '<path d="M18 6 6 18M6 6l12 12"/>',
  check: '<path d="M5 12.5l4.5 4.5L19 7.5"/>',
  lock: '<rect x="5" y="11" width="14" height="9" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="m20 20-4-4"/>',
  star: '<path d="M6 3h12v18l-6-4-6 4z"/>',
  share: '<circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><path d="M8.6 13.5l6.8 4M15.4 6.5l-6.8 4"/>',
  clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  dl: '<path d="M12 4v11M7 11l5 5 5-5M5 20h14"/>',
  link: '<path d="M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1"/>',
  desk: '<rect x="3" y="4" width="18" height="12" rx="2"/><path d="M8 21h8M12 16v5"/>',
  home: '<path d="M4 11l8-7 8 7v9H4z"/>',
  mask: '<path d="M3 9c4-3 14-3 18 0-1 7-4 10-9 10S4 16 3 9z"/><circle cx="9" cy="12" r="1.2"/><circle cx="15" cy="12" r="1.2"/>',
  find: '<circle cx="10" cy="10" r="6"/><path d="m21 21-6-6"/>',
  pin: '<path d="M12 17v5"/><path d="M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8a2 2 0 0 0 0 4 1 1 0 0 1 1 1z"/>',
  pinf: '<path d="M12 17v5"/><path fill="currentColor" d="M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8a2 2 0 0 0 0 4 1 1 0 0 1 1 1z"/>',
  pinoff: '<path d="M12 17v5"/><path d="M9 10.76a2 2 0 0 1-1.11 1.79l-1.78.9A2 2 0 0 0 5 15.24V16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1v-.76a2 2 0 0 0-1.11-1.79l-1.78-.9A2 2 0 0 1 15 10.76V7a1 1 0 0 1 1-1 2 2 0 0 0 0-4H8a2 2 0 0 0 0 4 1 1 0 0 1 1 1z"/><path d="M3 3l18 18"/>',
};
const ic = (n, s) => `<svg class="i" viewBox="0 0 24 24"${s ? ` style="width:${s}px;height:${s}px"` : ''}>${IC[n]}</svg>`;

const T0 = [
  { id: 'inbox', t: 'Inbox', h: 'mailroom.app', c: '#3F6FD8', l: 'I' },
  { id: 'cal', t: 'Calendar', h: 'tidewell.cal', c: '#2F8F6B', l: 'C' },
  { id: 'notes', t: 'Notes', h: 'plainnotes.io', c: '#B5651D', l: 'N' },
  { id: 'soup', t: 'Slow cooker lentil soup', h: 'slowcooker.cafe', c: '#C2603A', l: 'S' },
  { id: 'trail', t: 'Trail report: Mt. Ardent', h: 'ardenttrails.org', c: '#3C7A8C', l: 'T' },
  { id: 'bike', t: 'Bike lane map', h: 'lanemap.city', c: '#6B5CC0', l: 'B' },
  { id: 'pantry', t: 'Pantry inventory', h: 'pantry.tools', c: '#8A8F2A', l: 'P' },
  { id: 'moth', t: 'Moth field guide', h: 'mothguide.net', c: '#A04870', l: 'M' },
  { id: 'rent', t: 'Rent calculator', h: 'fairshare.money', c: '#2C7F9E', l: 'R' },
  { id: 'train', t: 'Train times', h: 'railbeacon.eu', c: '#B8532F', l: 'T' },
  { id: 'wx', t: 'Weather', h: 'cloudledger.app', c: '#4A6FA5', l: 'W' },
  { id: 'music', t: 'Now playing', h: 'kettledrum.fm', c: '#C2417A', l: 'K' },
];
const P0 = [
  { id: 'p1', t: 'Draft: weekend plans', h: 'private.example', c: '#6B5CC0', l: 'D' },
  { id: 'p2', t: 'Gift ideas', h: 'giftlist.example', c: '#A04870', l: 'G' },
];
/* state: pins = ids in pin order (pinned tabs sit first, in pin order); cur = id; n = tabs kept */
const mk = (pins, cur, o = {}) => {
  const base = (o.only ? T0.filter(t => o.only.includes(t.id)) : T0).map(t => ({ ...t }));
  const pinned = pins.map(id => base.find(t => t.id === id)).filter(Boolean).map(t => ({ ...t, p: 1 }));
  const rest = base.filter(t => !pins.includes(t.id));
  return { tabs: [...pinned, ...rest], cur, mode: 'normal', priv: P0.map(t => ({ ...t })), theme: 'dark', ...o };
};

/* ------------------------------------------------------------------ page screen */
const statusBar = () => '<div class="status"><span>9:41</span><span><i></i><i></i></span></div>';
const navBar = () => '<div class="navbar"><b></b></div>';

function thumb(t) { return `<div class="gt" style="--c:${t.c}"><i></i><b></b><b class="s"></b><em></em><b></b></div>`; }

function pageScreen(S, o = {}) {
  const list = S.mode === 'private' ? S.priv : S.tabs, cur = list.find(t => t.id === S.cur) || list[0];
  const priv = S.mode === 'private';
  const pill = `<div class="pill"><div class="ico">${ic(priv ? 'mask' : 'lock')}</div><div class="host">${cur.h}</div><div class="ico"></div></div>`;
  const ring = `<div class="tbbtn"><div class="ring"><svg viewBox="0 0 40 40"><circle cx="20" cy="20" r="18" stroke="currentColor" stroke-opacity=".16" stroke-width="2.5"/><circle cx="20" cy="20" r="13" stroke="currentColor" stroke-opacity=".45" stroke-width="1.8"/>${priv ? '<circle cx="20" cy="20" r="9" stroke="var(--accent)" stroke-width="1.8"/>' : ''}</svg><b data-act="tray">${list.length}</b></div></div>`;
  return `${statusBar()}<div class="zone"><div class="card"><div class="pg" style="--pc:${cur.c}"><div class="hd"><i></i>${cur.h}</div><h2>${cur.t}</h2><div class="meta">${cur.h} &middot; 4 min read</div><div class="img"></div><div class="ln"></div><div class="ln"></div><div class="ln s"></div><div class="ln"></div><div class="ln"></div><div class="ln s"></div></div></div></div>
<div class="tb"><div class="tbbtn">${ic('back')}</div>${pill}${ring}<div class="tbbtn" data-act="menu">${ic('dots')}</div></div>${navBar()}`;
}

function menuSheet(S, o = {}) {
  const list = S.mode === 'private' ? S.priv : S.tabs, cur = list.find(t => t.id === S.cur) || list[0];
  const priv = S.mode === 'private';
  const pinRow = priv ? '' : `<div class="mrow ${o.hl ? 'hl' : ''}" data-act="pin">${ic(cur.p ? 'pinoff' : 'pin')}<span>${cur.p ? 'Unpin tab' : 'Pin tab'}</span></div>`;
  const rows = [
    ['plus', 'New tab'], ...(S.privateHidden ? [] : [['mask', 'New private tab']]), 'PIN',
    ['star', 'Bookmarks'], ['clock', 'History'], ['dl', 'Downloads'],
    ...(priv ? [] : [['home', 'Add to home screen']]), ['link', 'Copy link'], ['desk', 'Desktop site'],
  ];
  return `<div class="scrim" data-act="close"></div><div class="msheet"><div class="handle"></div>
<div class="ir"><div>${ic('fwd')}</div><div>${ic('star')}</div><div>${ic('share')}</div><div>${ic('find')}</div></div>
${rows.map(r => r === 'PIN' ? pinRow : `<div class="mrow">${ic(r[0])}<span>${r[1]}</span>${r[1] === 'Desktop site' ? '<i class="sw"></i>' : ''}</div>`).join('')}</div>`;
}

/* ------------------------------------------------------------------ tray screen */
function gridCard(t, D, o) {
  const cls = ['gc', t.id === o.cur ? 'cur' : ''].join(' ');
  const nudge = o.nudge === t.id ? 'style="transform:translateX(18px)"' : '';
  let tr;
  if (t.p && D === 'B') tr = `<div class="tr pinbtn" data-act="unpin:${t.id}" aria-label="Unpin ${t.t}">${ic('pinf')}</div>`;
  else tr = `<div class="tr" data-act="close:${t.id}">${ic('x')}</div>`;
  const chk = o.sel && o.sel.includes(t.id) ? `<div class="chk">${ic('check')}</div>` : '';
  return `<div class="${cls}" ${nudge} data-act="open:${t.id}">${chk}<div class="gh"><div class="av" style="--c:${t.c}">${t.l}</div><div class="t">${t.t}</div>${o.sel ? '' : tr}</div>${thumb(t)}</div>`;
}
function shelfTile(t, o) {
  const chk = o.sel && o.sel.includes(t.id) ? `<div class="chk" style="right:-4px;top:-4px">${ic('check')}</div>` : '';
  const nudge = o.nudge === t.id ? 'transform:translateX(6px);' : '';
  return `<div class="st ${t.id === o.cur ? 'cur' : ''}" style="position:relative;${nudge}" data-act="open:${t.id}">${chk}<div class="av l" style="--c:${t.c}">${t.l}</div><div class="t">${t.t}</div></div>`;
}

function trayScreen(S, D, o = {}) {
  const priv = S.mode === 'private';
  const list = priv ? S.priv : S.tabs;
  const pins = list.filter(t => t.p), rest = list.filter(t => !t.p);
  const oo = { ...o, cur: S.cur };
  let body;
  if (priv) body = `<div class="grid">${list.map(t => gridCard(t, D, oo)).join('')}</div>`;
  else if (D === 'A' && pins.length) {
    body = `<div class="sec">Pinned</div><div class="shelf">${pins.map(t => shelfTile(t, oo)).join('')}</div>
<div class="sec gap">Tabs</div>${rest.length ? `<div class="grid">${rest.map(t => gridCard(t, D, oo)).join('')}</div>` : '<div class="empty">No other tabs.<br>Tap + to open one.</div>'}`;
  } else if (D === 'B' && pins.length % 2 === 1 && rest.length) {
    body = `<div class="grid">${pins.map(t => gridCard(t, D, oo)).join('')}<div></div>${rest.map(t => gridCard(t, D, oo)).join('')}</div>`;
  } else body = `<div class="grid">${list.map(t => gridCard(t, D, oo)).join('')}</div>`;
  const n = list.length;
  const title = o.sel ? `${o.sel.length} selected` : (priv ? `${n} private tab${n === 1 ? '' : 's'}` : `${n} tab${n === 1 ? '' : 's'}`);
  const selHasPin = o.sel && o.sel.some(id => (list.find(t => t.id === id) || {}).p);
  const bar = o.sel
    ? `<div class="tbar"><div class="sel-x">${ic('x')}</div>${title}<div class="sp"></div>${selHasPin ? '<div class="act q">Unpin</div>' : ''}<div class="act">Close tabs</div></div>`
    : `<div class="tbar">${title}</div>`;
  const nonp = rest.length;
  return `${statusBar()}<div class="tray">${bar}<div class="scroll">${body}</div>
<div class="bbar"><div class="segm"><span class="${priv ? '' : 'on'}" data-act="mode:normal">Tabs</span><span class="${priv ? 'on' : ''}" data-act="mode:private">Private</span></div><div class="sp"></div><div class="tbbtn" data-act="overflow">${ic('dots')}</div><div class="fab">${ic('plus')}</div></div></div>${navBar()}`;
}
function overflowMenu(S, o = {}) {
  const priv = S.mode === 'private';
  const pins = S.tabs.filter(t => t.p).length, rest = S.tabs.length - pins;
  const label = priv ? 'Close all private tabs' : pins ? 'Close all unpinned tabs' : 'Close all tabs';
  const dis = !priv && pins && !rest;
  return `<div class="scrim" data-act="close"></div><div class="menu">${priv ? '' : '<div>Recently closed</div><div>Select tabs</div>'}<div>Tab settings</div><div class="${dis ? 'dis' : ''} ${o.hl ? 'hl' : ''}" data-act="${dis ? '' : 'closeall'}">${label}</div></div>`;
}

/* ------------------------------------------------------------------ overlays */
const snack = (txt, pos, act) => `<div class="snack" style="${pos === 'tray' ? 'bottom:92px' : 'bottom:100px'}"><span>${txt}</span>${act ? `<b>${act}</b>` : ''}</div>`;
const dialog = (h, p, ok, q = 'Cancel') => `<div class="scrim"></div><div class="dlg"><h3>${h}</h3><p>${p}</p><div class="bt"><span class="q" data-act="close">${q}</span><span data-act="confirm">${ok}</span></div></div>`;
const talkback = (items, top) => `<div class="scrim"></div><div class="tbk" style="top:${top}px"><div class="cap">TalkBack actions</div>${items.map(i => `<div>${i}</div>`).join('')}</div>`;
const closeAllDialog = S => {
  const pins = S.tabs.filter(t => t.p).length, rest = S.tabs.length - pins;
  return pins
    ? dialog('Close all unpinned tabs?', `${rest} tab${rest === 1 ? '' : 's'} will close. ${pins} pinned tab${pins === 1 ? ' stays' : 's stay'} open. You can undo this right after.`, 'Close all')
    : dialog('Close all tabs?', `All ${S.tabs.length} tabs here will close. You can undo this right after.`, 'Close all');
};

/* ------------------------------------------------------------------ assemble */
function phoneHTML(S, D, screen, o = {}) {
  const theme = S.mode === 'private' ? 'private' : S.theme;
  let inner = screen === 'tray' ? trayScreen(S, D, o) : pageScreen(S, o);
  if (o.menu) inner += menuSheet(S, o);
  if (o.overflow) inner += overflowMenu(S, o);
  if (o.dlg) inner += o.dlg;
  if (o.tbk) inner += o.tbk;
  if (o.snack) inner += o.snack;
  return `<div class="phone theme-${theme}${o.live ? '' : ' static'}">${inner}</div>`;
}
const PS = 0.6; // static frame scale
const frameHTML = (S, D, screen, o, cap, ttl) => `<div class="fr"><div class="pw" style="width:${390 * PS}px;height:${780 * PS}px"><div style="transform:scale(${PS});transform-origin:0 0">${phoneHTML(S, D, screen, o)}</div></div><div class="fc"><b>${ttl}</b>${cap}</div></div>`;

function stripHTML(S, D, ttl, cap) {
  const pins = S.tabs.filter(t => t.p), rest = S.tabs.filter(t => !t.p).slice(0, D === 'A' ? 4 : 2);
  const pt = t => D === 'A'
    ? `<div class="stab ic ${t.id === S.cur ? 'cur' : ''}" title="${t.t}"><div class="av" style="--c:${t.c}">${t.l}</div></div>`
    : `<div class="stab p ${t.id === S.cur ? 'cur' : ''}"><div class="av" style="--c:${t.c}">${t.l}</div><div class="t">${t.t}</div><div class="tr">${ic('pinf')}</div></div>`;
  const nt = t => `<div class="stab ${t.id === S.cur ? 'cur' : ''}"><div class="av" style="--c:${t.c}">${t.l}</div><div class="t">${t.t}</div><div class="tr">${ic('x')}</div></div>`;
  const cur = S.tabs.find(t => t.id === S.cur);
  const html = `<div class="tab-frame theme-${S.theme}"><div class="strip">${pins.map(pt).join('')}${pins.length ? '<div class="sdiv"></div>' : ''}${rest.map(nt).join('')}<div class="snew">${ic('plus')}</div></div>
<div class="tb" style="margin-top:0"><div class="tbbtn">${ic('back')}</div><div class="pill" style="max-width:420px"><div class="ico">${ic('lock')}</div><div class="host">${cur.h}</div></div><div style="flex:1"></div><div class="tbbtn">${ic('dots')}</div></div>
<div class="card"><div class="pg" style="--pc:${cur.c}"><div class="hd"><i></i>${cur.h}</div><h2>${cur.t}</h2><div class="ln"></div><div class="ln s"></div></div></div></div>`;
  return `<div class="fr wide"><div class="pw" style="width:${840 * .78}px;height:${250 * .78}px"><div style="transform:scale(.78);transform-origin:0 0">${html}</div></div><div class="fc" style="max-width:none"><b>${ttl}</b>${cap}</div></div>`;
}

/* frame sets: every direction shares the menu, differs in tray/strip/protection */
function framesFor(D, theme) {
  const m = (pins, cur, o = {}) => mk(pins, cur, { theme, ...o });
  const A = D === 'A';
  const base = ['inbox', 'cal'];
  const flow = [
    frameHTML(m(base, 'soup'), D, 'page', { menu: true, hl: true }, 'The only new entry point. Sits under New private tab, with the other tab actions. Pressed state shown.', '1. Page menu: Pin tab'),
    frameHTML(m([...base, 'soup'], 'soup'), D, 'page', { snack: snack('Tab pinned', 'page') }, 'Nothing else on the page changes, so a short confirmation is needed. No Undo: Unpin tab is the reverse.', '2. After pinning'),
    frameHTML(m([...base, 'soup'], 'soup'), D, 'page', { menu: true, hl: true }, 'Same row flips to Unpin tab. The menu is the only state indicator on the page.', '3. Page menu: Unpin tab'),
    frameHTML(m([...base, 'soup'], 'soup'), D, 'tray', {}, A ? 'Pinned shelf: compact tiles, no close X, then the normal grid under a Tabs label.' : 'Pinned cards come first in the same grid. The close X becomes a filled pin that unpins.', '4. Tab tray, 3 pinned'),
    frameHTML(m([], 'soup'), D, 'tray', {}, 'No pins: identical to today. No section labels, no empty "Pinned" placeholder.', '5. Tab tray, none pinned'),
  ];
  const pr = [
    frameHTML(m([...base, 'soup'], 'trail'), D, 'tray', { nudge: 'cal', snack: snack('Pinned tabs stay put', 'tray', 'Unpin') }, 'Swipe on a pinned tile is blocked: it nudges (6 dp on the shelf, 18 dp on a card) and springs back. The snackbar action Unpin is the way out, so the message is never a dead end.', '1. Swipe a pinned tab'),
    A
      ? frameHTML(m([...base, 'soup'], 'trail'), D, 'tray', { sel: ['cal'], dlg: dialog('Close pinned tab?', 'Close \u201CCalendar\u201D anyway? It is pinned. You can undo this right after.', 'Close') }, 'A: closing a pinned tab is deliberate: long-press to select, Close tabs, then confirm. One prompt, only when a pinned tab is in the selection. Selection also offers Unpin.', '2. Close a pinned tab (A)')
      : frameHTML(m([...base.slice(0, 1), 'soup'], 'trail'), D, 'tray', { snack: snack('Calendar unpinned', 'tray', 'Undo') }, 'B: the filled pin is a button, 48 dp. One tap unpins; the card drops into the grid with an X, and Undo re-pins it. Closing is then a normal close with Undo. No prompt.', '2. Tap the pin (B)'),
    frameHTML(m([...base, 'soup'], 'trail'), D, 'tray', { overflow: true, hl: true }, 'The label changes only when pins exist, so it never says something untrue.', '3. Tray menu'),
    frameHTML(m([...base, 'soup'], 'trail'), D, 'tray', { dlg: closeAllDialog(m([...base, 'soup'], 'trail')) }, 'Close all skips pinned tabs. The count is spelled out. Existing wording kept where it still applies.', '4. Close all unpinned'),
    frameHTML(m([...base, 'soup'], 'trail'), D, 'tray', { tbk: talkback(A ? ['Unpin tab', 'Move earlier', 'Move later', 'Close tab (asks first)'] : ['Unpin tab', 'Move earlier', 'Move later'], 200) }, 'TalkBack custom actions on a pinned tab. A keeps "Close tab" but it asks; B drops it, Unpin tab comes first.', '5. TalkBack actions'),
  ];
  const all4 = m(['inbox', 'cal', 'notes', 'soup'], 'soup', { only: ['inbox', 'cal', 'notes', 'soup'] });
  const pins8 = m(['inbox', 'cal', 'notes', 'soup', 'trail', 'bike', 'pantry', 'moth'], 'soup');
  const ed = [
    frameHTML(all4, D, 'tray', { overflow: true }, A ? 'Every tab pinned: Tabs section shows a short empty state. "Close all unpinned tabs" is disabled.' : 'Every tab pinned: just pinned cards. "Close all unpinned tabs" is disabled.', '1. All tabs pinned'),
    frameHTML(pins8, D, 'tray', {}, A ? '8 pins: the shelf wraps to three rows and scrolls with the list (not sticky). Past ~9 the shelf costs more space than it saves.' : '8 pins: four rows of cards before the first normal tab. Same grid, so nothing new to scroll.', '2. Eight pinned'),
    frameHTML(m([...base], 'soup'), D, 'page', { snack: snack('Tab pinned and removed from \u201CReading\u201D', 'page', 'Undo') }, 'Pinning a grouped tab pulls it out of its group (Chrome does the same). Undo puts it back in the group and unpins it.', '3. Pin a tab in a group'),
    frameHTML(m(base, 'soup', { mode: 'private' }), D, 'page', { menu: true }, 'Private tabs are not stored, so they cannot be pinned. The row is hidden, as Add to home screen is today.', '4. Private page menu'),
    frameHTML(m(base, 'soup', { mode: 'private' }), D, 'tray', {}, 'Private tray: no pins, no labels, unchanged.', '5. Private tray'),
  ];
  const strips = [stripHTML(m([...base, 'soup'], 'trail'), D, 'Tablet strip (smallest width 600 dp or more)', A ? 'A: pinned tabs are 48 dp favicon-only tabs at the start, a divider, then normal tabs. Tooltip / TalkBack carry the title.' : 'B: pinned tabs keep their title; the close X is a filled pin that unpins. Divider after the last pinned tab.')];
  return { flow, pr, ed, strips };
}
