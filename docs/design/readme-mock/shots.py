# Full-page screenshots of the mocks (light + dark desktop, light + dark mobile). Needs `pip install playwright` + chromium.
import sys, pathlib
from playwright.sync_api import sync_playwright
here = pathlib.Path(__file__).parent.resolve()
with sync_playwright() as p:
    b = p.chromium.launch()
    for k in (sys.argv[1:] or 'abc'):
        for scheme in ('light', 'dark'):
            for name, vp in (('', {'width': 1000, 'height': 900}), ('-mobile', {'width': 390, 'height': 844})):
                ctx = b.new_context(viewport=vp, color_scheme=scheme, device_scale_factor=1 if not name else 2)
                pg = ctx.new_page()
                pg.goto((here / f'{k}.html').as_uri())
                pg.screenshot(path=str(here / f'{k}-{scheme}{name}.png'), full_page=True)
                ctx.close()
    b.close()
