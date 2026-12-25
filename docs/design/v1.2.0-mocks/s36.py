from lib import *
from s12 import bottom, tbar, gcard, ptray, ptile

LOGO_YT = '<svg class="lo2" viewBox="0 0 24 24" style="fill:#F00"><path d="M23.498 6.186a3.016 3.016 0 0 0-2.122-2.136C19.505 3.545 12 3.545 12 3.545s-7.505 0-9.377.505A3.017 3.017 0 0 0 .502 6.186C0 8.07 0 12 0 12s0 3.93.502 5.814a3.016 3.016 0 0 0 2.122 2.136c1.871.505 9.376.505 9.376.505s7.505 0 9.377-.505a3.015 3.015 0 0 0 2.122-2.136C24 15.93 24 12 24 12s0-3.93-.502-5.814zM9.545 15.568V8.432L15.818 12l-6.273 3.568z"/></svg>'
PAGE = webpage("Field Notes", '<h3>A slow walk along the Karst edge</h3><small>12 min read</small><div class="im"></div><i></i><i></i><i style="width:60%"></i><i></i>')

def pwfield(ph, shown=None, err=False, label=None):
    eye = f'<button class="ib" aria-label="{"Hide" if shown else "Show"} password">{ic("eyeoff" if shown else "eye")}</button>'
    c = shown if shown else '<span class="dots">••••••••</span>'
    return field(c if (shown or ph is None) else None, ph, err, eye)

# ---------- 3. backup ----------
def s3():
    out = []
    gen = (grp(navrow("Import from Firefox") + navrow("Search engine", "Google") + navrow("Default browser app")) +
           label5("Backup", "A backup holds tabs, bookmarks, history and settings. Saved passwords are not included.") +
           grp(navrow("Export backup") + navrow("Restore backup") + navrow("Export bookmarks")) +
           grp(swrow("Play media in background", True)))
    out.append(fig_raw(settings("General", gen), "1. Settings, General", "A Backup group sits under Import from Firefox. Export bookmarks writes a plain bookmarks file other browsers can read."))
    shd = '<div class="scrim"></div>'
    base = settings("General", gen) + shd
    out.append(fig_raw(base + sheet(f'<h3 class="st">Export backup</h3>{swrow("Protect with a password", False)}<div class="btnrow two">{btn("Cancel","q")}{btn("Export","main")}</div>', extra="padding-bottom:28px").replace('<div class="scrim"></div>',''),
        "2. Export, no password", "Password is optional and off by default. Export opens the system Save dialog with a file name like pocket-zen-2026-12-25.zbk."))
    pw = (f'<h3 class="st">Export backup</h3>{swrow("Protect with a password", True)}'
          f'<div style="display:grid;gap:8px;padding:4px 0 0">{pwfield(None, "Maple-4-river")}{pwfield("Repeat password", None, True)}</div>'
          f'<span class="errt" role="alert">Passwords do not match</span>'
          f'<div class="warn" style="margin:12px 4px 0">{ic("warn")}<span>If you forget this password, the backup cannot be opened.</span></div>'
          f'<div class="btnrow two">{btn("Cancel","q")}{btn("Export","main",extra="opacity:.5")}</div>')
    out.append(fig_raw(base + sheet(pw, extra="padding-bottom:28px").replace('<div class="scrim"></div>',''), "3. Export with a password", "Typed twice. The eye shows or hides each field. Export stays off until both match, and there is no recovery option: that is why the line is always visible."))
    rp = (f'<h3 class="st">Backup password</h3>{pwfield(None)}'
          f'<span class="errt" role="alert">Wrong password</span><div class="btnrow two">{btn("Cancel","q")}{btn("Open","main")}</div>')
    out.append(fig_raw(base + sheet(rp, extra="padding-bottom:28px").replace('<div class="scrim"></div>',''), "4. Restore: password", "Asked only when the chosen file is password protected. A wrong password can be tried again as often as needed."))
    dlg = lambda t, p, a, b="": f'<div class="scrim"></div><div class="dlg"><h3 class="st">{t}</h3><p>{p}</p><div class="btnrow {"two" if b else ""}">{b}{a}</div></div>'
    out.append(fig_raw(settings("General", gen) + dlg("Replace your data?", "Your current tabs, bookmarks, history and settings will be replaced by this backup (made 21 Dec 2026). Pocket Zen restarts.", btn("Restore","main"), btn("Cancel","q")),
        "5. Restore: confirm", "Shows when the backup was made. Restore is the one lit button; nothing changes until it is tapped."))
    out.append(fig_raw(settings("General", gen) + dlg("This is not a Pocket Zen backup", "Choose a file made with Export backup.", btn("OK","main")),
        "6. Error: wrong file", "Checked before anything is read in. No data is touched."))
    out.append(fig_raw(settings("General", gen) + dlg("Made by a newer version", "This backup is from Pocket Zen 1.4.0. Update the app to restore it.", btn("OK","main")),
        "7. Error: newer version", "Older backups always restore. A newer one is refused, never half read."))
    rest = (f'<div class="ntp pv0" style="position:absolute;inset:0;display:flex;align-items:center;justify-content:center;flex-direction:column;gap:20px;padding:0">'
            f'<div class="mark" style="margin:0;background:#1d1d1d"><svg viewBox="0 0 108 108" width="72" height="72"><use href="#v-logo"/></svg></div>'
            f'<div style="display:flex;align-items:center;gap:12px;font-size:16px"><i class="spin"></i>Restoring backup</div></div>')
    out.append(fig_raw(rest, "8. Restoring", "A plain full screen with no buttons: tabs and data are swapped, then the app restarts itself on the restored tabs.", status=True))
    return out

# ---------- 4. downloads ----------
def dl_row(kind):
    if kind == "run":
        tx = '<b>trail-map-2026.pdf</b><div class="prog"><i style="width:34%"></i></div><small>6.1 of 18 MB</small>'
        act = f'<button class="s ibq" aria-label="Pause trail-map-2026.pdf">{ic("pause")}</button>'
    elif kind == "pause":
        tx = '<b>city-guide-lisbon.zip</b><div class="prog paused"><i style="width:62%"></i></div><small>Paused, 41 of 66 MB</small>'
        act = f'<div class="dact"><button class="s ibq" aria-label="Resume city-guide-lisbon.zip">{ic("play")}</button><button class="s ibq" aria-label="Cancel city-guide-lisbon.zip">{ic("x")}</button></div>'
    elif kind == "fail":
        tx = '<b>podcast-ep-14.mp3</b><small class="er">Failed, connection lost</small>'
        act = f'<button class="s ibq" aria-label="Retry podcast-ep-14.mp3">{ic("retry")}</button>'
    else:
        tx = '<b>receipt-dec.pdf</b><small>212 KB, 21 Dec 2026</small>'
        act = f'<button class="ibq" aria-label="Download actions">{ic("more")}</button>'
    return f'<div class="dli"><span class="fi well">{ic("file")}</span><span class="tx">{tx}</span>{act}</div>'

def s4():
    out = []
    lst = grp(dl_row("run") + dl_row("pause") + dl_row("fail") + dl_row("done"), "4px 16px")
    body = topbar("Downloads") + f'<div class="set">{label5("Now")}{lst.replace(dl_row("done"),"")}{label5("Earlier")}{grp(dl_row("done"))}</div>'
    out.append(fig_raw(body, "1. Downloads", "Running rows show a bar, Pause, and no Cancel until paused (fewer taps on the wrong one). Paused: Resume and Cancel. Failed: Retry, with the reason in red text. Retry starts again from the start if the site cannot resume."))
    def nt(title, sub, bar, acts):
        b = f'<div class="np"><i style="width:{bar}%"></i></div>' if bar is not None else ""
        a = "".join(f'<button>{x}</button>' for x in acts)
        return f'<div class="ntf"><div class="hd2"><span class="app"><svg viewBox="0 0 108 108"><use href="#v-logo"/></svg></span>Pocket Zen, Downloads</div><b>{title}</b><div class="sub">{sub}</div>{b}<div class="na">{a}</div></div>'
    sh = (f'<div style="padding:16px 0 4px"></div>' + nt("trail-map-2026.pdf", "6.1 of 18 MB", 34, ["Pause"]) +
          nt("city-guide-lisbon.zip", "Paused, 41 of 66 MB", 62, ["Resume", "Cancel"]) + nt("podcast-ep-14.mp3", "Failed, connection lost", None, ["Retry"]))
    out.append(fig_raw(sh, "2. Notification", "The same actions as the row, as the system draws them (system font and colours). Running shows Pause only, like the row; Cancel comes after Pause. Pause turns the bar into a still one. Tapping the body opens Downloads.", cls="shade"))
    return out

# ---------- 5. site search ----------
def bar_phone(inner_addr, sug, label):
    page = f'<div class="card"><div class="web" style="opacity:.0"></div><div class="sug">{sug}</div></div>'
    tb = f'<div class="tb"><div class="addr well">{inner_addr}</div><button class="ib" aria-label="Clear">{ic("x")}</button></div>'
    return page + tb

def srow(icon, html, top=False):
    return f'<div class="rt{" hl" if top else ""}">{icon}<span>{html}</span></div>'

def s5():
    out = []
    g = ic("search")
    a1 = f'{ic("search")}<span class="typed">youtube<i class="caret" style="display:inline-block;width:2px;height:22px;background:var(--ac);vertical-align:-5px"></i></span>'
    s1 = (srow(LOGO_YT, "Search <b>YouTube</b>", True) + srow(ic("globe"), "<b>youtube</b>.com") + srow(g, "<b>youtube</b> music") + srow(g, "<b>youtube</b> to mp3") + srow(g, "<b>youtube</b> kids"))
    out.append(fig_raw(bar_phone(a1, s1, ""), "1. Type a known name", "The first suggestion is Search YouTube, highlighted like a pressed-in row. Typing a space does nothing special, so \"youtube music\" still searches normally."))
    chip = f'<span class="chip"><button aria-label="Searching YouTube. Remove"><span>{LOGO_YT}YouTube{ic("x")}</span></button></span>'
    a2 = f'{chip}<span class="typed">cats<i class="caret" style="display:inline-block;width:2px;height:22px;background:var(--ac);vertical-align:-5px"></i></span>'
    s2 = (srow(g, "<b>cats</b>") + srow(g, "<b>cats</b> funny") + srow(g, "<b>cats</b> compilation") + srow(g, "<b>cats</b> 10 hours"))
    out.append(fig_raw(bar_phone(a2, s2, ""), "2. The chip", "Tapping the suggestion puts a YouTube chip in the field. Suggestions now come from YouTube's search. Enter opens the YouTube results page."))
    a3 = f'{chip}<span class="typed" style="color:var(--mut)"><i style="display:inline-block;width:2px;height:22px;background:var(--ac);vertical-align:-5px;margin-right:2px"></i>Search YouTube</span>'
    out.append(fig_raw(bar_phone(a3, "", ""), "3. Take it off", "Backspace on an empty field, or tapping the chip, removes it and brings the name back as text (\"youtube\"). The Back button does the same once, before it closes the bar."))
    return out

# ---------- 6. colour dial ----------
def wheel(dots, sel):
    d = ""
    for k, (h, s, x, y) in enumerate(dots):
        d += f'<button class="dot{" on" if k == sel else ""}" style="left:{x}%;top:{y}%;--dc:hsl({h} 62% 56%)" aria-label="Colour {k+1} of {len(dots)}"><i></i></button>'
    return f'<div class="wheelbox"><div class="wheel" role="group" aria-label="Colour wheel"><div class="zone"></div>{d}</div></div>'

SW = [("#F4B48A", "Peach"), ("#A8D5A2", "Sage"), ("#9CCBF5", "Sky"), ("#C8B6F5", "Lilac"), ("#F5A9C0", "Rose")]
SWL = [("#9A4F28", ""), ("#356239", ""), ("#275C88", ""), ("#6143A8", ""), ("#983857", "")]
def quick(sel=0, none=False):
    b = "".join(f'<button class="{"on" if (i == sel and not none) else ""}" style="--c:var(--q{i})" aria-label="{n}"><i></i></button>' for i, (c, n) in enumerate(SW))
    return f'<div class="qp" style="--q0:#F4B48A;--q1:#A8D5A2;--q2:#9CCBF5;--q3:#C8B6F5;--q4:#F5A9C0">{b}</div>'

def dial_screen(dots, sel, grain, count_label, can_add=True):
    cd = "".join(f'<button class="cdot{" on" if k == sel else ""}" style="--dc:hsl({h} 62% 56%)" aria-label="Colour {k+1}"><i></i></button>' for k, (h, s, x, y) in enumerate(dots))
    add = f'<button class="s v-btn sm" aria-label="Add a colour"{"" if can_add else " disabled"} style="{"" if can_add else "opacity:.45"}">Add</button>'
    rem = f'<button class="s v-btn sm" aria-label="Remove colour {sel+1}"{"" if len(dots)>1 else " disabled"} style="{"" if len(dots)>1 else "opacity:.45"}">Remove</button>'
    body = (label5("Quick picks", "Presets set one colour. Move the dots to change them.") + grp(quick(none=True), "6px 16px") +
            label5("Colours") + grp(wheel(dots, sel) + f'<div class="chipsr">{cd}<span style="flex:1"></span>{add}{rem}</div>', "8px 16px 12px") +
            label5("Grain") + grp(f'<div class="kv"><span>Grain</span><em>{int(grain*100)}%</em></div><div class="slider" role="slider" aria-label="Grain" aria-valuenow="{int(grain*100)}" aria-valuemin="0" aria-valuemax="100"><span class="tr"></span><span class="fl" style="width:{grain*100*.94:.0f}%"></span><span class="th2" style="left:{grain*100*.94:.0f}%"></span></div>', "4px 16px 8px") +
            f'<div style="padding-top:12px"><button class="s v-btn">Reset to default</button></div>')
    return settings("Colour dial", body)

def s6():
    out = []
    t2 = tint("tn2", [(24, .62), (250, .55)], .25)
    t3 = tint("tn3", [(24, .62), (250, .55), (150, .6)], .6)
    # appearance
    app = (label5("Theme") + grp(seg(["Auto","Light","Dark"],2,"Theme"), "4px 8px") +
           label5("Colour") + grp(quick(none=True) .replace('class="qp"','class="qp" style="--q0:#F4B48A;--q1:#A8D5A2;--q2:#9CCBF5;--q3:#C8B6F5;--q4:#F5A9C0"'), "6px 16px") +
           grp(navrow("Colour dial", "2 colours")) + label5("Toolbar position") + grp(seg(["Bottom","Top"],0,"Toolbar position"), "4px 8px"))
    out.append(fig_raw(settings("Appearance", app), "1. Appearance", "Today's five colours stay as quick picks. One new row, Colour dial, opens the dial. The row's value reads 1 colour, 2 colours or 3 colours.", cls=f"tint {t2}"))
    d2 = [(24, .62, 66, 30), (250, .55, 30, 68)]
    out.append(fig_raw(dial_screen(d2, 0, .25, "2"), "2. Colour dial", "The wheel sets hue (angle) and strength (distance). The page behind it is the live preview. Up to three dots; the first sets the accent. Dots cannot leave the lit ring: the dark rim is out of range.", cls=f"tint {t2}"))
    d3 = [(24, .62, 66, 30), (250, .55, 30, 68), (150, .6, 62, 74)]
    out.append(fig_raw(dial_screen(d3, 2, .6, "3", False), "3. Three colours, more grain", "Add turns off at three. Grain goes from 0 to 100% but never above a light speckle on the ground, and never on cards or text.", cls=f"tint {t3}"))
    # new tab
    ntp = (f'<div class="card"><div class="ntp"><div class="mark"><svg viewBox="0 0 108 108" width="72" height="72"><use href="#v-logo"/></svg></div>'
           f'<h5 class="mid" style="padding-top:0">Essentials</h5><div class="g4">' + "".join(f'<button class="s et">{disc(l,h,False)}<span>{n}</span></button>' for l, h, n in [("M",20,"Mail"),("N",150,"News"),("W",200,"Wiki"),("G",260,"Git")]) + '</div></div></div>'
           f'<div class="tb"><div class="addr well">{ic("search")}<span style="color:var(--mut)">Search or enter address</span></div><div class="ring"><b>5</b></div><button class="ib" aria-label="Menu">{ic("more")}</button></div>')
    out.append(fig_raw(ntp, "4. Where it shows: new tab", "The gradient is the ground around the card and under the status bar, as the graphite one is today. The card itself stays neutral.", cls=f"tint {t2}"))
    tr = (f'<div class="tray2">{tbar("5 tabs")}<h5>Open</h5><div class="g2">' + tile("Kotlin guide", 210, cur=True) + tile("Film cameras", 250) + tile("Rail timetable", 350) + tile("Morning Wire", 150) + '</div></div>' + bottom())
    out.append(fig_raw(tr, "5. Tab tray", "Tiles and the frosted bar keep their own surfaces. The current tab's ring and the lit + use the colour from the first dot.", cls=f"tint {t2}"))
    pg = (f'<div class="card">{PAGE}</div><div class="tb"><div class="addr well">{ic("lock")}<span>fieldnotes.example</span></div><div class="ring"><b>5</b></div><button class="ib" aria-label="Menu">{ic("more")}</button></div>')
    out.append(fig_raw(pg, "6. Toolbar ground", "The toolbar's translucent layers sit straight on the gradient. Nothing behind the web page changes: pages are never tinted.", cls=f"tint {t2}"))
    o2 = ptile("Weather", 200) + ptile("Recipes", 28)
    out.append(fig_raw(ptray("2 private tabs", o2), "7. Private keeps plum", "Whatever the dial says, private tabs keep the plum ground and lilac accent, in every mode.", cls="private"))
    return out

def contrast_table():
    rows = ""
    for mode in ("dark", "light"):
        cells = ""
        worst = 99
        for h in range(0, 360, 30):
            st = ground([(h, 1.0)], mode)
            inkc = hexrgb(INK[mode]); mut = hexrgb(TMUTED[mode])
            c = min(contrast(inkc, hexrgb(x)) for x in st); cm = min(min(contrast(mut, hexrgb(x)), contrast(hexrgb(TCAP[mode]), hexrgb(x))) for x in st)
            a, ai = accent(h, mode)
            ca = contrast(ai, a); worst = min(worst, c, cm, ca)
            cells += (f'<div class="cs" style="background:{grad_css(st)};color:{INK[mode]}"><b style="color:{INK[mode]}">Aa</b><span style="color:{TMUTED[mode]}">{cm:.1f}</span>'
                      f'<i style="background:{hx(a)};color:{hx(ai)}">{ca:.1f}</i></div>')
        rows += f'<div class="crow"><div class="cl">{mode.title()}<br>worst {worst:.1f}:1</div>{cells}</div>'
    return rows
