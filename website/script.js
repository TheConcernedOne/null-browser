// Null Browser site behaviour. No storage, no network.
(function () {
  var root = document.documentElement;
  var reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;

  /* ---- Ground switcher with a circular view-transition reveal ---- */
  var radios = document.querySelectorAll('input[name="ground"]');
  function setGround(v) {
    root.dataset.ground = v;
    radios.forEach(function (r) { r.checked = r.value === v; });
  }
  setGround(root.dataset.ground || 'dark');
  radios.forEach(function (r) {
    r.addEventListener('change', function () {
      var box = r.parentElement.getBoundingClientRect();
      var x = box.left + box.width / 2, y = box.top + box.height / 2;
      if (!document.startViewTransition || reduce) { setGround(r.value); return; }
      var radius = Math.hypot(Math.max(x, innerWidth - x), Math.max(y, innerHeight - y));
      var t = document.startViewTransition(function () { setGround(r.value); });
      t.ready.then(function () {
        root.animate(
          { clipPath: ['circle(0px at ' + x + 'px ' + y + 'px)', 'circle(' + radius + 'px at ' + x + 'px ' + y + 'px)'] },
          { duration: 750, easing: 'cubic-bezier(.16, 1, .3, 1)', pseudoElement: '::view-transition-new(root)' }
        );
      });
    });
  });

  /* ---- Scroll: ring button arc = page progress; float scene --p ---- */
  var arc = document.querySelector('.ringbtn .prog');
  var float = document.querySelector('.float');
  var queued = false;
  function update() {
    queued = false;
    var max = root.scrollHeight - innerHeight;
    var pr = max > 0 ? Math.min(1, scrollY / max) : 0;
    if (arc) arc.style.strokeDashoffset = (100 - pr * 100).toFixed(2);
    if (float && !reduce) {
      var r = float.getBoundingClientRect();
      var total = r.height - innerHeight;
      var p = total > 0 ? Math.min(1, Math.max(0, -r.top / total)) : 1;
      float.style.setProperty('--p', p.toFixed(4));
    }
  }
  function onScroll() { if (!queued) { queued = true; requestAnimationFrame(update); } }
  addEventListener('scroll', onScroll, { passive: true });
  addEventListener('resize', onScroll);
  update();

  /* ---- Address pill follows the section in view ---- */
  var path = document.querySelector('.addr .path');
  var tmLinks = document.querySelectorAll('.tm-grid a');
  var sections = document.querySelectorAll('main section[data-path]');
  var current = null;
  var secObs = new IntersectionObserver(function (entries) {
    entries.forEach(function (e) {
      if (!e.isIntersecting || current === e.target.id) return;
      current = e.target.id;
      path.textContent = e.target.dataset.path;
      path.classList.remove('swap'); void path.offsetWidth; path.classList.add('swap');
      tmLinks.forEach(function (a) { a.setAttribute('aria-current', a.dataset.sec === current ? 'true' : 'false'); });
    });
  }, { rootMargin: '-45% 0px -50% 0px' });
  sections.forEach(function (s) { secObs.observe(s); });

  /* ---- Feature demos only animate while on screen ---- */
  var tileObs = new IntersectionObserver(function (entries) {
    entries.forEach(function (e) { e.target.classList.toggle('in', e.isIntersecting); });
  }, { threshold: .25 });
  document.querySelectorAll('.tile').forEach(function (t) { tileObs.observe(t); });

  /* ---- Tab manager of sections, opened from the ring button ---- */
  var dlg = document.getElementById('tabs');
  var ring = document.querySelector('.ringbtn');
  ring.addEventListener('click', function () { dlg.showModal(); });
  dlg.addEventListener('click', function (e) {
    if (e.target === dlg || e.target.closest('[data-close]')) dlg.close();
  });
  tmLinks.forEach(function (a) {
    a.addEventListener('click', function (e) {
      e.preventDefault();
      dlg.close();
      var target = document.getElementById(a.dataset.sec);
      target.scrollIntoView({ behavior: reduce ? 'auto' : 'smooth' });
      history.replaceState(null, '', '#' + a.dataset.sec);
    });
  });
})();
