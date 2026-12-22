/* Essentials mock. Pure string renderers plus a small click handler; not app code. */
const P = {
  back: '<path d="M19 12H5M12 19l-7-7 7-7"/>', fwd: '<path d="M5 12h14M12 5l7 7-7 7"/>', plus: '<path d="M12 5v14M5 12h14"/>',
  dots: '<circle cx="12" cy="5" r="1.4" fill="currentColor"/><circle cx="12" cy="12" r="1.4" fill="currentColor"/><circle cx="12" cy="19" r="1.4" fill="currentColor"/>',
  x: '<path d="M18 6 6 18M6 6l12 12"/>', lock: '<rect x="5" y="11" width="14" height="9" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="m20 20-4-4"/>', mark: '<path d="M6 3h12v18l-6-4-6 4z"/>',
  grid: '<rect x="4" y="4" width="7" height="7" rx="2"/><rect x="13" y="4" width="7" height="7" rx="2"/><rect x="4" y="13" width="7" height="7" rx="2"/><path d="M16.500 13.500v6M13.500 16.500h6"/>',
  home: '<path d="M4 11l8-7 8 7v9H4z"/>', up: '<path d="M19 12H5M11 6l-6 6 6 6"/>', down: '<path d="M5 12h14M13 6l6 6-6 6"/>',
  share: '<circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><path d="M8.6 13.500l6.800 4M15.400 6.500l-6.800 4"/>',
  pin: '<path d="M12 17v5M8 3h8l-1 8 3 3v3H6v-3l3-3z"/>', clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>', dl: '<path d="M12 4v11M7 11l5 5 5-5M5 20h14"/>',
  mask: '<path d="M3 9c4-3 14-3 18 0-1 7-4 10-9 10S4 16 3 9z"/>', trash: '<path d="M5 7h14M10 7V4h4v3M7 7l1 13h8l1-13"/>',
};
const ic = n => `<svg class="i" viewBox="0 0 24 24" aria-hidden="true">${P[n]}</svg>`;
const site = (id, h, t, hue) => ({ id, h, t, hue, l: h[0].toUpperCase() });
const SITES = [
  site('mail', 'mailroom.app', 'Inbox', 222), site('cal', 'tidewell.cal', 'Calendar', 160), site('notes', 'plainnotes.io', 'Notes', 28),
  site('wx', 'cloudledger.app', 'Weather', 204), site('fm', 'kettledrum.fm', 'Now playing', 330), site('rail', 'railbeacon.eu', 'Train times', 12),
  site('map', 'lanemap.city', 'Bike lane map', 262), site('news', 'morningwire.news', 'Morning Wire', 90),
];
/* Tile label: the host without its ending (mail.google.com -> mail.google, bbc.co.uk -> bbc). */
const label = h => { const p = h.replace(/^(www|m|mobile)\./, '').split('.'); if (p.length < 2) return h; p.pop(); if (p.length > 1 && ['co', 'com', 'org', 'net', 'gov', 'ac', 'edu'].includes(p[p.length - 1])) p.pop(); return p.join('.'); };
const TABS = [
  site('soup', 'slowcooker.cafe', 'Slow cooker lentil soup', 18), site('trail', 'ardenttrails.org', 'Trail report: Mt. Ardent', 190),
  site('moth', 'mothguide.net', 'Moth field guide', 310), site('rent', 'fairshare.money', 'Rent calculator', 60),
];
const MAX = 8;
const mk = o => ({ screen: 'ntp', theme: 'dark', ess: SITES.slice(0, 6), tabs: TABS, cur: 'soup', fs: 1, top: false, ...o });
const disc = (s, c = '') => `<span class="disc ${c}" style="--h:${s.hue}" aria-hidden="true">${s.l}</span>`;

function tiles(S, { add = false } = {}) {
  const cols = S.fs >= 2 ? 'c2' : S.fs >= 1.3 ? 'c3' : '';
  const t = S.ess.map(s => `<button class="et ${s.id === S.cur && S.screen !== 'ntp' ? 'on" aria-current="true' : ''}" data-a="${S.edit ? 'tile' : 'open'}:${s.id}" aria-label="${S.edit ? 'Edit ' : ''}${s.t}, ${s.h}">${disc(s)}<span class="n">${label(s.h)}</span>${S.edit ? `<span class="more">${ic('dots')}</span>` : ''}</button>`).join('');
  const plus = add && !S.edit && S.ess.length < MAX ? `<button class="et add" data-a="add"><span class="p">${ic('plus')}</span><span class="n">Add</span></button>` : '';
  return `<div class="ess ${cols}">${t}${plus}</div>`;
}
const head = (S, edit = true) => `<div class="hdr"><span>Essentials</span>${edit && S.ess.length ? `<button data-a="edit" aria-label="${S.edit ? 'Done editing Essentials' : 'Edit Essentials'}">${S.edit ? 'Done' : 'Edit'}</button>` : ''}</div>`;

function ntp(S) {
  const priv = S.theme === 'private';
  const mark = '<svg class="mark" viewBox="0 0 72 72" fill="none" aria-hidden="true"><circle cx="36" cy="36" r="24" stroke="var(--accent)" stroke-width="5"/><path d="M18 54 54 18" stroke="currentColor" stroke-width="5" stroke-linecap="round"/></svg>';
  if (priv) return `<div class="ntp">${mark}<p class="hint mid">Private tab: Null won't save history or this tab.</p></div>`;
  const empty = S.ess.length ? '' : '<p class="hint" style="margin-bottom:12px">Keep up to 8 sites one tap away. Each one stays open where you left it.</p>';
  return `<div class="ntp">${mark}${head(S)}${empty}${tiles(S, { add: true })}
<div class="hdr" style="margin-top:12px"><span>Recent tabs</span></div>${S.tabs.slice(0, 3).map(t => `<button class="rt" data-a="open:${t.id}">${disc(t, 's')}<div><b>${t.t}</b><small>${t.h}</small></div></button>`).join('')}</div>`;
}
function webpage(s) {
  return `<div class="pg" style="--pc:hsl(${s.hue} 45% 38%)"><div class="hd"><i></i>${s.h}</div><h2>${s.t}</h2><div class="img"></div><div class="ln"></div><div class="ln"></div><div class="ln s"></div><div class="ln"></div><div class="ln s"></div></div>`;
}
function toolbar(S) {
  const n = S.theme === 'private' ? 1 : S.tabs.length, page = S.screen === 'page' && [...S.ess, ...S.tabs].find(t => t.id === S.cur);
  if (S.focus) return `<div class="tb"><div class="pill focus" style="margin:0 6px"><div class="ico">${ic('search')}</div><div class="host">${page && !S.cleared ? `<span class="sel">https://${page.h}/</span>` : '<span style="color:var(--muted)">Search or enter address</span>'}</div><button class="ico" data-a="clear" aria-label="Clear">${ic('x')}</button></div></div>`;
  return `<div class="tb">${page ? `<div class="tbbtn">${ic('back')}</div>` : ''}<button class="pill" data-a="focus" aria-label="Address"><span class="ico">${ic(page ? 'lock' : 'search')}</span><span class="host"${page ? '' : ' style="color:var(--muted)"'}>${page ? page.h : 'Search or enter address'}</span></button>
<button class="tbbtn" data-a="tray" aria-label="Tabs, ${n} open"><span class="ring"><svg viewBox="0 0 40 40"><circle cx="20" cy="20" r="18" stroke="currentColor" stroke-opacity=".16" stroke-width="2.5"/><circle cx="20" cy="20" r="13" stroke="currentColor" stroke-opacity=".45" stroke-width="1.8"/></svg><b>${n}</b></span></button><button class="tbbtn" data-a="menu" aria-label="Menu">${ic('dots')}</button></div>`;
}
const KB = `<div class="kb" aria-hidden="true">${['qwertyuiop', 'asdfghjkl', 'zxcvbnm'].map(r => `<div>${[...r].map(k => `<i>${k}</i>`).join('')}</div>`).join('')}<div><i>/</i><i class="w"></i><i>.</i><i class="g">Go</i></div></div>`;

function tray(S) {
  const grid = S.tabs.map(t => `<div class="gc" data-a="open:${t.id}"><div class="gh">${disc(t, 's')}<div class="t">${t.t}</div><div class="tr">${ic('x')}</div></div><div class="gt" style="--c:hsl(${t.hue} 45% 45%)"><i></i><b></b><b class="s"></b><em></em></div></div>`).join('');
  return `<div class="tray"><div class="tbar">${S.tabs.length} tabs<div class="sp"></div><div class="tr">${ic('search')}</div><div class="tr">${ic('dots')}</div></div>
<div class="body">${S.ess.length ? head(S) + tiles(S) + '<div class="hdr" style="margin-top:4px"><span>Tabs</span></div>' : ''}<div class="grid">${grid}</div></div>
<div class="bbar"><div class="segm"><span class="on">Tabs</span><span>Private</span></div><div class="sp"></div><button class="fab" data-a="ntp" aria-label="New tab">${ic('plus')}</button></div></div>`;
}
function overlay(S) {
  const o = S.over; if (!o) return '';
  const scrim = '<div class="scrim" data-a="close"></div>';
  if (o.k === 'tile') {
    const i = S.ess.findIndex(s => s.id === o.id), s = S.ess[i]; if (!s) return '';
    const b = (a, i2, t, off) => `<button data-a="${a}:${s.id}" ${off ? 'disabled' : ''}>${ic(i2)}${t}</button>`;
    return `${scrim}<div class="pop"><div class="who">${disc(s, 's')}<span>${s.h}</span></div>${b('reset', 'home', 'Go to home page')}${b('left', 'up', 'Move earlier', i === 0)}${b('right', 'down', 'Move later', i === S.ess.length - 1)}${b('remove', 'x', 'Remove from Essentials')}</div>`;
  }
  if (o.k === 'add') return `${scrim}<div class="bs"><h3>Add to Essentials</h3><p class="hint">${S.tabs.length ? 'Choose an open tab.' : 'No open tabs to add. Open a site first, then choose Add to Essentials in its menu.'}</p>${S.tabs.map(t => `<button class="rt" data-a="addtab:${t.id}">${disc(t, 's')}<div><b>${t.t}</b><small>${t.h}</small></div></button>`).join('')}</div>`;
  if (o.k === 'menu') {
    const is = S.ess.some(s => s.id === S.cur), full = !is && S.ess.length >= MAX;
    const r = (i, t) => `<div class="mrow">${ic(i)}<span>${t}</span></div>`;
    return `${scrim}<div class="msheet"><div class="handle"></div><div class="ir"><div>${ic('fwd')}</div><div>${ic('mark')}</div><div>${ic('share')}</div><div>${ic('search')}</div></div>${r('plus', 'New tab')}${r('mask', 'New private tab')}${is ? `<button class="mrow" data-a="reset:${S.cur}">${ic('home')}<span>Go to home page</span></button>` : r('pin', 'Pin tab')}
<button class="mrow ${full ? 'off' : 'hl'}" ${full ? 'disabled' : ''} data-a="${is ? 'remove:' + S.cur : 'addtab:' + S.cur}">${ic('grid')}<span>${is ? 'Remove from Essentials' : 'Add to Essentials'}</span>${full ? '<small>8 of 8 used</small>' : ''}</button>${r('mark', 'Bookmarks')}${r('clock', 'History')}${r('dl', 'Downloads')}</div>`;
  }
  if (o.k === 'delete') return `${scrim}<div class="dlg"><h3>Delete browsing data?</h3><p>This clears history, cookies and site data. It also closes all tabs, including pinned tabs, and removes your Essentials.</p><div class="bt"><span class="q" data-a="close">Cancel</span><span data-a="wipe">Delete</span></div></div>`;
  return '';
}
function render(S) {
  let body;
  if (S.screen === 'tray') body = tray(S);
  else {
    const cur = [...S.ess, ...S.tabs].find(t => t.id === S.cur) || S.tabs[0];
    const zone = `<div class="zone"><div class="card">${S.screen === 'ntp' ? ntp(S) : webpage(cur)}</div></div>`;
    const panel = S.focus && S.screen !== 'ntp' && S.ess.length && S.theme !== 'private' ? `<div class="panel">${head(S, false)}${tiles(S)}</div>` : '';
    body = S.top ? toolbar(S) + panel + zone : zone + panel + toolbar(S);
  }
  return `<div class="status"><span>9:41</span><span><i></i><i></i></span></div>${body}${S.focus ? KB : '<div class="navbar"><b></b></div>'}${overlay(S)}${S.snack ? `<div class="snack" style="bottom:92px" role="status"><span>${S.snack}</span>${S.undo ? '<b data-a="undo">Undo</b>' : ''}</div>` : ''}`;
}
const frame = (S, stat) => `<div class="phone ${stat ? 'static' : ''} theme-${S.theme}" style="--fs:${S.fs}" ${stat ? 'inert' : ''}>${render(S)}</div>`;

/* static sheets */
const E = n => SITES.slice(0, n);
const SHEETS = {
  ntp: [[{ ess: [] }, 'First use: what it is, and how to start.'], [{}, 'Six sites. Tap one to return to where you left it.'], [{ ess: E(8), theme: 'light' }, 'Full at eight: the Add tile goes away.'], [{ edit: true }, 'Edit: tap a tile to change it. No drag needed.']],
  focus: [[{ screen: 'page', focus: true }, 'On a page. The address stays selected, so typing replaces it.'], [{ screen: 'page', focus: true, ess: E(8), theme: 'light' }, 'Eight tiles in the same places as on the new-tab page.'], [{ screen: 'page', focus: true, top: true }, 'Toolbar at the top: tiles sit under it.'], [{ focus: true }, 'On a new tab the tiles are already there, so they are not repeated.']],
  manage: [[{ screen: 'page', over: { k: 'menu' } }, 'Add from the page menu.'], [{ screen: 'page', cur: 'cal', over: { k: 'menu' }, theme: 'light' }, 'On an Essential: go home, or remove it.'], [{ screen: 'page', ess: E(8), over: { k: 'menu' }, theme: 'light' }, 'Full: the row says why it is off.'], [{ edit: true, over: { k: 'tile', id: 'cal' } }, 'Tile menu, from Edit or a long press.'], [{ over: { k: 'add' } }, 'The Add tile lists your open tabs.'], [{ ess: [], tabs: [], over: { k: 'add' } }, 'Nothing open yet.'], [{ theme: 'private' }, 'Private: no Essentials.']],
  tray: [[{ screen: 'tray' }, 'Tray: own section; the counter shows 4 tabs, not 10.'], [{ screen: 'tray', theme: 'light', ess: E(8) }, 'Light, eight tiles.'], [{ over: { k: 'delete' } }, 'Delete browsing data names Essentials.'], [{ fs: 2 }, 'Font at 200%: two columns.'], [{ fs: 2, screen: 'page', focus: true }, 'Address bar at 200%: the tiles scroll and fade at the edge.']],
};
for (const [id, list] of Object.entries(SHEETS)) document.getElementById('s-' + id).innerHTML = list.map(([o, c]) => `<figure><div class="pw">${frame(mk(o), true)}</div><figcaption>${c}</figcaption></figure>`).join('');
document.getElementById('tablet').innerHTML = `<div class="tab-frame theme-dark"><div class="strip">${E(4).map(s => `<button class="stab es" aria-label="${s.t}, ${s.h}">${disc(s, 's')}</button>`).join('')}<div class="sdiv"></div>${TABS.slice(0, 3).map((t, i) => `<div class="stab ${i ? '' : 'cur'}">${disc(t, 's')}<div class="t">${t.t}</div><div class="tr">${ic('x')}</div></div>`).join('')}<div class="snew">${ic('plus')}</div></div>${toolbar(mk({ screen: 'page' }))}<div class="card">${webpage(TABS[0])}</div></div>`;

/* live phone */
let S = mk({}), prev = null, timer;
const live = document.getElementById('live');
const draw = () => { live.innerHTML = frame(S); document.querySelectorAll('[data-set]').forEach(b => { const [k, v] = b.dataset.set.split('='); b.setAttribute('aria-pressed', String(String(k === 'n' ? S.ess.length : S[k]) === v)); }); };
const say = (m, undo) => { S.snack = m; S.undo = undo; clearTimeout(timer); timer = setTimeout(() => { S.snack = null; draw(); }, 5000); };
const move = (id, d) => { const e = [...S.ess], i = e.findIndex(s => s.id === id), j = i + d; [e[i], e[j]] = [e[j], e[i]]; S.ess = e; };
const ACT = {
  open: id => { S.cur = id; S.screen = 'page'; S.focus = S.edit = false; }, focus: () => { S.focus = true; S.cleared = S.screen === 'ntp'; S.edit = false; }, clear: () => { S.cleared ? S.focus = S.cleared = false : S.cleared = true; },
  tray: () => { S.screen = 'tray'; S.edit = false; }, ntp: () => { S.screen = 'ntp'; S.edit = false; }, menu: () => { if (S.screen === 'page') S.over = { k: 'menu' }; },
  edit: () => { S.edit = !S.edit; }, tile: id => { S.over = { k: 'tile', id }; }, add: () => { S.over = { k: 'add' }; }, close: () => { S.over = null; },
  addtab: id => { const t = S.tabs.find(x => x.id === id); prev = { ...S, over: null }; S.ess = [...S.ess, t]; S.tabs = S.tabs.filter(x => x !== t); S.over = null; say('Added to Essentials', true); },
  remove: id => { const t = S.ess.find(x => x.id === id); prev = { ...S, over: null }; S.ess = S.ess.filter(x => x !== t); S.tabs = [t, ...S.tabs]; S.over = null; if (!S.ess.length) S.edit = false; say('Moved back to your tabs', true); },
  reset: id => { S.over = null; ACT.open(id); }, left: id => move(id, -1), right: id => move(id, 1),
  undo: () => { S = { ...prev, snack: null }; }, wipe: () => { S.over = null; S.ess = []; S.tabs = []; S.screen = 'ntp'; },
};
const act = v => { const [a, id] = v.split(':'); ACT[a]?.(id); draw(); };
live.addEventListener('click', e => { const b = e.target.closest('[data-a]'); if (b && !b.disabled) act(b.dataset.a); });
live.addEventListener('contextmenu', e => { const b = e.target.closest('.et[data-a^="open:"]'); if (b) { e.preventDefault(); act('tile:' + b.dataset.a.split(':')[1]); } });
document.querySelector('.ctrl').addEventListener('click', e => {
  const b = e.target.closest('button'); if (!b) return;
  if (b.dataset.a) return act(b.dataset.a);
  const [k, v] = b.dataset.set.split('=');
  if (k === 'n') S = mk({ theme: S.theme, fs: S.fs, top: S.top, ess: E(+v) }); else S[k] = k === 'fs' ? +v : k === 'top' ? v === 'true' : v;
  draw();
});
draw();
