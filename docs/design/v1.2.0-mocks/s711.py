from lib import *
from s36 import PAGE, pwfield

def toolbar(label="Search or enter address", n=3, lock=False):
    return (f'<div class="tb"><div class="addr well">{ic("lock" if lock else "search")}<span style="color:var(--mut)">{label}</span></div>'
            f'<div class="ring"><b>{n}</b></div><button class="ib" aria-label="Menu">{ic("more")}</button></div>')

MARK = '<div class="mark"><svg viewBox="0 0 108 108" width="72" height="72"><use href="#v-logo"/></svg></div>'
ESS = [("M",20,"Mail"),("N",150,"News"),("W",200,"Wiki"),("G",260,"Git"),("R",350,"Reeds"),("F",90,"Film"),("T",300,"Trains"),("S",40,"Shop")]
BM = [("Sourdough basics",28,"loafday.example"),("Karst edge walk",90,"fieldnotes.example"),("Rail timetable",350,"trains.example"),("Kotlin guide",210,"kotlinlang.example"),("Film cameras",250,"filmlab.example")]

def s7():
    out = []
    body = (label5("Tab view") + grp(seg(["Grid","List"],0,"Tab view"), "4px 8px") +
            label5("New tab page") + grp(seg(["Essentials","Bookmarks","Blank"],0,"New tab page"), "4px 8px") +
            label5("After closing the current tab, show") + grp(f'<div class="sr"><span>The previous tab</span></div><div class="sr"><span>The next tab</span></div>'))
    out.append(fig_raw(settings("Tabs", body), "1. Settings, Tabs", "One setting, three choices, in Tabs next to the other tab behaviour. Essentials is the default, so nothing changes after the update."))
    ess = f'<div class="card"><div class="ntp2">{MARK}<h5 class="mid" style="padding-top:0">Essentials</h5><div class="g4">' + "".join(f'<button class="s et">{disc(l,h,False)}<span>{n}</span></button>' for l, h, n in ESS[:4]) + '</div><div style="height:12px"></div><div class="g4">' + "".join(f'<button class="s et">{disc(l,h,False)}<span>{n}</span></button>' for l, h, n in ESS[4:]) + f'</div></div></div>{toolbar()}'
    out.append(fig_raw(ess, "2. Essentials", "Today's page: the mark, then your eight favourite sites, then recent tabs when there is room."))
    rows = "".join(f'<div class="bmrow">{disc(l,h,False)}<span><b>{t}</b><small>{u}</small></span></div>' for t, h, u in BM for l in [t[0]])
    bm = f'<div class="card"><div class="ntp2">{MARK}<div class="tools" style="padding-top:0"><h5>Bookmarks</h5><button class="txt" aria-label="All bookmarks">All</button></div>{rows}</div></div>{toolbar()}'
    out.append(fig_raw(bm, "3. Bookmarks", "Your newest bookmarks, or the folder chosen in Bookmarks, as larger rows. With no bookmarks yet, this page shows the Essentials page instead."))
    bl = f'<div class="card"><div class="ntp2"><div class="blank" aria-label="Blank page"></div></div></div>{toolbar()}'
    out.append(fig_raw(bl, "4. Blank", "A plain card, no mark and no rows. The address field is not focused on its own; tap it or the widget's search bar to type."))
    return out

def s8():
    apps = lambda hs: "".join(f'<div><i style="--h:{h}"></i>{n}</div>' for h, n in hs)
    def widget(lt, kind):
        c = "wg lt" if lt else "wg"
        b = lambda ico, lab, pv=False: f'<button class="wb{" pv2" if pv else ""}" aria-label="{lab}">{ic(ico)}</button>'
        if kind == "4x1":
            return f'<div class="{c}" style="margin:0 16px;height:72px" aria-label="Pocket Zen widget"><div class="sb" aria-label="Search or enter address">{ic("search")}<span>Search or enter address</span></div>{b("plus","New tab")}{b("mask","New private tab",True)}</div>'
        if kind == "3x1":
            return f'<div class="{c}" style="width:252px;height:72px"><div class="sb" aria-label="Search">{ic("search")}<span>Search</span></div>{b("plus","New tab")}{b("mask","New private tab",True)}</div>'
        return f'<div class="{c}" style="width:160px;height:72px"><div class="sb" aria-label="Search" style="flex:none;width:48px;padding:0;justify-content:center">{ic("search")}</div>{b("plus","New tab")}</div>'
    def home(lt):
        return (f'<div class="apps">{apps([(200,"Notes"),(30,"Maps"),(150,"Clock"),(300,"Mail")])}</div><div style="flex:1"></div>{widget(lt,"4x1")}<div style="flex:1"></div>'
                f'<div class="apps" style="padding-bottom:8px">{apps([(330,"Chat"),(180,"Weather"),(60,"Photos"),(270,"Calc")])}</div><div class="nav"><b style="background:currentColor"></b></div>')
    out = []
    out.append(fig_raw(home(False), "1. Dark, 4 x 1", "Search bar opens the app with the address field focused and the keyboard up; New tab; New private tab. No tab titles, no counts, no page names: anyone looking at the home screen learns nothing about your tabs.", cls="home"))
    out.append(fig_raw(home(True), "2. Light, 4 x 1", "Follows the phone's light or dark setting, not the app's own theme (a widget cannot read it). The private button is lilac in both.", cls="home lt"))
    def sizes(lt):
        return (f'<div class="sizes"><div><small>4 x 1</small>{widget(lt,"4x1").replace("margin:0 16px;","")}</div>'
                f'<div><small>3 x 1</small>{widget(lt,"3x1")}</div><div><small>Narrow: search icon and New tab</small>{widget(lt,"2x1")}</div></div>')
    out.append(fig_raw(sizes(False), "3. Sizes", "Search shows its word from 3 cells wide. Narrow keeps search and New tab; the private button returns when there is room. Every button is 48dp.", cls="home"))
    out.append(fig_raw(sizes(True), "4. Sizes, light", "Same three sizes with the light widget on a light wallpaper.", cls="home lt"))
    return out

def s9():
    out = []
    form = (f'<div class="web"><header>Reeds, create account</header><div class="form"><label>Email</label><div class="inp">sam@mail.example</div><label>Password</label><div class="inp">&nbsp;</div></div></div>')
    pw = '<span class="pw">' + "".join(f'<span class="d">{c}</span>' if (c.isdigit() or c == "-") else c for c in "Kd7p-Mw2x-Qr9t-Hb4n") + '</span>'
    gen = (f'<h3 class="st">Use a strong password</h3><div class="well fld pwf" style="min-height:64px">{pw.replace("pw","pw fv")}<button class="ib" aria-label="New password">{ic("retry")}</button></div>'
           f'<div class="btnrow two">{btn("Not now","q")}{btn("Use password","main")}</div>')
    out.append(fig_raw(f'<div class="card">{form}</div>{toolbar("reeds.example",2,True)}' + '<div class="scrim"></div>' + f'<div class="sheet" style="padding-bottom:28px"><i class="hd"></i>{gen}</div>', "1. Offered on a sign-up form", "Shows when you tap a new password field. The password is visible on purpose, so you can read it out or check it. Tap the arrow for another. 19 characters, no look-alikes (0 O 1 l)."))
    done = (f'<div class="card"><div class="web"><header>Reeds, create account</header><div class="form"><label>Email</label><div class="inp">sam@mail.example</div><label>Password</label><div class="inp" style="letter-spacing:.2em">•••••••••••••••••••</div></div></div></div>{toolbar("reeds.example",2,True)}'
            f'<div class="snack glass" style="inset:auto 14px 84px"><span>Password saved to Passwords</span><button class="txt">View</button></div>')
    out.append(fig_raw(done, "2. After Use password", "It is saved as a login for this site first, then filled into the field. If saving fails, nothing is filled and the sheet stays."))
    return out

def s10():
    page = f'<div class="card">{PAGE}</div>{toolbar("fieldnotes.example",3,True)}'
    sn = f'<div class="snack glass" style="inset:auto 14px 84px"><i class="spin"></i><span>Saving PDF</span><button class="txt" aria-label="Cancel saving PDF">Cancel</button></div>'
    return [fig_raw(page + sn, "1. Saving", "Replaces the silent wait. Cancel stops it and removes the half-written file. A finished PDF goes to Downloads like any other file, as today.")]

# README panels
FEATURES = [
 [("apps", "Essentials and new tab", "Your sites, bookmarks or a blank page"),
  ("tab", "Tabs", "Groups, pins, Undo, locked groups"),
  ("preview", "Glance", "Peek at a link without leaving the page"),
  ("fit_screen", "Compact mode", "One setting for how much toolbar you see"),
  ("bookmarks", "Bookmarks", "Folders, and a new-tab page to match"),
  ("extension", "Add-ons and Mods", "uBlock Origin and layout options"),
  ("widgets", "Home screen", "Search widget and icon shortcuts")],
 [("visibility_off", "Private tabs", "Not saved; lock some with a passcode"),
  ("key", "Passwords", "Encrypted, with autofill and generator"),
  ("shield", "Privacy", "Tracking protection and clear on exit"),
  ("backup", "Backup", "To a file, with an optional password"),
  ("palette", "Your look", "Light or dark, a colour dial, grain"),
  ("chrome_reader_mode", "Reading", "Reader, translation, save as PDF"),
  ("file_download", "Downloads", "Pause, resume and retry")],
]
SOON = [[("Boosts", "Make a site look and read your way"), ("Split view", "Two pages on one screen")]]
def mat(name):
    import pathlib
    p = pathlib.Path(__file__).parent / "icons" / f"{name}.svg"
    if p.exists():
        import re
        m = re.search(r"<svg.*</svg>", p.read_text(), re.S); return m[0]
    return None
FALLBACK = {
 "preview": '<path d="M5 4h14v10H5zM8 17h8M10 20h4"/>',
 "fit_screen": '<path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5M8 9h8v6H8z"/>',
 "bookmarks": '<path d="M7 4h10v16l-5-3.500L7 20z"/>',
 "widgets": '<rect x="4" y="4" width="7" height="7" rx="1.500"/><rect x="13" y="4" width="7" height="7" rx="1.500"/><rect x="4" y="13" width="7" height="7" rx="1.500"/><rect x="13" y="13" width="7" height="7" rx="1.500"/>',
 "backup": '<path d="M7 18a4 4 0 0 1-.5-8A5.500 5.500 0 0 1 17 8.500 4.500 4.500 0 0 1 17.500 18z"/><path d="M12 15V9m-2.500 2.500L12 9l2.500 2.500"/>',
}
def readme_icon(n):
    m = mat(n)
    if m: return m.replace("<svg ", '<svg aria-hidden="true" ', 1)
    return f'<svg class="st2" viewBox="0 0 24 24" aria-hidden="true">{FALLBACK[n]}</svg>'

def s11():
    def rd_feat(rows):
        r = "".join(f'<div class="row"><i>{readme_icon(i)}</i><p><b>{a}</b>{b}</p></div>' for i, a, b in rows)
        return f'<div class="rd"><div class="features">{r}</div></div>'
    def rd_soon(rows):
        r = "".join(f'<div class="step"><u></u><p><b>{a}</b>{b}</p></div>' for a, b in rows)
        return f'<div class="rd"><div class="soon">{r}</div></div>'
    return ('<h3 class="mh">Features</h3><figure class="rdf" style="width:auto"><div class="rdwrap">' + rd_feat(FEATURES[0]) + rd_feat(FEATURES[1]) + '</div></figure>'
            '<h3 class="mh">Coming soon</h3><figure class="rdf" style="width:auto"><div class="rdwrap">' + rd_soon(SOON[0]) + '</div></figure>')
