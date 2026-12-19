// Re-render the PNGs in shots/. Usage (bash):
//   PW=<path to playwright-core> CHR=<chrome-headless-shell.exe> node capture.cjs
const { chromium } = require(process.env.PW);
const path = require('path');
const here = __dirname, out = path.join(here, 'shots');
(async () => {
  const b = await chromium.launch({ executablePath: process.env.CHR });
  const p = await b.newPage({ viewport: { width: 1500, height: 1200 }, deviceScaleFactor: 2 });
  const errs = []; p.on('pageerror', e => errs.push(e.message)); p.on('console', m => { if (m.type() === 'error') errs.push(m.text()); });
  for (const D of ['A', 'B']) {
    await p.goto('file:///' + here.replace(/\\/g, '/') + '/' + D.toLowerCase() + '.html'); await p.waitForTimeout(300);
    for (const id of ['flow', 'prot', 'edge', 'strip']) for (const th of ['dark', 'light'])
      await p.locator(`#sheet-${id}-${th}`).screenshot({ path: `${out}/${D}-${id}-${th}.png` });
    // live: pin from the menu, open the tray
    const live = p.locator('#live .phone');
    await live.screenshot({ path: `${out}/${D}-live-1-page.png` });
    await p.click('#live [data-act=menu]'); await live.screenshot({ path: `${out}/${D}-live-2-menu.png` });
    await p.click('#live [data-act=pin]'); await live.screenshot({ path: `${out}/${D}-live-3-pinned.png` });
    await p.click('#live [data-act=tray]'); await live.screenshot({ path: `${out}/${D}-live-4-tray.png` });
    await p.click('#live [data-act=overflow]'); await p.click('#live [data-act=closeall]'); await live.screenshot({ path: `${out}/${D}-live-5-closeall.png` });
    await p.click('#live [data-act=confirm]'); await live.screenshot({ path: `${out}/${D}-live-6-after.png` });
  }
  console.log('errors', errs); await b.close();
})();
