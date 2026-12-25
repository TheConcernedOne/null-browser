# Assembles index.html. Run: python build.py   (reads ../backlog-mocks/base.css, the app's tokens)
import pathlib, sys
here = pathlib.Path(__file__).parent; sys.path.insert(0, str(here))
import lib, s12, s36, s711
from css import CSS

def section(num, title, intro, figs, extra=""):
    return f'<h2 id="s{num}"><span class="n">{num}.</span> {title}</h2><p class="intro">{intro}</p><div class="sheetrow">{"".join(figs)}</div>{extra}'

CALLS = [
 ("Locked group", "The card stays in the tray as a name and a lock (as briefed). Contents are hidden everywhere else too: tray search, address suggestions, history, Recently closed, the widget and the Recents thumbnail. Counts in the title and the ring leave locked tabs out."),
 ("Locked group", "Rename and Ungroup are not offered on a locked card, because both would show what is inside. Delete group and Remove lock ask for the passcode."),
 ("Locked group", "One passcode, one group at a time: opening Work does not open anything else. Leaving the app, or the screen turning off, locks it again; Lock now does it at once."),
 ("Locked group", "Under a sheet the page is dimmed and the sheet's own button is the one lit button on that screen."),
 ("Two kinds", "The tray always shows Tabs and Private, with or without locked tabs, so the screen never differs. Ordinary private tabs open with no passcode."),
 ("Two kinds", "Locked private tabs sit in a Locked section under the ordinary ones, with a lock on each tile. New locked tab is in the tab manager menu; Lock and Unlock are in the select bar. I kept one + button so a screen has one lit button."),
 ("Two kinds", "Settings: one row, Locked tabs passcode (groups and private). Lock all private tabs shows only while the locked tabs are shown, so a stranger sees nothing new."),
 ("Two kinds", "Typing the passcode in the address bar stays silent, as today. The way to see it worked is to open the tray."),
 ("Backup", "Group Backup sits in Settings > General, under Import from Firefox. Password is off by default, typed twice, with show and hide."),
 ("Backup", "\"If you forget this password, the backup cannot be opened\" is always visible: it is a warning before something that cannot be undone."),
 ("Backup", "Restore always shows the replace warning and the backup's date; nothing is changed until Restore is tapped."),
 ("Downloads", "Running rows have Pause only; Cancel appears once paused. That keeps a stray tap from throwing away a long download. Failed rows give Retry and the reason in red text."),
 ("Site search", "The chip is created by choosing the Search YouTube suggestion. A typed space does not make one: people type \"youtube music\" as plain words, and a space rule would turn those into a surprise."),
 ("Colour dial", "Today's five colours stay as quick picks. The dial is one new row in Appearance, so Appearance stays short."),
 ("Colour dial", "The page behind the dial is the live preview. Colours are clamped: strength cannot reach the rim, ground lightness is fixed, and the accent is solved for contrast. Worst case in the table below is 4.7:1 (dark) and 5.0:1 (light), checked every 5 degrees of hue."),
 ("Colour dial", "Grain is drawn on the ground only, never on cards, tiles or text. Private tabs keep plum."),
 ("New tab", "Placed in Settings > Tabs. Essentials stays the default, so an update changes nothing for anyone."),
 ("Widget", "RemoteViews only: no tab titles, no field to type in, system font. The search bar opens the app with the address field focused. The private button is hidden on narrow sizes before search is."),
 ("Widget", "Depth is drawn with gradient drawables (a top highlight and a darker well), not shadows, which RemoteViews cannot do."),
 ("Password generator", "The password is shown in the open. Use password saves the login first and then fills it. 19 characters, no look-alike characters."),
 ("Save as PDF", "A snackbar with a spinner and Cancel above the toolbar, not a dialog, so the page stays usable."),
 ("README", "Features now has 14 rows in two panels of 7, grouped as browsing, then your data and look. Full-screen browsing is gone. Coming soon has only Boosts and Split view."),
]

def build():
    # symbol for the app mark, same traced numbers as the other mocks
    src = (here.parent / "backlog-mocks" / "parts" / "small-wins.html").read_text(encoding="utf-8")
    a = src.index('<symbol id="sw-logo"'); b = src.index('</symbol>', a) + 9
    logo = src[a:b].replace("sw-logo", "v-logo").replace("sw-lg", "v-lg")
    base = (here.parent / "backlog-mocks" / "base.css").read_text(encoding="utf-8")
    secs = [
      section(1, "Locked tab group", "Lock a group from its menu. The card then shows only a name and a lock.", s12.s1()),
      section(2, "Two kinds of private tabs", "Ordinary private tabs need no passcode. Locked private tabs are a second, hidden set that appears only after the passcode is typed.", s12.s2()),
      section(3, "Backup", "Export and restore, with an optional password.", s36.s3()),
      section(4, "Downloads: pause, resume, retry", "Row actions and the matching notification.", s36.s4()),
      section(5, "Site search", "Type a known site's name, choose Search YouTube, and a chip takes over the field.", s36.s5()),
      section(6, "Colour dial", "Up to three colours, grain, and the old quick picks. Flip Dark and Light at the top to compare.", s36.s6(),
              '<h3 class="mh">Readable at every hue (worst case: strength at maximum, every 30 degrees)</h3><p class="intro">Each swatch: the ground, ink text (Aa), muted text (number: ratio), and the accent button with its label (number: ratio). All are 4.5:1 or better; worst-case numbers are on the left.</p>' + s36.contrast_table()),
      section(7, "New tab", "Choose what a new tab shows.", s711.s7()),
      section(8, "Home-screen widget", "Search, New tab and New private tab. Nothing about your tabs.", s711.s8()),
      section(9, "Password generator", "A suggested password on a sign-up form.", s711.s9()),
      section(10, "Save as PDF", "Progress with Cancel.", s711.s10()),
      f'<h2 id="s11"><span class="n">11.</span> README panels</h2><p class="intro">Proposed texts for docs/readme/src/panels.py, drawn as the README would show them. Remove: Full-screen browsing.</p>' + s711.s11(),
    ]
    calls = "".join(f"<li><b>{t}:</b> {x}</li>" for t, x in CALLS)
    toc = " &middot; ".join(f'<a href="#s{i}">{i}</a>' for i in range(1, 12))
    js = """<script>
document.querySelectorAll('.ctl [data-m]').forEach(b=>b.onclick=()=>{b.parentNode.querySelectorAll('button').forEach(o=>o.setAttribute('aria-pressed',o===b));document.querySelectorAll('figure').forEach(f=>{if(!f.classList.contains('private'))f.classList.toggle('light',b.dataset.m==='light')});document.body.classList.toggle('lt',b.dataset.m==='light')});
document.querySelectorAll('.phone').forEach(p=>{const show=b=>{p.querySelector('.tip')?.remove();const t=document.createElement('div'),a=b.getBoundingClientRect(),c=p.getBoundingClientRect();t.className='tip';t.setAttribute('role','status');t.textContent=b.dataset.t;p.append(t);t.style.left=Math.max(14,Math.min(346-t.offsetWidth,a.left-c.left+24-t.offsetWidth/2))+'px';{const y=a.top-c.top-t.offsetHeight+2;t.style.top=(y<44?a.bottom-c.top:y)+'px'}};p.addEventListener('click',e=>{const b=e.target.closest('.nfo'),open=p.querySelector('.tip');if(b&&open?.textContent!==b.dataset.t)show(b);else open?.remove()})});
</script>"""
    head = ('<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Pocket Zen v1.2.0 mocks</title>'
            '<meta name="claude:search" content="Design mock for Pocket Zen v1.2.0: locked tab groups, two kinds of private tabs, backup, download pause and resume, site search, colour dial, new tab choice, home-screen widget, password generator, save as PDF, README panels.">'
            '<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Hanken+Grotesk:wght@400;500;600&family=Rethink+Sans:wght@500;600&display=swap"><style>')
    intro = ('<h1>Pocket Zen v1.2.0</h1><p>Eleven changes, each drawn as today\'s screen plus the change. Dark and light: use the switch. Private screens always stay plum. Tap an (i) to read its line. Choices are at the end.</p>'
             f'<div class="ctl"><div><button data-m="" aria-pressed="true">Dark</button><button data-m="light" aria-pressed="false">Light</button></div><div class="toc">{toc}</div></div>')
    html = (head + base + CSS + "\n".join(lib.TINT_RULES) + ".toc{align-self:center;font-size:14px}.toc a{color:#231E22;display:inline-block;min-width:24px;padding:12px 4px;text-align:center}body.lt{background:#DDD8D4}"
            f'</style></head><body><svg width="0" height="0" style="position:absolute" aria-hidden="true"><defs>{logo}</defs></svg><main>{intro}{"".join(secs)}<h2 id="calls">My calls</h2><ol class="calls">{calls}</ol></main>{js}</body></html>')
    (here / "index.html").write_text(html, encoding="utf-8")
    print("wrote", here / "index.html", len(html)//1024, "KB")

build()
