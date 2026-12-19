/* Tab-swipe mock engine. Direction "A" = pill carousel, "B" = page carries. Units are dp (= CSS px inside .phone). */
(function () {
  const TABS = {
    normal: [
      { host: 'tidepool.news', title: 'Harbour cranes go electric', c: '#3E7C8A' },
      { host: 'fieldnotes.dev', title: 'Notes on small parsers', c: '#7A5C9E', dark: true },
      { host: 'gardenlog.org', title: 'March planting calendar', c: '#5E8C4A', group: 'Reading', gc: '#6FA8DC' },
      { host: 'slowcooker.cafe', title: 'Overnight oats, three ways', c: '#C0763A', group: 'Reading', gc: '#6FA8DC' },
      { host: 'railmap.io', title: 'Night trains of Europe', c: '#B04A5A' },
      { host: 'typefoundry.co', title: 'A specimen of Newsreader', c: '#555555', dark: true },
      { host: 'openbench.dev', title: 'Bench results, week 12', c: '#3B6EA8' },
    ],
    private: [
      { host: 'weatherwatch.net', title: 'Seven-day outlook', c: '#4C7FB0', priv: true },
      { host: 'quietsearch.net', title: 'quiet gardens near me', c: '#7C6BA8', priv: true },
      { host: 'tinymaps.org', title: 'Route planner', c: '#4F8F7A', priv: true },
    ],
  };
  const CFG = {
    A: { W: 212, GAP: 8, T: 48, CAP: 19, GAIN: 1.5 },     // pill travels 1.5x the finger, commit at 48 dp of finger (72 dp of pill)
    B: { W: 348, GAP: 8, T: 64, CAP: 14, GAIN: 2 },       // page travels 2x the finger, commit at 64 dp of finger (128 dp of page)
  };
  const MS = { short: 120, medium: 220, long: 300 };
  const SLOP = 8, LOCK = 1.5, FLING = 500, FLING_MIN = 24;

  const I = {
    lock: '<svg viewBox="0 0 24 24"><rect x="5" y="11" width="14" height="9" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/></svg>',
    search: '<svg viewBox="0 0 24 24"><circle cx="11" cy="11" r="6.5"/><path d="M16 16l4 4"/></svg>',
    reload: '<svg viewBox="0 0 24 24"><path d="M19 12a7 7 0 1 1-2.1-5"/><path d="M19 4v4h-4"/></svg>',
    back: '<svg viewBox="0 0 24 24"><path d="M19 12H5M11 6l-6 6 6 6"/></svg>',
    more: '<svg viewBox="0 0 24 24"><circle cx="12" cy="5" r="1.4"/><circle cx="12" cy="12" r="1.4"/><circle cx="12" cy="19" r="1.4"/></svg>',
    eyeoff: '<svg class="priv" viewBox="0 0 24 24"><path d="M3 12s3.5-6 9-6 9 6 9 6-3.5 6-9 6-9-6-9-6z"/><path d="M4 4l16 16"/></svg>',
  };

  function bez(x1, y1, x2, y2) {
    const cx = 3 * x1, bx = 3 * (x2 - x1) - cx, ax = 1 - cx - bx, cy = 3 * y1, by = 3 * (y2 - y1) - cy, ay = 1 - cy - by;
    const X = t => ((ax * t + bx) * t + cx) * t, Y = t => ((ay * t + by) * t + cy) * t;
    return x => { if (x <= 0) return 0; if (x >= 1) return 1; let lo = 0, hi = 1, t = x; for (let i = 0; i < 24; i++) { const v = X(t); if (Math.abs(v - x) < 1e-5) break; if (v < x) lo = t; else hi = t; t = (lo + hi) / 2; } return Y(t); };
  }
  const STANDARD = bez(0.2, 0, 0, 1), EXIT = bez(0.3, 0, 1, 1), EMPH = bez(0.1, 0.9, 0.2, 1);
  const clamp = (v, a, b) => Math.max(a, Math.min(b, v));

  function pillHTML(two) {
    return `<div class="ico">${I.lock}</div><div class="mid"><div class="lbl l1"></div>${two ? '<div class="lbl l2"></div>' : ''}<span class="caret"></span></div><div class="ico">${I.reload}</div>`;
  }
  function pageHTML(t) {
    return `<div class="pg ${t.dark ? 'pd' : ''}" style="--pc:${t.c}"><div class="hd"><i></i>${t.host.split('.')[0]}</div><h2>${t.title}</h2><div class="meta">8 min read</div><div class="img"></div><div class="ln"></div><div class="ln"></div><div class="ln s"></div><div class="ln"></div><div class="ln"></div><div class="ln s"></div><div class="ln"></div></div>`;
  }

  function mount(root, o) {
    o = Object.assign({ dir: 'A', theme: 'dark', pos: 'bottom', mode: 'normal', idx: 2, scale: 1, rtl: false, reduced: false, interactive: false, focused: false, hidden: false, dx: 0, fade: 0, chip: false, hint: false, tbk: false, armed: null, onState: null, onTick: null }, o);
    const cfg = CFG[o.dir];
    const st = { idx: o.idx, dx: o.dx, fade: o.fade, mode: o.mode, armed: false, state: 'idle', focused: o.focused, rtl: o.rtl, reduced: o.reduced, enabled: true, raf: 0, chipT: 0 };
    const list = () => TABS[st.mode];
    const theme = () => (st.mode === 'private' ? 'theme-private' : o.theme === 'light' ? 'theme-light' : 'theme-dark');

    root.innerHTML = '';
    const pw = document.createElement('div');
    pw.className = 'pw'; pw.style.width = 360 * o.scale + 'px'; pw.style.height = 720 * o.scale + 'px';
    root.appendChild(pw);
    const ph = document.createElement('div');
    ph.className = 'phone'; ph.style.transform = `scale(${o.scale})`; ph.dir = o.rtl ? 'rtl' : 'ltr';
    pw.appendChild(ph);

    const tb = () => `<div class="tb"><div class="tbbtn bk">${I.back}</div><div class="pillzone clip"></div><div class="tbbtn"><div class="ring"><svg viewBox="0 0 40 40"><circle cx="20" cy="20" r="17" stroke="currentColor" stroke-opacity=".16" stroke-width="2.5"/><circle cx="20" cy="20" r="11" stroke="currentColor" stroke-opacity=".45" stroke-width="2"/></svg><b class="cnt"></b></div></div><div class="tbbtn">${I.more}</div></div>`;
    ph.innerHTML = `<div class="status"><span>9:41</span><span><i></i><i></i></span></div>${o.pos === 'top' ? tb() : ''}<div class="zone t-${o.pos}"><div class="cards"><div class="card cB"></div><div class="card cA"></div></div><div class="chip"></div><div class="hint"><p>Swipe the address bar to switch tabs.</p><div class="row"><button>Turn off</button><button>Got it</button></div><i class="tail"></i></div><div class="tbk"><div class="cap">Actions for address bar</div><div>Previous tab</div><div>Next tab</div><div>Site information</div></div></div>${o.pos === 'bottom' ? tb() : ''}<div class="navbar"><b></b></div>`;
    const q = s => ph.querySelector(s);
    const zone = q('.pillzone'), cA = q('.cA'), cB = q('.cB'), chip = q('.chip'), hint = q('.hint'), tbk = q('.tbk'), cnt = q('.cnt');
    if (o.hidden) ph.classList.add('hiddenbar');
    if (!o.tbk) tbk.style.display = 'none';
    if (o.hint) hint.classList.add('on');
    // pills
    let pills;
    if (o.dir === 'A') {
      zone.innerHTML = `<div class="pill pc">${pillHTML(false)}</div><div class="pill pn" style="display:none">${pillHTML(false)}</div>`;
      pills = { cur: zone.querySelector('.pc'), nbr: zone.querySelector('.pn') };
      pills.l1 = pills.cur.querySelector('.l1'); pills.l1n = pills.nbr.querySelector('.l1');
    } else {
      zone.innerHTML = `<div class="pill pc">${pillHTML(true)}</div>`;
      pills = { cur: zone.querySelector('.pc'), l1: zone.querySelector('.l1'), l2: zone.querySelector('.l2') };
    }
    const setLabel = (el, tab) => { const priv = tab && tab.priv ? I.eyeoff : ''; el.innerHTML = `${priv}<span class="host" style="margin-left:${priv ? 8 : 0}px">${tab ? tab.host : ''}</span>`; };

    let shownN = -1, shownIdx = -1;
    function refreshStatic() {
      ph.classList.remove('theme-dark', 'theme-light', 'theme-private'); ph.classList.add(theme());
      cnt.textContent = list().length;
      ph.classList.toggle('focused', st.focused);
      const t = list()[st.idx];
      cA.innerHTML = pageHTML(t);
      shownN = -1;
      setLabel(pills.l1, t); pills.cur.querySelector('.caret').textContent = t.host + '/';
      shownIdx = st.idx;
    }
    function nbr(dx) {
      if (!dx) return null;
      const s = -Math.sign(dx), kind = s === (st.rtl ? -1 : 1) ? 'next' : 'prev', ni = st.idx + (kind === 'next' ? 1 : -1);
      return { kind, ni, ok: ni >= 0 && ni < list().length, side: s };
    }
    const rub = d => Math.sign(d) * cfg.CAP * Math.tanh(Math.abs(d) / (cfg.CAP * 2.5));
    function apply() {
      const dx = st.dx, n = nbr(dx);
      const eff = n && !n.ok ? rub(dx) : dx;
      const armed = !!(n && n.ok && Math.abs(dx) >= cfg.T && st.state !== 'settling');
      if (armed !== st.armed) { st.armed = armed; if (o.onTick && st.state !== 'idle') o.onTick(armed ? 'armed' : 'disarmed'); }
      if (n && !n.ok && Math.abs(eff) >= cfg.CAP * 0.8 && !st.rej && st.state === 'dragging') { st.rej = true; o.onTick && o.onTick('reject'); }
      if (st.state === 'idle') st.rej = false;
      zone.classList.toggle('moving', Math.abs(st.dx) > 2);
      const armedVis = o.armed != null ? o.armed : st.armed;
      if (n && n.ok && n.ni !== shownN) { shownN = n.ni; cB.innerHTML = pageHTML(list()[n.ni]); setLabel(o.dir === 'A' ? pills.l1n : pills.l2, list()[n.ni]); }
      if (o.dir === 'A') {
        const span = cfg.W + cfg.GAP, tr = cfg.GAIN * eff, p = clamp(Math.abs(tr) / span, 0, 1);
        pills.cur.style.transform = `translateX(${tr}px)`;
        pills.cur.style.opacity = 1 - 0.6 * p;
        if (n && n.ok) {
          pills.nbr.style.display = '';
          pills.nbr.style.transform = `translateX(${n.side * span + tr}px)`;
          pills.nbr.style.opacity = 0.4 + 0.6 * p;
          pills.nbr.classList.toggle('armed', armedVis);
        } else pills.nbr.style.display = 'none';
        cA.style.transform = ''; cA.style.opacity = 1 - st.fade; cB.style.transform = ''; cB.style.display = n && n.ok ? '' : 'none';
      } else {
        const g = cfg.GAIN, Z = 348, qv = clamp(Math.abs(eff) / cfg.T, 0, 1);
        cA.style.transform = `translateX(${g * eff}px)`; cA.style.opacity = 1;
        if (n && n.ok) { cB.style.display = ''; cB.style.transform = `translateX(${n.side * (Z + cfg.GAP) + g * eff}px)`; } else cB.style.display = 'none';
        const s = n ? n.side : 0;
        pills.l1.style.opacity = clamp(1 - qv * 2, 0, 1); pills.l1.style.transform = `translateX(${-s * 12 * qv}px)`;
        pills.l2.style.opacity = n && n.ok ? clamp(qv * 2 - 1, 0, 1) : 0; pills.l2.style.transform = `translateX(${s * 12 * (1 - qv)}px)`;
        pills.cur.classList.toggle('armed', armedVis && !!(n && n.ok));
      }
      if (o.onState) o.onState({ state: st.state, dx: Math.round(dx), eff: Math.round(eff), armed: st.armed, idx: st.idx, n: list().length, side: n ? n.kind : '-', end: !!(n && !n.ok) });
    }
    function showChip(on) {
      if (o.dir !== 'A') return;
      const t = list()[st.idx];
      chip.innerHTML = `${t.group ? `<i style="width:8px;height:8px;border-radius:50%;background:${t.gc};margin-right:8px;display:inline-block"></i>` : ''}${st.idx + 1} of ${list().length}${t.group ? ' \u00b7 ' + t.group : ''}`;
      chip.classList.toggle('on', on);
      clearTimeout(st.chipT);
      if (on && o.interactive) st.chipT = setTimeout(() => chip.classList.remove('on'), 1500);
    }

    // ---- animation
    function run(dur, step, done) {
      cancelAnimationFrame(st.raf);
      if (st.reduced || dur <= 0) { step(1); done && done(); return; }
      const t0 = performance.now();
      const f = now => { const k = clamp((now - t0) / dur, 0, 1); step(k); if (k < 1) st.raf = requestAnimationFrame(f); else done && done(); };
      st.raf = requestAnimationFrame(f);
    }
    function commit(n) {
      st.state = 'settling';
      const full = (o.dir === 'A' ? cfg.W + cfg.GAP : 348 + cfg.GAP) / cfg.GAIN;
      const from = st.dx, to = -n.side * full, dur = MS.medium;
      run(dur, k => {
        st.dx = from + (to - from) * STANDARD(k);
        if (o.dir === 'A') st.fade = STANDARD(clamp((k * dur - 100) / MS.short, 0, 1));
        apply();
      }, () => {
        st.idx = n.ni; st.dx = 0; st.fade = 0; st.armed = false; st.state = 'idle'; shownN = -1;
        refreshStatic(); apply(); showChip(true);
        o.onSettle && o.onSettle(st.idx);
      });
    }
    function cancel(end) {
      st.state = 'settling';
      const from = st.dx;
      run(end ? MS.short : MS.medium, k => { st.dx = from * (1 - STANDARD(k)); apply(); }, () => { st.dx = 0; st.state = 'idle'; st.armed = false; apply(); });
    }
    function release(v) {
      const n = nbr(st.dx);
      if (!n) { st.state = 'idle'; return; }
      if (!n.ok) { cancel(true); return; }
      const sameDir = Math.sign(v) === Math.sign(st.dx), opposite = Math.abs(v) >= FLING && !sameDir && v !== 0;
      const go = !opposite && (Math.abs(st.dx) >= cfg.T || (Math.abs(v) >= FLING && sameDir && Math.abs(st.dx) >= FLING_MIN));
      go ? commit(n) : cancel(false);
    }

    // ---- gestures
    const tbEl = q('.tb'), EDGE = 32;   // swipe zone: the whole toolbar row except 32 dp at each screen edge (system back gesture)
    const samples = [];
    let down = null, locked = false;
    tbEl.addEventListener('pointerdown', e => {
      if (!o.interactive || st.focused || !st.enabled || st.state === 'settling') return;
      const px = (e.clientX - ph.getBoundingClientRect().left) / o.scale; if (px < EDGE || px > 360 - EDGE) return;
      down = { x: e.clientX, y: e.clientY, id: e.pointerId, onPill: !!e.target.closest('.pillzone') }; locked = false; samples.length = 0;
    });
    tbEl.addEventListener('pointermove', e => {
      if (!down) return;
      const dx = (e.clientX - down.x) / o.scale, dy = (e.clientY - down.y) / o.scale;
      if (!locked) {
        if (Math.abs(dy) > SLOP && Math.abs(dy) > Math.abs(dx)) { down = null; return; }              // vertical: not ours
        if (Math.abs(dx) > SLOP && Math.abs(dx) > LOCK * Math.abs(dy)) { locked = true; tbEl.setPointerCapture(e.pointerId); zone.classList.add('dragging'); st.state = 'dragging'; down.x = e.clientX - Math.sign(dx) * SLOP * o.scale; }
        else return;
      }
      const d = (e.clientX - down.x) / o.scale;
      st.dx = d; samples.push([performance.now(), d]); while (samples.length > 1 && samples[0][0] < performance.now() - 80) samples.shift();
      apply();
    });
    const up = e => {
      if (!down) return;
      zone.classList.remove('dragging');
      if (locked) {
        const a = samples[0], b = samples[samples.length - 1];
        const v = a && b && b[0] > a[0] ? (b[1] - a[1]) / (b[0] - a[0]) * 1000 : 0;
        tbEl.hasPointerCapture(e.pointerId) && tbEl.releasePointerCapture(e.pointerId);
        release(v);
      } else if (e.type === 'pointerup' && down.onPill) { api.focus(true); }                                         // a tap still focuses the address
      down = null; locked = false;
    };
    tbEl.addEventListener('pointerup', up); tbEl.addEventListener('pointercancel', up);
    ph.addEventListener('keydown', e => { if (e.key === 'Escape') api.focus(false); });
    ph.addEventListener('pointerdown', e => { if (st.focused && !e.target.closest('.pillzone')) api.focus(false); });

    const api = {
      st,
      focus(f) { st.focused = f; ph.classList.toggle('focused', f); refreshStatic(); apply(); o.onState && o.onState({ state: f ? 'focused' : 'idle', dx: 0, eff: 0, armed: false, idx: st.idx, n: list().length, side: '-', end: false }); },
      setMode(m) { st.mode = m; st.idx = Math.min(1, list().length - 1); st.dx = 0; refreshStatic(); apply(); },
      setIdx(i) { st.idx = clamp(i, 0, list().length - 1); st.dx = 0; refreshStatic(); apply(); },
      setTheme(t) { o.theme = t; refreshStatic(); },
      setRtl(r) { st.rtl = r; ph.dir = r ? 'rtl' : 'ltr'; st.dx = 0; refreshStatic(); apply(); },
      setReduced(r) { st.reduced = r; },
      setEnabled(e) { st.enabled = e; },
      setPos(p) { o.pos = p; mount(root, Object.assign({}, o, { idx: st.idx, mode: st.mode, rtl: st.rtl, reduced: st.reduced })); },
      // scripted gestures, same code path as a finger
      swipe(kind, to, hold) {   // kind next|prev, to = finger travel in dp, then release
        if (st.state === 'settling' || st.focused || !st.enabled) return;
        const s = (kind === 'next') === !st.rtl ? -1 : 1;
        st.state = 'dragging'; const dur = st.reduced ? 0 : 520;
        run(dur, k => { st.dx = s * to * STANDARD(k); apply(); }, () => setTimeout(() => release(0), hold == null ? 250 : hold));
      },
      nudge() {
        if (st.state === 'settling') return;
        const s = st.rtl ? 1 : -1; st.state = 'settling';
        if (st.reduced) { st.state = 'idle'; return; }
        const amp = 22 / cfg.GAIN;
        run(240, k => { st.dx = s * amp * EMPH(k); apply(); }, () => run(240, k => { st.dx = s * amp * (1 - STANDARD(k)); apply(); }, () => { st.dx = 0; st.state = 'idle'; apply(); }));
      },
      showHint(on) { hint.classList.toggle('on', on); if (on) api.nudge(); },
    };
    refreshStatic(); apply();
    if (o.chip) showChip(true);
    return api;
  }
  window.TabSwipe = { mount, TABS, CFG, MS };
})();
