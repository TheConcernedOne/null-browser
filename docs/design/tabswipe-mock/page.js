/* Builds a direction page from window.DIR ("A" | "B"). */
(function () {
  const D = window.DIR, TS = window.TabSwipe, cfg = TS.CFG[D];
  const COPY = {
    A: {
      name: 'Direction A: Slide the pill',
      lead: 'Only the address pill moves. It travels one and a half times the finger, the next or previous tab\u2019s pill slides in beside it, and the page stays put until you let go. Then the page swaps with a 120 ms crossfade and a small "4 of 7" chip tells you where you landed.',
      feel: 'Quiet. The chrome reacts, the page does not. Matches "the page is the hero".',
      cost: 'Toolbar-only. No page snapshots, no change to the GeckoView surface.',
      frames: [
        ['0 ms', 'Rest', 'Pill at rest. Page, tab count and buttons untouched.', {}],
        ['60 ms', 'Past touch slop', 'Finger moved 24 dp, the pill 36 dp. It fades a little; the next tab\u2019s pill peeks in from the right.', { dx: -24 }],
        ['180 ms', 'Armed at 48 dp', 'Finger 52 dp, pill 78 dp. The incoming pill shows its host, takes the stronger layer with a 1 dp accent edge, and one tick fires. Letting go here switches.', { dx: -52 }],
        ['+90 ms', 'Released, settling', 'Pill finishes the slide (220 ms), page crossfades under it.', { dx: -100, fade: .2 }],
        ['+240 ms', 'Landed', 'New tab is live. A "4 of 7" chip shows for 1.5 s (group name when the tab is in a group).', { idx: 3, chip: true }],
        ['any', 'First tab, swipe right', 'No neighbour: the pill resists (cap 28 dp of pill travel), a reject tick fires once, it eases back in 120 ms. No wrap.', { idx: 0, dx: 60 }],
      ],
      spec: [
        ['Pill travel', '1.5x the finger (gain 1.5)', 'Whole pill, 204 dp wide, moves inside the 212 dp slot; slot edges fade over 10 dp. The finger is not on the pill\u2019s own content, so 1:1 is not needed, and 1.5x lets the next host show within a short, one-handed thumb travel.'],
        ['Neighbour', 'Pill of tab n\u00b11, 8 dp gap', 'Host text only (the pill has no favicon today). While dragging, lock and reload icons hide and the neighbour\u2019s host starts 14 dp from its edge. Opacity 0.4 to 1 and current 1 to 0.4 across the travel.'],
        ['Commit distance', '48 dp of finger (72 dp of pill), or fling \u2265 500 dp/s after \u2265 24 dp', '72 dp is 34% of the slot. A fling against the drag direction cancels.'],
        ['Commit anim', '220 ms, Standard (0.2, 0, 0, 1)', 'Pill slides the remaining distance. Page crossfade 120 ms starts at 100 ms.'],
        ['Cancel anim', '220 ms, Standard', 'Pill returns to rest.'],
        ['End of list', 'Rubber band, cap 28 dp of pill (19 dp of finger), return 120 ms Standard', 'No overshoot (house rule: "short, ease-out, no overshoot"). No wrap. One reject tick when the cap is first reached.'],
        ['Position chip', '1.5 s hold, 120 ms fade, 28 dp tall, up to toolbar width', 'Title Small, tonal fill (Tile Strong). Not accent: nothing here is pressable. Also announced by TalkBack, so the hold is not the only way to read it.'],
      ],
      risk: [
        ['Easy', 'The gesture lives on the toolbar slot in <code>ZenChrome.kt:284</code> (a <code>pointerInput</code> on a Box around the <code>BasicTextField</code>). Idle state draws only the host over an alpha-0 editor (<code>ZenChrome.kt:426-438</code>), so taking horizontal drags costs no visible URL scrolling.'],
        ['Easy', 'Neighbour pill needs only <code>host</code> of tabs n\u00b11, already in <code>MainViewModel.tabs</code> / <code>privateTabs</code> (<code>:154,158</code>). Commit is <code>selectTab</code> (<code>:512</code>).'],
        ['Medium', 'Page crossfade needs the target tab\u2019s thumbnail (<code>ThumbnailStore</code>, a memory-wave lock file). Fallback: no crossfade, instant swap under the sliding pill; the mock still reads fine.'],
        ['Medium', 'Taps must still reach the site-info and reload buttons inside the pill, and a drag that starts on them must still win once past slop: intercept in the Initial pass only after the slop test.'],
      ],
    },
    B: {
      name: 'Direction B: Page carries',
      lead: 'The page card travels with the swipe. The next or previous tab\u2019s page (its thumbnail) slides in beside it, and the address pill stays still while its text slides over to the new host. The finger moves 64 dp; the page moves twice as far.',
      feel: 'Richer and more physical, closer to a native tab pager. The page itself reacts.',
      cost: 'Moves the GeckoView surface. Needs page snapshots of two tabs at drag start.',
      frames: [
        ['0 ms', 'Rest', 'Pill and page at rest.', {}],
        ['60 ms', 'Past touch slop', 'Finger 24 dp: the page card has moved 48 dp and the next tab\u2019s card shows at the edge.', { dx: -24 }],
        ['180 ms', 'Armed at 64 dp', 'Pill text has swapped to the new host; the pill takes the stronger layer; one tick haptic.', { dx: -70 }],
        ['+90 ms', 'Released, settling', 'Cards finish the slide in 220 ms.', { dx: -110 }],
        ['+240 ms', 'Landed', 'New tab is live. No chip: the motion already told you where you went.', { idx: 3 }],
        ['any', 'First tab, swipe right', 'No neighbour: the page card resists (cap 28 dp of page travel) and eases back in 120 ms. No wrap.', { idx: 0, dx: 60 }],
      ],
      spec: [
        ['Page travel', '2.0x the finger (gain 2.0)', 'The finger is on the toolbar, not on the page, so 1:1 is not needed. 64 dp of finger moves the page 128 dp.'],
        ['Neighbour', 'Thumbnail card of tab n\u00b11, 8 dp gap', 'Same 16 dp radius and hairline. Ground shows through the gap.'],
        ['Pill', 'Static; host text crossfades and slides 12 dp', 'Old host gone by 50% of the commit distance, new host in by 100% (armed).'],
        ['Commit distance', '64 dp, or fling \u2265 500 dp/s after \u2265 24 dp', 'Page has then moved 128 dp (37% of the 348 dp card).'],
        ['Commit anim', '220 ms, Standard (0.2, 0, 0, 1)', 'Cards slide the remaining distance, live page replaces the thumbnail at the end.'],
        ['Cancel anim', '220 ms, Standard', 'Cards return to rest.'],
        ['End of list', 'Rubber band, cap 14 dp finger / 28 dp page, 120 ms Standard return', 'No overshoot. No wrap. One reject tick at the cap.'],
      ],
      risk: [
        ['Hard', 'GeckoView cannot be transformed or clipped like a Compose node; the card corners are painted over with an even-odd mask (<code>DESIGN.md</code> Shapes). The page must be swapped for a bitmap of itself at drag start (PixelCopy or <code>capturePixels</code>), which costs a frame or more and a full-screen bitmap of memory.'],
        ['Hard', 'The neighbour thumbnail comes from <code>ThumbnailStore</code>, which the memory wave is trimming (&ldquo;trim thumbnail memory&rdquo;). Tabs without a thumbnail (never shown, or discarded inactive) would show a blank card.'],
        ['Medium', 'Files in the memory-wave lock list are touched (<code>ZenGeckoView.kt</code>, <code>ThumbnailStore.kt</code>): not disjoint from other work.'],
        ['Medium', 'The 2x gain and card travel need tuning on the phone; this is the part a mock cannot settle.'],
      ],
    },
  }[D];

  const el = (h) => { const d = document.createElement('div'); d.innerHTML = h; return d.firstElementChild; };
  const root = document.getElementById('app');
  root.innerHTML = `
  <div class="wrap">
    <nav class="top"><a href="index.html">Overview</a><a href="a.html" class="${D === 'A' ? 'cur' : ''}">Direction A</a><a href="b.html" class="${D === 'B' ? 'cur' : ''}">Direction B</a></nav>
    <span class="badge">Mock only, nothing is built</span>
    <h1>${COPY.name}</h1>
    <p class="sub">${COPY.lead}</p>
    <p class="sub"><b>Feels like:</b> ${COPY.feel} <b>Build cost:</b> ${COPY.cost}</p>

    <h2>Try it</h2>
    <p class="tip">Drag the address bar left or right with mouse or touch. Tap it to focus (swipe is off while typing, Esc to leave). Short drags cancel, long ones or quick flicks switch. Tab 1 and the last tab have no neighbour.</p>
    <div class="hero">
      <div id="live"></div>
      <div class="ctl">
        <div class="grp"><b>Theme</b><div class="seg" data-k="theme"><button data-v="dark" class="on">Dark</button><button data-v="light">Light</button></div></div>
        <div class="grp"><b>Tabs</b><div class="seg" data-k="mode"><button data-v="normal" class="on">Normal (7)</button><button data-v="private">Private (3)</button></div></div>
        <div class="grp"><b>Toolbar</b><div class="seg" data-k="pos"><button data-v="bottom" class="on">Bottom</button><button data-v="top">Top</button></div></div>
        <div class="grp"><label class="chk"><input type="checkbox" id="rtl"> Right-to-left layout</label><label class="chk"><input type="checkbox" id="red"> Reduce motion (animations snap)</label><label class="chk"><input type="checkbox" id="en" checked> Setting: swipe address bar to switch tabs</label></div>
        <div class="grp"><b>Scripted gestures (same code path as a finger)</b><div class="btns"><button id="bn">Swipe to next</button><button id="bp">Swipe to previous</button><button id="bc">Too short: cancel</button><button id="be">Bounce at first tab</button><button id="bh">Show first-use hint</button></div></div>
        <div class="grp"><b>Gesture state</b><div class="hud" id="hud"></div></div>
      </div>
    </div>

    <h2>Key frames, dark</h2>
    <p>A swipe to the next tab, then the end-of-list case. Times are from touch down, scale is 0.5.</p>
    <div class="sheet dk" id="sheet-dark"></div>
    <h2>Key frames, light</h2>
    <div class="sheet lt" id="sheet-light"></div>

    <h2>Contexts and edge cases</h2>
    <div class="sheet pl" id="sheet-ctx1"></div>
    <div class="sheet nt" id="sheet-ctx2"></div>

    <h2>Setting and first-use hint</h2>
    <p>The gesture is an accelerator, never the only way: the tab manager (ring button) is unchanged. DESIGN.md says "no gesture the user has to discover" and "don't add gestures that are the only way to reach a feature", so there is a switch, a one-time hint, and TalkBack actions.</p>
    <div class="sheet nt" id="sheet-set"></div>

    <h2>Motion and gesture spec</h2>
    <h3>Direction-specific</h3>
    <table><tr><th>Item</th><th>Value</th><th>Notes</th></tr>${COPY.spec.map(r => `<tr><td>${r[0]}</td><td>${r[1]}</td><td>${r[2]}</td></tr>`).join('')}</table>
    <h3>Shared by A and B</h3>
    <table><tr><th>Item</th><th>Value</th><th>Notes</th></tr>
      <tr><td>Swipe zone</td><td>The whole 56 dp toolbar row except 32 dp at each screen edge (296 dp wide)</td><td>Only the pill moves, but a drag may start on Back, the pill, the tab count or the menu; a tap on any of them behaves as today (a drag past slop cancels the press). The 32 dp edge strips stay clear of the system back gesture. Other browsers swipe the whole bar (Vivaldi tip 84), so a pill-only zone would feel stricter than they do. Taps on the pill still focus the address.</td></tr>
      <tr><td>Engage</td><td>Horizontal travel &gt; touch slop (<code>viewConfiguration.touchSlop</code>, about 8 dp) and |dx| &gt; 1.5 x |dy|</td><td>Vertical-first drags are released untouched. Not fixed at 8 dp in the source docs; use the system value.</td></tr>
      <tr><td>Off when</td><td>Address focused; fewer than 2 tabs in this mode; setting off; tablet strip shown (&ge; 600 dp); toolbar hidden</td><td>When fullscreen or hide-on-scroll hides the toolbar there is nothing to drag. It is forced visible while loading (<code>MainActivity.kt:341</code>).</td></tr>
      <tr><td>Order</td><td>Tray order of the current mode, no wrap, never crossing normal and private</td><td>Groups do not stop it: it walks tray order across group boundaries.</td></tr>
      <tr><td>Direction</td><td>Swipe left = next tab (LTR). Mirrored in RTL.</td><td>Content follows the finger like pages in a book.</td></tr>
      <tr><td>Haptic</td><td>One tick when armed, none on release; one reject tick at the rubber-band cap</td><td>No haptics exist in the chrome today (tray uses <code>LongPress</code>, <code>TabTray.kt:869</code>). Use <code>LocalHapticFeedback</code>; pick the lightest tick the Compose version offers.</td></tr>
      <tr><td>Reduce motion</td><td>Drag still follows the finger; settle, crossfade, chip fade and the hint nudge snap or are skipped</td><td>Same switch as the rest of the app (<code>ZenMotionSpec.reduced</code>, <code>ZenTheme.kt:87</code>).</td></tr>
      <tr><td>Hint nudge</td><td>22 dp toward next, 240 ms Emphasized out, 240 ms Standard back</td><td>Once, with the hint card. Skipped when motion is reduced (card only).</td></tr>
      <tr><td>Hint trigger</td><td>Third time the user picks a tab from the tray with 3 or more tabs open; shown once, stored with <code>MarkerStore</code></td><td>Dismiss: any successful swipe, tap, or 8 s. "Turn off" sets the setting off.</td></tr>
      <tr><td>Accessibility</td><td>TalkBack custom actions "Previous tab" and "Next tab" on the address node (an action is omitted when there is no neighbour); polite announcement "Tab 4 of 7, slowcooker.cafe" after a switch</td><td>The address node has no custom actions or role today (<code>ZenChrome.kt</code>). The tab manager stays the always-available non-gesture path (WCAG 2.5.1, 2.5.7). Hint buttons are 48 dp tall; 200% font scale is not mocked, so the chip and pill must be checked on the phone at that size.</td></tr>
    </table>

    <h2>Build-risk notes</h2>
    <table><tr><th>Level</th><th>Note</th></tr>${COPY.risk.map(r => `<tr><td>${r[0]}</td><td>${r[1]}</td></tr>`).join('')}</table>
  </div>`;

  // ---- live phone
  const live = document.getElementById('live'), hud = document.getElementById('hud');
  const log = [];
  let hap = 0;
  function showHud(s) {
    hud.innerHTML = `state    <em>${s.state}</em>\nfinger   ${s.dx} dp  (shown ${s.eff} dp)\ntab      ${s.idx + 1} of ${s.n}   neighbour: ${s.side}${s.end ? ' (none: rubber band)' : ''}\narmed    ${s.armed ? '<em>yes</em>, release switches' : 'no'}\nhaptics  ${hap}\n${log.slice(-3).join('\n')}`;
  }
  const opts = { dir: D, theme: 'dark', pos: 'bottom', mode: 'normal', idx: 2, interactive: true, scale: 1,
    onState: showHud, onTick: k => { hap++; log.push(`tick: ${k === 'armed' ? 'armed (past threshold)' : k === 'disarmed' ? 'disarmed (back under)' : 'reject (end of list)'}`); } };
  let ph = TS.mount(live, opts);
  ph.setEnabled(true);
  const remount = (patch) => { const keep = { idx: ph.st.idx, rtl: ph.st.rtl, reduced: ph.st.reduced, mode: ph.st.mode }; Object.assign(opts, keep, patch); ph = TS.mount(live, opts); ph.setEnabled(document.getElementById('en').checked); };
  document.querySelectorAll('.seg').forEach(sg => sg.addEventListener('click', e => {
    const b = e.target.closest('button'); if (!b) return;
    sg.querySelectorAll('button').forEach(x => x.classList.toggle('on', x === b));
    const k = sg.dataset.k;
    if (k === 'mode') { opts.mode = b.dataset.v; ph.setMode(b.dataset.v); opts.idx = ph.st.idx; } else remount({ [k]: b.dataset.v });
  }));
  document.getElementById('rtl').onchange = e => ph.setRtl(e.target.checked);
  document.getElementById('red').onchange = e => ph.setReduced(e.target.checked);
  document.getElementById('en').onchange = e => ph.setEnabled(e.target.checked);
  document.getElementById('bn').onclick = () => ph.swipe('next', cfg.T + 16);
  document.getElementById('bp').onclick = () => ph.swipe('prev', cfg.T + 16);
  document.getElementById('bc').onclick = () => ph.swipe('next', cfg.T - 20);
  document.getElementById('be').onclick = () => { ph.setIdx(0); setTimeout(() => ph.swipe('prev', 90), 60); };
  document.getElementById('bh').onclick = () => ph.showHint(true);

  // ---- static sheets
  function frames(host, list, base, scale) {
    list.forEach(f => {
      const fr = el(`<div class="fr"><div class="m"></div><div class="fc"><b>${f[1]}</b>${f[0] !== 'any' ? f[0] + ' \u00b7 ' : ''}${f[2]}</div></div>`);
      host.appendChild(fr);
      TS.mount(fr.querySelector('.m'), Object.assign({ dir: D, idx: 2, scale }, base, f[3]));
    });
  }
  frames(document.getElementById('sheet-dark'), COPY.frames, { theme: 'dark' }, .5);
  frames(document.getElementById('sheet-light'), COPY.frames, { theme: 'light' }, .5);
  const dxN = D === 'A' ? -52 : -70;
  frames(document.getElementById('sheet-ctx1'), [
    ['', 'Private tabs', 'Plum ground. Armed on the second private tab; the next one is private too.', { mode: 'private', idx: 1, dx: dxN }],
    ['', 'Last private tab', 'Rubber band at the end. A swipe never crosses into normal tabs.', { mode: 'private', idx: 2, dx: -50 }],
    ['', 'Toolbar at top', D === 'A' ? 'Same zone. The position chip sits under the toolbar.' : 'Same zone, mirrored vertically. Page card still travels sideways.', { pos: 'top', dx: dxN }],
    ['', 'Right-to-left', 'Direction mirrors: swipe right for next. Neighbour enters from the left.', { rtl: true, dx: -dxN }],
    ['', 'Address focused', 'Buttons leave and the pill takes the row, as today. Swipe is off; tap and caret work as before.', { focused: true }],
  ], { theme: 'dark' }, .5);
  frames(document.getElementById('sheet-ctx2'), [
    ['', 'Toolbar hidden', 'Full-screen browsing or hide-on-scroll: no toolbar, so no swipe. Swipe up reveals it as today.', { hidden: true }],
    ['', 'TalkBack actions', 'Custom actions on the address node: the non-gesture path for next and previous tab.', { tbk: true, theme: 'light' }],
    ['', 'First-use hint', 'One card above the toolbar while the pill nudges 22 dp once. Turn off, or Got it.', { hint: true, dx: D === 'A' ? -15 : -11, theme: 'light' }],
  ], {}, .5);

  // ---- settings
  const set = document.getElementById('sheet-set');
  function settingsPhone(theme, on) {
    const w = el('<div class="fr"><div class="m"></div><div class="fc"></div></div>');
    set.appendChild(w);
    const pw = el(`<div class="pw" style="width:180px;height:360px"><div class="phone theme-${theme}" style="transform:scale(.5)"><div class="status"><span>9:41</span><span><i></i><i></i></span></div><div class="set"><div class="bar"><svg viewBox="0 0 24 24"><path d="M19 12H5M11 6l-6 6 6 6"/></svg>Appearance</div><div class="sc"><div class="sec">Toolbar</div><div class="radio"><span class="on">Bottom</span><span>Top</span></div><div class="row"><div class="tx"><div class="t">Hide toolbar while scrolling</div><div class="s">Scroll down to see more of the page. Scroll up to show the toolbar.</div></div><div class="sw on"></div></div><div class="row"><div class="tx"><div class="t">Swipe address bar to switch tabs</div><div class="s">Swipe left or right on the address bar to move between tabs.</div></div><div class="sw ${on ? 'on' : ''}"></div></div><div class="row"><div class="tx"><div class="t">Full-screen browsing</div><div class="s">Hide the address bar and system bars on web pages. Swipe up to show them.</div></div><div class="sw on"></div></div></div></div><div class="navbar"><b></b></div></div></div>`);
    w.querySelector('.m').appendChild(pw);
    w.querySelector('.fc').innerHTML = `<b>Settings, Appearance</b>${theme === 'dark' ? 'New row, default on, sits with the other toolbar behaviour (<code>AppearanceSettings</code>, <code>SettingsActivity.kt:413</code>). Same <code>SwitchRow</code>, sentence case, second person.' : 'Light mode, switched off.'}`;
  }
  settingsPhone('dark', true); settingsPhone('light', false);
  const hw = el('<div class="fr"><div class="m"></div><div class="fc"><b>Hint, live</b>Press the button to replay the card and nudge on the interactive phone above.</div></div>');
  set.appendChild(hw);
  TS.mount(hw.querySelector('.m'), { dir: D, idx: 2, scale: .5, theme: 'dark', hint: true, dx: D === 'A' ? -15 : -11 });
  showHud({ state: 'idle', dx: 0, eff: 0, idx: 2, n: 7, side: '-', end: false, armed: false });
})();
