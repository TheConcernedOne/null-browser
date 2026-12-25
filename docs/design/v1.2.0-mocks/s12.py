from lib import *

def tbar(title, right=("search", "more")):
    r = "".join(f'<button class="ib" aria-label="{n}">{ic(n)}</button>' for n in right)
    return f'<div class="tbar"><button class="ib" aria-label="Back to page">{ic("back")}</button><h4>{title}</h4>{r}</div>'

def gcard(name, h, locked=False, menu_btn=True, n=4):
    """A group card in the tray. Locked: name and a lock, nothing else."""
    mark = ""
    more = f'<button class="bt" aria-label="{"Menu for locked group " + name if locked else "Menu for " + name}">{ic("more")}</button>'
    body = f'<div class="pv lk">{ic("lock")}</div>' if locked else "<div class='pv gp' style='--h:%d'><u></u><u></u><u></u><u></u></div>" % h
    return (f'<div class="s tc" style="--h:{h}"><div class="th">{disc(name[0], h)}<span>{name}</span>{mark}{more}</div>{body}</div>')

def bottom(private=False, extra="", lit=True):
    on_t, on_p = ("", "s on") if private else ("s on", "")
    return (f'<div class="glass bb2"><button class="ib" aria-label="Tab manager menu">{ic("more")}</button>'
            f'<div class="well seg"><button class="{on_t}">Tabs</button><button class="{on_p}">{ic("mask")}Private</button></div>'
            f'<button class="s{" cta" if lit else ""} fab" aria-label="{"New private tab" if private else "New tab"}">{ic("plus")}</button></div>')

def pop(rows, style):
    r = "".join(f'<div class="{c}">{ic(i)}{t}</div>' for i, t, c in rows)
    return f'<div class="pop" role="menu" style="{style}">{r}</div>'

def tray_groups(menu=None, dim=False, sheet_open=False):
    body = (f'<div class="tray2">{tbar("5 tabs")}<h5>Open</h5><div class="g2">'
            + gcard("Trip", 28) + gcard("Work", 200, locked=True)
            + tile("Kotlin guide", 210, cur=True) + tile("Film cameras", 250)
            + tile("Rail timetable", 350) + tile("Morning Wire", 150) + '</div></div>')
    return body + bottom(lit=not sheet_open) + (menu or "")

def s1():
    out = []
    # 1 tray + Lock group in the group menu
    m = pop([("sliders", "Edit group", ""), ("lock", "Lock group", ""), ("folder", "Ungroup", ""), ("x", "Delete group", "dng")], "top:196px;left:34px")
    out.append(fig_raw(tray_groups(m), "1. Lock a group", "The group menu gets one row, Lock group. The locked card next to it shows its name and a lock. No pictures, titles or count; the tab count in the title leaves it out too.", label="Tab tray with a group menu open and a locked group card"))
    # 2 locked card menu
    m2 = pop([("unlock", "Remove lock", ""), ("x", "Delete group", "dng")], "top:196px;left:128px")
    out.append(fig_raw(tray_groups(m2), "2. Menu on a locked card", "Only two rows: both ask for the passcode first. Rename and Ungroup would show what is inside, so they wait until the group is open."))
    # 3 no passcode
    body = tray_groups(sheet_open=True) + sheet(
        f'<h3 class="st">Set a passcode to lock groups</h3><div class="btnrow two">{btn("Not now","q")}{btn("Set passcode","main")}</div>')
    out.append(fig_raw(body, "3. No passcode yet", "Lock group asks for one first. Set passcode opens the same Settings dialog as the private-tabs passcode; after saving, the group is locked."))
    # 4 unlock sheet
    body = tray_groups(sheet_open=True) + sheet(
        f'<h3 class="st">Passcode for Work</h3>{field("<span class=dots>••••</span><span class=caret></span>")}<div class="btnrow two">{btn("Cancel","q")}{btn("Unlock","main")}</div>', extra="padding-bottom:28px")
    out.append(fig_raw(body, "4. Tap a locked card", "A small sheet over the tray, above the keyboard. Enter on the keyboard also unlocks. The group stays open until you leave the app or tap Lock now."))
    # 5 wrong
    body = tray_groups(sheet_open=True) + sheet(
        f'<h3 class="st">Passcode for Work</h3>{field("<span class=dots>•••••</span><span class=caret></span>", err=True)}<span class="errt" role="alert">Wrong passcode</span><div class="btnrow two">{btn("Cancel","q")}{btn("Unlock","main")}</div>', extra="padding-bottom:28px")
    out.append(fig_raw(body, "5. Wrong passcode", "The field is cleared on the next key, the error is read out by TalkBack, and the sheet stays. After 5 wrong tries in a row it asks you to wait 30 seconds."))
    # 6 opened
    rows = "".join(f'<div class="rowt">{disc(l,h,False)}<span>{t}<small>{u}</small></span><button class="ib" aria-label="Close {t}">{ic("x")}</button></div>' for l, h, t, u in
                   [("P",200,"Project board","board.example"),("S",20,"Sprint notes","notes.example"),("D",140,"Design review","figma.example"),("C",300,"Team calendar","cal.example")])
    body = tray_groups(sheet_open=True) + sheet(
        f'<div class="gh">{disc("W",200,False).replace("disc","disc lg")}<h4>Work</h4>{ic("unlock","i mk")}{btn("Lock now","q","lock","",True)}</div><div class="rows">{rows}</div>',
        extra="padding-bottom:28px")
    out.append(fig_raw(body, "6. Opened", "It looks like any group. The open lock is only a mark, Lock now is the one action. Leaving the app, or the screen turning off, locks it again."))
    return out

# ---------- section 2: two kinds of private tabs ----------
def ptile(name, h, locked=False, sel=False, close=True):
    mark = ic("lock", "i mk") if locked else ""
    x = f'<button class="bt" aria-label="Close {name}">{ic("x")}</button>' if close and not sel else ""
    if sel: x = f'<span class="ck" style="margin-right:4px">{ic("check")}</span>'
    return (f'<div class="s tc{" sel" if sel else ""}" style="--h:{h}{";background:linear-gradient(var(--p1),var(--p2))" if locked else ""}"><div class="th">{disc(name[0], h)}<span>{name}</span>{mark}{x}</div>'
            f'<div class="pv" style="filter:saturate(.7)"><b></b><i></i><i></i><i style="width:55%"></i></div></div>')

def ptray(title, ordinary, locked=None, bar=None, sel=False, menu=""):
    sec = ""
    if locked is not None:
        sec = (f'<div class="tools"><h5>Locked</h5><button class="txt" aria-label="Hide locked tabs now">Hide now</button></div><div class="g2">{locked}</div>')
    head = f'<h5>Private</h5>' if locked is not None else ""
    body = f'<div class="tray2">{bar or tbar(title)}{head}<div class="g2">{ordinary}</div>{sec}</div>'
    return body + ("" if sel else bottom(True)) + menu

def s2():
    out = []
    o2 = ptile("Weather", 200) + ptile("Recipes", 28)
    out.append(fig_raw(ptray("2 private tabs", o2), "1. Ordinary private tabs", "Open with no passcode, as in v1.1.0. This is also how the page looks when locked private tabs exist but are hidden: same buttons, same count, no empty gap.", cls="private", label="Private tab tray, ordinary tabs only"))
    lk = ptile("Bank", 140, True) + ptile("Letters", 300, True)
    out.append(fig_raw(ptray("4 private tabs", o2, lk), "2. After typing the passcode", "Type the passcode in the address bar, as today. The tray gets a second section, Locked, under the ordinary tabs. Hide now puts them away; leaving the app does the same.", cls="private", label="Private tab tray with the locked section shown"))
    bar = (f'<div class="tbar"><button class="ib" aria-label="Done selecting">{ic("back")}</button><h4>1 selected</h4>'
           f'<button class="ib" aria-label="Select all">{ic("grid")}</button><button class="ib" aria-label="Lock selected tabs">{ic("lock")}</button><button class="ib" aria-label="Close selected tabs">{ic("x")}</button></div>')
    o3 = ptile("Weather", 200, sel=True) + ptile("Recipes", 28)
    out.append(fig_raw(ptray("", o3, lk, bar=bar, sel=True), "3. Lock an existing tab", "Long-press a private tab to select, then tap the lock. It moves to Locked and disappears from view when locked. In the Locked section the same button reads Unlock.", cls="private", label="Selecting a private tab to lock it"))
    m = pop([("maskl", "New locked private tab", ""), ("grid", "Select tabs", ""), ("x", "Close all private tabs", "dng")], "bottom:92px;left:12px")
    out.append(fig_raw(ptray("4 private tabs", o2, lk, menu=m), "4. A new locked tab", "The tab manager menu has New locked private tab while the Locked section is shown. The lit + still opens an ordinary private tab.", cls="private", label="Tab manager menu with New locked private tab"))
    # new locked tab page
    page = (f'<div class="card"><div class="ntp pv0" style="display:flex"><div class="ptile s">{ic("maskl")}</div><h4>Locked private tab</h4></div>'
            f'<div class="corner">{nfo("Only visible after you type the passcode. Hidden again when you leave the app.","Locked private tab")}</div></div>'
            f'<div class="tb"><div class="addr well">{ic("lock")}<span style="color:var(--mut)">Search or enter address</span></div><div class="ring"><b>4</b></div><button class="ib" aria-label="Menu">{ic("more")}</button></div>')
    out.append(fig_raw(page, "5. The locked tab itself", "Same page as a private tab, with a lock on the hat and glasses. The count in the ring is the tabs shown, so it matches the tray (4 here).", cls="private", label="New locked private tab"))
    # settings locked/unrevealed
    s_off = (label5("Privacy") + grp(navrow("Passwords") + navrow("Site settings")) +
             label5("Tracking protection") + grp(seg(["Standard","Strict"],0,"Tracking protection"), "4px 8px") +
             grp(swrow("HTTPS-Only mode", True) + navrow("Locked tabs passcode","On","Type the passcode in the address bar to show locked tabs.")))
    out.append(fig_raw(settings("Privacy and security", s_off), "6. Settings, locked", "One row, Locked tabs passcode, covers groups and private tabs. With locked tabs hidden, there is no switch and no count: this is today's page with a new name.", label="Settings with the locked state"))
    s_on = (label5("Privacy") + grp(navrow("Passwords") + navrow("Site settings")) +
            grp(swrow("HTTPS-Only mode", True) + navrow("Locked tabs passcode","On","Type the passcode in the address bar to show locked tabs.") + swrow("Lock all private tabs", True, "New private tabs open locked, and your open ones move to Locked.")))
    out.append(fig_raw(settings("Privacy and security", s_on), "7. Settings, shown", "Lock all private tabs appears only while the locked tabs are shown. With no passcode set, the row is not there at all.", label="Settings after typing the passcode"))
    dlg = (f'<div class="scrim"></div><div class="dlg"><h3 class="st">Lock all private tabs?</h3>'
           f'<p>2 open private tabs move to Locked. New private tabs open locked.</p><div class="btnrow two">{btn("Cancel","q")}{btn("Lock all","main")}</div></div>')
    out.append(fig_raw(settings("Privacy and security", s_on) + dlg, "8. Turning it on", "A warning stays visible because it moves tabs. Turning it off asks the other way: Unlock all moves them back and shows them without the passcode.", label="Confirmation for Lock all private tabs"))
    return out
