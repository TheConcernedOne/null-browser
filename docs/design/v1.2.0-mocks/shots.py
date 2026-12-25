"""Playwright check: python shots.py <outdir> <width> <dark|light>. Writes one PNG per section."""
import sys, pathlib
from playwright.sync_api import sync_playwright
out, w, mode = pathlib.Path(sys.argv[1]), int(sys.argv[2]), sys.argv[3]
out.mkdir(parents=True, exist_ok=True)
with sync_playwright() as p:
    try: b = p.chromium.launch(channel="chrome")
    except Exception: b = p.chromium.launch()
    pg = b.new_page(viewport={"width": w, "height": 900})
    msgs = []; pg.on("pageerror", lambda e: msgs.append(str(e)))
    pg.goto(pathlib.Path(__file__).resolve().with_name("index.html").as_uri()); pg.wait_for_timeout(1500)
    if mode == "light": pg.click(".ctl [data-m=light]"); pg.wait_for_timeout(300)
    ys = pg.evaluate("[...document.querySelectorAll('main>h2')].map(h=>h.getBoundingClientRect().top+scrollY)")
    H = pg.evaluate("document.documentElement.scrollHeight")
    ys.append(H)
    pg.evaluate("document.querySelector('.ctl').style.position='static'")
    for i in range(len(ys) - 1):
        pg.screenshot(path=str(out / f"{mode}-{w}-s{i+1}.png"), full_page=True, clip={"x": 0, "y": ys[i] - 10, "width": w, "height": ys[i+1] - ys[i]})
    pg.screenshot(path=str(out / f"{mode}-{w}-top.png"), clip={"x": 0, "y": 0, "width": w, "height": 300}, full_page=True)
    print("errors:", msgs[:5]); b.close()
