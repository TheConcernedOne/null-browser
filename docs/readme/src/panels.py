"""Draws the README panels (docs/readme/panel-*.png) in the app's own look and fonts.

Run from the repo root: python docs/readme/src/panels.py <chrome.exe> <folder with Material "round" SVG icons> <temp folder>
Each panel is its own picture, so two sit side by side on a computer and stack on a phone.
"""
import pathlib, re, subprocess, sys

chrome, icons, tmp = sys.argv[1], pathlib.Path(sys.argv[2]).resolve(), pathlib.Path(sys.argv[3]).resolve()
root = pathlib.Path(__file__).resolve().parents[3]
fonts = root / "app/src/main/res/font"

FEATURES = [
    [("apps", "Essentials", "Your 8 favourite sites, always one tap away"),
     ("tab", "Tabs", "Groups, pinned tabs, search and Undo"),
     ("visibility_off", "Private tabs", "Not saved, with an optional passcode"),
     ("fullscreen", "Full-screen browsing", "Swipe up for the address bar"),
     ("extension", "Add-ons", "uBlock Origin and other Firefox add-ons"),
     ("shield", "Privacy", "Tracking protection and HTTPS-Only mode")],
    [("key", "Passwords", "Encrypted on the phone, with autofill"),
     ("file_download", "Import from Firefox", "Bookmarks, history and passwords"),
     ("chrome_reader_mode", "Reader view", "Clean articles without the clutter"),
     ("translate", "Translation", "Pages translated on the phone"),
     ("headphones", "Media", "Background audio and picture-in-picture"),
     ("palette", "Your look", "Light or dark, five accent colours")],
]
SOON = [
    [("Glance", "Peek at a link without leaving the page"),
     ("Compact mode", "One setting for how much toolbar you see"),
     ("Launcher shortcuts", "New tab or private tab from the app icon"),
     ("Save as PDF", "Keep a page to read later")],
    [("Clear on exit", "Leave nothing behind when you close the app"),
     ("Desktop site per website", "Remembered for each site"),
     ("Bookmark folders", "And a new-tab page to match"),
     ("Mods", "Options for layout, reading and gestures")],
]
THEMES = {
    "dark": dict(text="#EDE6EA", muted="#B3AAB1", accent="#F6B58C", raised="linear-gradient(#373239,#29252C)", light="rgba(255,255,255,.13)",
                 shade="0 6px 16px -4px rgba(0,0,0,.5)", tile="linear-gradient(#4A434C,#352F38)", line="rgba(246,181,140,.35)", ground="#0d1117"),
    "light": dict(text="#231E22", muted="#5F565B", accent="#9A4F28", raised="linear-gradient(#FFFFFF,#F5F0EC)", light="rgba(255,255,255,.95)",
                  shade="0 6px 16px -4px rgba(78,52,38,.28)", tile="linear-gradient(#FFFFFF,#EDE4DE)", line="rgba(154,79,40,.35)", ground="#ffffff"),
}

def font(name):
    return next(f for f in sorted(fonts.iterdir()) if name in f.name).as_uri()

def page(kind, rows, t):
    if kind == "features":
        items = "".join(f'<div class="row"><i>{re.search(r"<svg.*</svg>", (icons / (icon + ".svg")).read_text(), re.S)[0]}</i><p><b>{a}</b>{b}</p></div>' for icon, a, b in rows)
    else:
        items = "".join(f'<div class="step"><u></u><p><b>{a}</b>{b}</p></div>' for a, b in rows)
    return f"""<!DOCTYPE html><meta charset="utf-8"><style>
@font-face{{font-family:T;src:url("{font('rethink')}");font-weight:400 800}}
@font-face{{font-family:B;src:url("{font('hanken')}");font-weight:100 900}}
*{{margin:0;box-sizing:border-box}} body{{width:404px;padding:4px 10px 18px;font:400 14px/20px B;color:{t['muted']}}}
b{{display:block;font:600 16px/22px T;letter-spacing:-.01em;color:{t['text']}}} i{{font-style:normal}}
.features{{border-radius:24px;padding:12px 16px;background:{t['raised']};box-shadow:{t['shade']},inset 0 1px 0 {t['light']}}}
.row{{display:flex;align-items:center;gap:16px;height:64px}}
.row i{{flex:none;width:44px;height:44px;border-radius:14px;display:grid;place-items:center;background:{t['tile']};box-shadow:0 3px 8px -2px rgba(0,0,0,.28),inset 0 1px 0 {t['light']}}}
.row svg{{width:22px;height:22px;fill:{t['accent']}}}
.soon{{padding:4px 16px}}
.step{{position:relative;display:flex;gap:20px;height:64px;padding-left:4px}}
.step u{{flex:none;width:14px;height:14px;margin-top:4px;border-radius:50%;border:2px solid {t['accent']};text-decoration:none}}
.step:after{{content:"";position:absolute;left:10px;top:24px;height:38px;border-left:2px dotted {t['line']}}}
.step:last-child:after{{display:none}}
</style><div class="{kind}">{items}</div>"""

for kind, panels, height in (("features", FEATURES, 430), ("soon", SOON, 278)):
    for n, rows in enumerate(panels, 1):
        for theme, t in THEMES.items():
            html = tmp / "panel.html"
            html.write_text(page(kind, rows, t), encoding="utf-8")
            out = root / f"docs/readme/panel-{kind}-{n}-{theme}.png"
            subprocess.run([chrome, "--headless=new", "--disable-gpu", f"--user-data-dir={tmp / 'chr'}", "--allow-file-access-from-files", "--hide-scrollbars",
                            "--default-background-color=00000000", "--force-device-scale-factor=2", f"--window-size=404,{height}",
                            f"--screenshot={out}", html.as_uri()], check=True, capture_output=True)
