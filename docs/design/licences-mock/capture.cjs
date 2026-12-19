// Re-render the PNGs in shots/. Usage (bash):
//   PW=<path to playwright-core> CHR=<chrome-headless-shell.exe> node capture.cjs
const { chromium } = require(process.env.PW);
const path = require('path');
const here = __dirname, out = path.join(here, 'shots');
(async () => {
  const b = await chromium.launch({ executablePath: process.env.CHR });
  const p = await b.newPage({ viewport: { width: 1500, height: 1300 }, deviceScaleFactor: 2 });
  const errs = []; p.on('pageerror', e => errs.push(e.message)); p.on('console', m => { if (m.type() === 'error') errs.push(m.text()); });
  for (const D of ['A', 'B']) {
    await p.goto('file:///' + here.replace(/\\/g, '/') + '/' + D.toLowerCase() + '.html'); await p.waitForTimeout(300);
    for (const id of ['flow', 'ctx']) for (const th of ['dark', 'light'])
      await p.locator(`#sheet-${id}-${th}`).screenshot({ path: `${out}/${D}-${id}-${th}.png` });
    const live = p.locator('#live .phone');
    await live.screenshot({ path: `${out}/${D}-live-1-about.png` });
    await p.click('#live [data-act=lib]'); await live.screenshot({ path: `${out}/${D}-live-2-list.png` });
    if (D === 'B') { await p.click('#live [data-act="li:okhttp"]'); await live.screenshot({ path: `${out}/${D}-live-3-open.png` }); }
    await p.click('#live [data-act="txt:Apache-2.0"]'); await live.screenshot({ path: `${out}/${D}-live-4-text.png` });
    await p.click('#live [data-act=back]'); await p.click('#live [data-act=back]'); await live.screenshot({ path: `${out}/${D}-live-5-back-about.png` });
  }
  console.log('errors', errs); await b.close();
})();
