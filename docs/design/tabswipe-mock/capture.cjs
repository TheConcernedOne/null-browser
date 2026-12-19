// Re-render the PNGs in shots/. Usage (PowerShell or bash):
//   PW=<path to playwright-core> CHR=<chrome(-headless-shell).exe> node capture.cjs
const { chromium } = require(process.env.PW);
const fs = require('fs'), path = require('path');
const here = __dirname, out = path.join(here, 'shots');
(async () => {
  const b = await chromium.launch({ executablePath: process.env.CHR });
  const p = await b.newPage({ viewport: { width: 1280, height: 1400 }, deviceScaleFactor: 1.5 });
  const errs = []; p.on('pageerror', e => errs.push(e.message));
  for (const D of ['A', 'B']) {
    await p.goto('file:///' + here.replace(/\\/g, '/') + '/' + D.toLowerCase() + '.html'); await p.waitForTimeout(300);
    for (const id of ['sheet-dark', 'sheet-light', 'sheet-ctx1', 'sheet-ctx2', 'sheet-set']) await p.locator('#' + id).screenshot({ path: `${out}/${D}-${id.replace('sheet-', '')}.png` });
    const live = p.locator('#live .phone'), hero = p.locator('.hero');
    await live.scrollIntoViewIfNeeded();
    const zone = await p.locator('#live .pillzone').boundingBox();
    const cx = zone.x + zone.width / 2, cy = zone.y + zone.height / 2;
    const snap = async n => live.screenshot({ path: `${out}/${D}-live-${n}.png` });
    await snap('1-rest');
    await p.mouse.move(cx, cy); await p.mouse.down();
    for (let i = 1; i <= 8; i++) { await p.mouse.move(cx - i * 3, cy); }         // 24 dp
    await snap('2-drag');
    const N = D === 'A' ? 18 : 24; for (let i = 9; i <= N; i++) { await p.mouse.move(cx - i * 3, cy); }       // 69 dp
    await p.waitForTimeout(150); await snap('3-armed'); await hero.screenshot({ path: `${out}/${D}-live-armed-with-hud.png` });
    await p.mouse.up(); await p.waitForTimeout(110); await snap('4-settling');
    await p.waitForTimeout(260); await snap('5-landed');
    await p.waitForTimeout(1000);
    await p.click('#be'); await p.waitForTimeout(640); await snap('6-end');
    await p.waitForTimeout(900);
    // light + private variants
    await p.click('.seg[data-k=theme] button[data-v=light]'); await p.click('#bn'); await p.waitForTimeout(560); await snap('7-light-armed');
    await p.waitForTimeout(1200);
    await p.click('.seg[data-k=mode] button[data-v=private]'); await p.click('#bn'); await p.waitForTimeout(560); await snap('8-private-armed');
    await p.waitForTimeout(1200);
    await p.click('.seg[data-k=pos] button[data-v=top]'); await p.waitForTimeout(100); await p.click('#bh'); await p.waitForTimeout(600); await snap('9-top-hint');
    await p.screenshot({ path: `${out}/${D}-page-top.png` });
  }
  // frame strip composites from the live frames
  for (const D of ['A', 'B']) {
    const names = ['1-rest', '2-drag', '3-armed', '4-settling', '5-landed', '6-end'];
    const caps = ['rest', 'drag 24 dp', 'armed 48/64 dp', 'released, settling', 'landed', 'first tab: end'];
    const html = `<body style="margin:0;background:#2A2630;font:13px Roboto,Segoe UI,sans-serif;color:#E8E2EA"><div style="display:flex;gap:16px;padding:20px">${names.map((n, i) => `<div><img style="width:220px;display:block" src="data:image/png;base64,${fs.readFileSync(`${out}/${D}-live-${n}.png`).toString('base64')}"><div style="padding:8px 2px">${i + 1}. ${caps[i]}</div></div>`).join('')}</div>`;
    const q = await b.newPage({ viewport: { width: 1480, height: 560 }, deviceScaleFactor: 1.5 });
    await q.setContent(html); await q.screenshot({ path: `${out}/${D}-strip.png` }); await q.close();
  }
  console.log('errors', errs); await b.close();
})();
