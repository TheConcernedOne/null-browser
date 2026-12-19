/* Render library for the licences mock. Pure string renderers; nothing here is app code. */
const IC = {
  back: '<path d="M19 12H5M12 19l-7-7 7-7"/>',
  chev: '<path d="m9 6 6 6-6 6"/>',
  chevd: '<path d="m6 9 6 6 6-6"/>',
  ext: '<path d="M14 4h6v6M20 4l-9 9M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5"/>',
  doc: '<path d="M7 3h7l5 5v13H7z"/><path d="M14 3v5h5M10 13h6M10 17h6"/>',
};
const ic = n => `<svg class="i" viewBox="0 0 24 24">${IC[n]}</svg>`;

/* Same list in A and B. Copyright holders are best-effort and must be confirmed against each project's own NOTICE at build time. */
const LIBS = [
  { id: 'androidx', n: 'AndroidX', by: 'The Android Open Source Project', c: 'Copyright The Android Open Source Project', u: 'developer.android.com/jetpack/androidx', note: 'core, appcompat, lifecycle, Room, WorkManager, DataStore, Navigation' },
  { id: 'coil', n: 'Coil', by: 'Coil Contributors', c: 'Copyright Coil Contributors', u: 'coil-kt.github.io/coil' },
  { id: 'hilt', n: 'Dagger and Hilt', by: 'Google LLC', c: 'Copyright Google LLC', u: 'dagger.dev' },
  { id: 'gecko', n: 'GeckoView', lic: 'MPL-2.0', by: 'Mozilla', c: 'Mozilla Public License 2.0', u: 'firefox-source-docs.mozilla.org/mobile/android/geckoview', note: 'the web engine' },
  { id: 'gson', n: 'Gson', by: 'Google Inc.', c: 'Copyright Google Inc.', u: 'github.com/google/gson' },
  { id: 'compose', n: 'Jetpack Compose and Material 3', by: 'The Android Open Source Project', c: 'Copyright The Android Open Source Project', u: 'developer.android.com/jetpack/compose' },
  { id: 'kotlin', n: 'Kotlin and kotlinx', by: 'JetBrains s.r.o. and contributors', c: 'Copyright JetBrains s.r.o. and Kotlin Programming Language contributors', u: 'kotlinlang.org', note: 'standard library, coroutines, datetime, serialization' },
  { id: 'mdc', n: 'Material Components for Android', by: 'Google LLC', c: 'Copyright Google LLC', u: 'github.com/material-components/material-components-android' },
  { id: 'okhttp', n: 'OkHttp', by: 'Square, Inc.', c: 'Copyright Square, Inc.', u: 'square.github.io/okhttp' },
  { id: 'readability', n: 'Readability', by: 'Arc90 Inc', c: 'Copyright (c) 2010 Arc90 Inc', u: 'github.com/mozilla/readability', note: 'reader view script, bundled' },
  { id: 'rx', n: 'RxJava 3', by: 'RxJava Contributors', c: 'Copyright (c) 2016-present, RxJava Contributors', u: 'github.com/ReactiveX/RxJava' },
].map(l => ({ lic: 'Apache-2.0', ...l }));
const LICN = { 'Apache-2.0': 'Apache License 2.0', 'MPL-2.0': 'Mozilla Public License 2.0' };
const TEXT = {
  'Apache-2.0': [['h', 'Apache License'], ['h', 'Version 2.0, January 2004'], ['p', 'http://www.apache.org/licenses/'],
    ['h', 'TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION'],
    ['p', '1. Definitions. \u201CLicense\u201D shall mean the terms and conditions for use, reproduction, and distribution as defined by Sections 1 through 9 of this document.'],
    ['p', '\u201CLicensor\u201D shall mean the copyright owner or entity authorized by the copyright owner that is granting the License.'],
    ['p', '\u201CLegal Entity\u201D shall mean the union of the acting entity and all other entities that control, are controlled by, or are under common control with that entity.'],
    ['p', '2. Grant of Copyright License. Subject to the terms and conditions of this License, each Contributor hereby grants to You a perpetual, worldwide, non-exclusive, no-charge, royalty-free, irrevocable copyright license to reproduce, prepare Derivative Works of, publicly display, publicly perform, sublicense, and distribute the Work and such Derivative Works in Source or Object form.'],
    ['p', '3. Grant of Patent License. Subject to the terms and conditions of this License, each Contributor hereby grants to You a perpetual, worldwide, non-exclusive, no-charge, royalty-free, irrevocable patent license to make, have made, use, offer to sell, sell, import, and otherwise transfer the Work\u2026'],
    ['p', '4. Redistribution. You may reproduce and distribute copies of the Work or Derivative Works thereof in any medium, with or without modifications, and in Source or Object form, provided that You give any other recipients of the Work or Derivative Works a copy of this License\u2026'],
    ['p', '\u2026 (full text continues to section 9 and the appendix)']],
  'MPL-2.0': [['h', 'Mozilla Public License Version 2.0'], ['h', '1. Definitions'],
    ['p', '1.1. \u201CContributor\u201D means each individual or legal entity that creates, contributes to the creation of, or owns Covered Software.'],
    ['p', '1.2. \u201CContributor Version\u201D means the combination of the Contributions of others (if any) used by a Contributor and that particular Contributor\u2019s Contribution.'],
    ['p', '\u2026 (full text continues)']],
};
const textHTML = k => TEXT[k].map(([t, s]) => `<p class="${t === 'h' ? 'h' : ''}">${s}</p>`).join('');
const slug = s => s.replace(/[^a-z0-9]+/gi, '-').toLowerCase();

const S_ = (S, k) => S.theme + (k || '');
function chrome(S, title, body, o = {}) {
  return `<div class="phone theme-${S.theme}${o.live ? '' : ' static'}${o.big ? ' big' : ''}">
<div class="status"><span>9:41</span><span><i></i><i></i></span></div>
<div class="tbar"><div class="bk${o.hlBack ? ' hl' : ''}" data-act="back" role="button" aria-label="Back">${ic('back')}</div><div class="tt">${title}</div></div>
<div class="zone"><div class="card"><div class="sc" ${o.scroll != null ? `data-scroll="${o.scroll}"` : ''} ${o.to ? `data-to="${o.to}"` : ''}>${body}</div>${o.fade ? '<div class="fade"></div>' : ''}</div></div>
<div class="navbar"><b></b></div>${o.over || ''}</div>`;
}

/* ---- About (shared). Mirrors AboutSettings, SettingsActivity.kt:852-895, plus the new rows. ---- */
function aboutBody(S, o = {}) {
  const nav = (t, s, act, cls = '') => `<div class="row nav ${cls}" data-act="${act}"><div class="tx"><div class="t">${t}</div><div class="s">${s}</div></div><div class="ch">${ic('chev')}</div></div>`;
  return `<div class="row"><div class="tx"><div class="t">Zen Android (unofficial)</div><div class="s">Version 0.9.0</div></div></div>
<div class="row"><div class="tx"><div class="t">Web engine</div><div class="s">GeckoView 134.0</div></div></div>
<div class="row"><div class="tx"><div class="t">Check for updates</div><div class="s">Check GitHub once a day when you open Zen. No usage data is sent.</div></div><div class="sw"></div></div>
<div class="btn">Check for updates</div>
${nav('Website', 'zen-android.j4515415.workers.dev', 'site')}
${nav('Privacy notice', 'What Zen stores and what it sends', 'privacy', 'new' + (o.hl === 'privacy' ? ' hl' : ''))}
${nav('Open-source licenses', 'Libraries Zen is built with', 'lib', 'new' + (o.hl === 'lib' ? ' hl' : ''))}
<div class="note">Zen has no account and sends no usage data. Searches go to the search engine you choose.</div>
<div class="note">An unofficial community project. It is not made or endorsed by the Zen Browser team or Mozilla. Open source under the Mozilla Public License 2.0.</div>
<div class="div"></div><div class="grp">For developers</div>
<div class="row"><div class="tx"><div class="t">Remote debugging via USB</div><div class="s">Lets a computer inspect pages on this phone.</div></div><div class="sw" style="background:var(--layer2)"></div></div>`;
}

/* ---- Direction A: one page that renders NOTICE.md ---- */
function pageA(S, o = {}) {
  const rows = LIBS.filter(l => l.id !== 'gecko').map(l => `<div class="lib" role="text"><div>${l.n}${l.note ? `<small>${l.note}</small>` : ''}</div><span>${l.lic}</span></div>`).join('');
  const xp = (k, hl) => `<div class="xp${hl ? ' hl' : ''}" data-act="txt:${k}" role="button"><span>${LICN[k]}</span><span class="ch">${ic('chev')}</span></div>`;
  return `<div class="pg">
<p>Zen is open source under the Mozilla Public License 2.0. It is built on the engine and libraries below, each under its own license.</p>
<h2>GeckoView, the web engine</h2>
<p>Mozilla\u2019s Gecko engine, under the Mozilla Public License 2.0, used unmodified from Mozilla\u2019s Maven repository.</p>
<div class="lnk" role="link">Gecko source code ${ic('ext')}</div>
<h2>Libraries</h2>
${rows}
<p class="m" style="margin-top:12px">Libraries used only for tests are not part of the app and are not listed.</p>
<h2>License texts</h2>
${xp('Apache-2.0', o.hl === 'xp')}${xp('MPL-2.0')}
<div style="box-shadow:inset 0 1px 0 var(--hair)"></div>
<h2>Design</h2>
<p class="m">The visual design takes ideas from Zen Browser\u2019s desktop interface. It does not contain Zen Browser\u2019s source code or its logo.</p>
</div>`;
}

/* ---- Direction B: list, tap to expand, license text on its own page ---- */
function listB(S, o = {}) {
  const items = LIBS.map(l => {
    const open = S.open === l.id;
    return `<div class="li${open ? ' open' : ''}"><div class="row${open && o.hl === 'row' ? ' hl' : ''}" data-act="li:${l.id}" role="button" aria-expanded="${open}"><div class="tx"><div class="t">${l.n}</div><div class="s">${l.lic} \u00B7 ${l.by}</div></div><div class="ch">${ic('chevd')}</div></div>${open ? `<div class="ex"><p class="c" style="color:var(--muted)">${l.c}</p>${l.note ? `<p class="c" style="color:var(--muted)">${l.note[0].toUpperCase() + l.note.slice(1)}</p>` : ''}<div class="lk" role="link">Project page ${ic('ext')}</div><div class="lk" role="button" data-act="txt:${l.lic}">${LICN[l.lic]} text ${ic('chev')}</div></div>` : ''}</div>`;
  }).join('');
  return `<div class="note" style="padding-top:12px">Zen is open source under the Mozilla Public License 2.0. These libraries are built into the app.</div>${items}<div class="note" style="padding-bottom:16px">Libraries used only for tests are not part of the app and are not listed.</div><div class="div"></div><div class="note" style="padding-bottom:16px">The visual design takes ideas from Zen Browser\u2019s desktop interface. It does not contain Zen Browser\u2019s source code or its logo.</div>`;
}
function textB(S) {
  const k = S.txt || 'Apache-2.0', n = LIBS.filter(l => l.lic === k).length;
  return `<div class="pg"><p class="m">Used by ${n} ${n === 1 ? 'library' : 'libraries'} in Zen.</p><div class="ltx">${textHTML(k)}</div></div>`;
}

/* ---- phone assembler ---- */
function phoneHTML(S, D, o = {}) {
  const A = D === 'A', scr = S.screen;
  let title, body;
  if (scr === 'about') { title = 'About'; body = aboutBody(S, o); }
  else if (scr === 'lib') { title = 'Open-source licenses'; body = A ? pageA(S, o) : listB(S, o); }
  else { title = LICN[S.txt || 'Apache-2.0']; body = textB(S); }
  const bubble = o.bubble ? `<div class="tbk" style="top:${o.bubble.top}px"><b>TalkBack reads</b>${o.bubble.text}</div>` : '';
  return chrome(S, title, body, { ...o, over: bubble, fade: o.fade });
}
function applyScroll(root) {
  root.querySelectorAll('[data-scroll]').forEach(el => { const v = el.dataset.scroll; el.scrollTop = v === 'end' ? 1e5 : +v; });
  root.querySelectorAll('[data-to]').forEach(el => { const t = el.querySelector(el.dataset.to); if (t) el.scrollTop = t.offsetTop - 12; });
}
