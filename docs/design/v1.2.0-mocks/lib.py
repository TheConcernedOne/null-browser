"""Helpers for the v1.2.0 mock page. build.py imports this. Base look comes from ../backlog-mocks/base.css (the app's tokens)."""
import colorsys

# ---------- icons (24 grid, stroke) ----------
ICONS = {
 "lock": '<rect x="5" y="11" width="14" height="9" rx="2.500"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/>',
 "unlock": '<rect x="5" y="11" width="14" height="9" rx="2.500"/><path d="M8 11V8a4 4 0 0 1 7.600-1.700"/>',
 "plus": '<path d="M12 5v14M5 12h14"/>',
 "back": '<path d="M19 12H5m6-6-6 6 6 6"/>',
 "chev": '<path d="m9 5 7 7-7 7"/>',
 "info": '<circle cx="12" cy="12" r="8"/><path d="M12 11.500v4M12 8.300v.01"/>',
 "x": '<path d="m7 7 10 10M17 7 7 17"/>',
 "check": '<path d="m5 12 5 5 9-10"/>',
 "eye": '<path d="M2.500 12S6 5.500 12 5.500 21.500 12 21.500 12 18 18.500 12 18.500 2.500 12 2.500 12z"/><circle cx="12" cy="12" r="2.800"/>',
 "eyeoff": '<path d="M3 3l18 18M10.200 5.700A9 9 0 0 1 12 5.500c6 0 9.500 6.500 9.500 6.500a15 15 0 0 1-2.600 3.300M6.300 7.300A14 14 0 0 0 2.500 12S6 18.500 12 18.500a9 9 0 0 0 4-1M9.900 9.900a3 3 0 0 0 4.200 4.200"/>',
 "pause": '<path d="M9 6v12M15 6v12" stroke-width="2.600"/>',
 "play": '<path d="M8 5.500v13l11-6.500z"/>',
 "retry": '<path d="M20 12a8 8 0 1 1-2.700-6M20 4v5h-5"/>',
 "dl": '<path d="M12 4v11m-5-5 5 5 5-5M5 20h14"/>',
 "pdf": '<path d="M7 3h7l5 5v13H7z"/><path d="M14 3v5h5M10 14h6M10 17h4"/>',
 "search": '<circle cx="10.500" cy="10.500" r="6"/><path d="m15.200 15.200 4.800 4.800"/>',
 "more": '<path d="M12 5.500v.01M12 12v.01M12 18.500v.01" stroke-width="3.200"/>',
 "star": '<path d="m12 4 2.400 5 5.400.7-4 3.800 1 5.400-4.800-2.700-4.800 2.700 1-5.400-4-3.800 5.400-.7z"/>',
 "globe": '<circle cx="12" cy="12" r="8.500"/><path d="M3.500 12h17M12 3.500c2.500 2.500 3.500 5.500 3.500 8.500s-1 6-3.500 8.500c-2.500-2.500-3.500-5.500-3.500-8.500s1-6 3.500-8.500z"/>',
 "key": '<circle cx="8" cy="15" r="4"/><path d="m11 12 8-8M16 7l3 3"/>',
 "folder": '<path d="M3.500 7a2 2 0 0 1 2-2H10l2 2.500h6.500a2 2 0 0 1 2 2V17a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2z"/>',
 "tabs": '<rect x="4" y="6" width="16" height="12" rx="3"/>',
 "dice": '<path d="M20 12a8 8 0 1 1-2.700-6M20 4v5h-5"/>',
 "up": '<path d="M12 19V6m-5 5 5-5 5 5M5 4h14"/>',
 "file": '<path d="M7 3h7l5 5v13H7z"/><path d="M14 3v5h5"/>',
 "warn": '<path d="M12 4 3 19h18z"/><path d="M12 10v4M12 16.500v.01"/>',
 "plusm": '<path d="M12 5v14M5 12h14"/>',
 "sliders": '<path d="M4 8h9M17 8h3M4 16h3M11 16h9"/><circle cx="15" cy="8" r="2"/><circle cx="9" cy="16" r="2"/>',
 "palette": '<path d="M12 3.500a8.500 8.500 0 1 0 0 17c1.400 0 2-1 1.500-2.100-.5-1.200.2-2.400 1.600-2.400H17a3.500 3.500 0 0 0 3.500-3.500C20.500 7 16.700 3.500 12 3.500z"/><path d="M7.500 12v.01M9.500 8v.01M14 7.500v.01" stroke-width="2.600"/>',
 "grid": '<rect x="4" y="4" width="6.500" height="6.500" rx="1.500"/><rect x="13.500" y="4" width="6.500" height="6.500" rx="1.500"/><rect x="4" y="13.500" width="6.500" height="6.500" rx="1.500"/><rect x="13.500" y="13.500" width="6.500" height="6.500" rx="1.500"/>',
 "mask": '<path d="M8.200 4.700c.3-.9 1.200-1.400 2.100-1.100l1.700.5 1.700-.5c.9-.3 1.800.2 2.100 1.100l1.500 5.100H6.700z" fill="currentColor" stroke="none"/><path d="M3 12h18M10.500 16.700c.9-.7 2.100-.7 3 0"/><circle cx="7.400" cy="17.300" r="3.100"/><circle cx="16.600" cy="17.300" r="3.100"/>',
 "maskl": '<path d="M8.200 4.700c.3-.9 1.200-1.400 2.100-1.100l1.700.5 1.700-.5c.9-.3 1.800.2 2.100 1.100l1.500 5.100H6.700z" fill="currentColor" stroke="none"/><path d="M3 12h18"/><rect x="8" y="15" width="8" height="6" rx="1.600"/><path d="M9.800 15v-1.200a2.200 2.200 0 0 1 4.400 0V15"/>',
 "hide": '<path d="M3 3l18 18M10.200 5.700A9 9 0 0 1 12 5.500c6 0 9.500 6.500 9.500 6.500a15 15 0 0 1-2.600 3.300M6.300 7.300A14 14 0 0 0 2.500 12S6 18.500 12 18.500a9 9 0 0 0 4-1"/>',
 "sparkle": '<path d="M12 4v3M12 17v3M4 12h3M17 12h3"/>',
 "backup": '<path d="M7 18a4 4 0 0 1-.5-8A5.500 5.500 0 0 1 17 8.500 4.500 4.500 0 0 1 17.500 18z"/><path d="M12 15V9m-2.500 2.500L12 9l2.500 2.500"/>',
 "restore": '<path d="M7 18a4 4 0 0 1-.5-8A5.500 5.500 0 0 1 17 8.500 4.500 4.500 0 0 1 17.500 18z"/><path d="M12 9v6m-2.500-2.500L12 15l2.500-2.500"/>',
 "bm": '<path d="M7 4h10v16l-5-3.500L7 20z"/>',
 "widget": '<rect x="4" y="4" width="7" height="7" rx="1.500"/><rect x="13" y="4" width="7" height="7" rx="1.500"/><rect x="4" y="13" width="7" height="7" rx="1.500"/><rect x="13" y="13" width="7" height="7" rx="1.500"/>',
}

def ic(name, cls="i", extra=""):
    return f'<svg class="{cls}" viewBox="0 0 24 24" aria-hidden="true" {extra}>{ICONS[name]}</svg>'

# ---------- colour maths (used for the dial mock and the contrast figures in SPEC.md) ----------
def hexrgb(h): h = h.lstrip("#"); return tuple(int(h[i:i+2], 16) for i in (0, 2, 4))
def lum(rgb):
    f = lambda c: (c/255/12.92) if c/255 <= .03928 else ((c/255+.055)/1.055)**2.4
    r, g, b = rgb; return .2126*f(r)+.7152*f(g)+.0722*f(b)
def contrast(a, b):
    la, lb = lum(a), lum(b); hi, lo = max(la, lb), min(la, lb); return (hi+.05)/(lo+.05)
def hsl(h, s, l):
    r, g, b = colorsys.hls_to_rgb((h % 360)/360, l, s); return (round(r*255), round(g*255), round(b*255))
def hx(rgb): return "#%02X%02X%02X" % rgb
def mix(a, b, t): return tuple(round(a[i]*(1-t)+b[i]*t) for i in range(3))
def to_hls(rgb): r, g, b = (c/255 for c in rgb); return colorsys.rgb_to_hls(r, g, b)

# base ground stops (DESIGN.md)
GROUND = {"dark": ["#221E25", "#1B191D", "#251F24"], "light": ["#F2ECE8", "#EBE4E0", "#E4DBD6"]}
INK = {"dark": "#EDE7EC", "light": "#231E22"}
MUTED = {"dark": "#B8AFB6", "light": "#5A5156"}
MAXW = {"dark": .70, "light": .60}
TMUTED = {"dark": "#C9C1C8", "light": "#4A4146"}   # muted text on a tinted ground
TCAP = {"dark": "#B3ABB2", "light": "#4F464B"}     # section-label grey on a tinted ground   # most a dot can pull a ground stop toward its hue

def tint_stop(base_hex, h, s, mode):
    """Keep the stop's own HSL lightness; pull hue/chroma toward the dot. s = dot strength 0..1 (already clamped)."""
    base = hexrgb(base_hex); _, L, _ = to_hls(base)
    target = hsl(h, .55, L + (.07 if mode == "dark" else -.04))   # a fixed small lift, so the tint is seen but luminance stays in a narrow band
    return mix(base, target, MAXW[mode] * (.25 + .75 * s))

def ground(dots, mode, base_idx=None):
    """dots: list of (hue, strength). Returns 3 hex stops top, mid, low."""
    b = GROUND[mode]
    if not dots: return b
    top = dots[0]; low = dots[-1]; mid = dots[len(dots)//2] if len(dots) == 3 else None
    t = tint_stop(b[0], *top, mode); l = tint_stop(b[2], *low, mode)
    m = tint_stop(b[1], *mid, mode) if mid else mix(t, l, .5)
    if not mid and len(dots) == 1: m = tint_stop(b[1], *top, mode)
    return [hx(t), hx(m), hx(l)]

def accent(h, mode):
    """Accent for the lit button: hue from dot 1; start at a mid lightness and step toward the ink until the label passes."""
    want = 7.0 if mode == "dark" else 5.0
    ink = hsl(h, .55, .12) if mode == "dark" else (255, 255, 255)
    L = .78 if mode == "dark" else .36
    while L > 0.05:
        c = hsl(h, .62 if mode == "dark" else .55, L)
        if contrast(ink, c) >= want: return c, ink
        L -= .01
    return c, ink

def grad_css(stops):
    return f"linear-gradient({stops[0]},{stops[1]} 55%,{stops[2]})"

def noise(alpha):
    return ("url(\"data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' width='160' height='160'>"
            "<filter id='n'><feTurbulence type='fractalNoise' baseFrequency='.85' numOctaves='2' stitchTiles='stitch'/>"
            f"<feColorMatrix values='0 0 0 0 .5  0 0 0 0 .5  0 0 0 0 .5  0 0 0 {alpha:.3f} 0'/></filter>"
            "<rect width='100%' height='100%' filter='url(%23n)'/></svg>\")")

TINT_RULES = []
def tint(name, dots, grain=0.0):
    """Registers a CSS class `name` (use on a figure together with `tint`): dark and light ground + accent for the dots."""
    out = []
    for mode, key in (("dark", "d"), ("light", "l")):
        g = grad_css(ground(dots, mode))
        if grain: g = noise(grain * .55) + "," + g
        a, ink = accent(dots[0][0], mode)
        out.append(f"--g{key}:{g};--a{key}:{hx(a)};--i{key}:{hx(ink)}")
    TINT_RULES.append("." + name + "{" + ";".join(out) + "}")
    return name

# ---------- phone parts ----------
STATUS = '<div class="status"><span>9:41</span><span>5G&ensp;82%</span></div>'
NAV = '<div class="nav"><b></b></div>'

def fig(inner, title, text, cls="", style="", label=""):
    lab = f' aria-label="{label or title}"'
    return (f'<figure class="{cls}" style="{style}"><div class="phone"{lab}>{STATUS}{inner}</div>'
            f'<figcaption><b>{title}</b>{text}</figcaption></figure>')

def fig_raw(inner, title, text, cls="", style="", label="", status=True):
    return (f'<figure class="{cls}" style="{style}"><div class="phone" aria-label="{label or title}">{STATUS if status else ""}{inner}</div>'
            f'<figcaption><b>{title}</b>{text}</figcaption></figure>')

def topbar(title, back=True):
    b = f'<button class="ib" aria-label="Back">{ic("back")}</button>' if back else ""
    return f'<div class="top glass" style="padding-top:36px">{b}<h4 style="margin-left:{8 if back else 16}px">{title}</h4></div>'

def nfo(tip, label):
    return f'<button class="nfo" aria-label="More about {label}" data-t="{tip}">{ic("info")}</button>'

def label5(text, tip=None):
    if tip: return f'<h5 class="nocap hi">{text}{nfo(tip, text)}</h5>'
    return f'<h5 class="nocap">{text}</h5>'

def navrow(title, value=None, tip=None):
    v = f'<em>{value}</em>' if value else ""
    i = nfo(tip, title) if tip else ""
    return f'<div class="sr nr" role="button" tabindex="0"><span>{title}</span>{i}{v}{ic("chev")}</div>'

def swrow(title, on, tip=None, label=None):
    i = nfo(tip, title) if tip else ""
    return (f'<div class="sr"><span>{title}</span>{i}<button class="sw{" on" if on else ""}" role="switch" aria-checked="{str(on).lower()}" '
            f'aria-label="{label or title}"><b></b></button></div>')

def grp(inner, pad="4px 16px"):
    return f'<div class="grp s" style="padding:{pad}">{inner}</div>'

def settings(title, body, back=True):
    return f'{topbar(title, back)}<div class="set">{body}</div><div class="nav" style="position:absolute;inset:auto 0 0"><b></b></div>'

def seg(options, sel, label):
    b = "".join(f'<button class="{"s on" if i == sel else ""}" role="radio" aria-checked="{str(i == sel).lower()}">{t}</button>' for i, t in enumerate(options))
    return f'<div class="seg well w3 v-seg" role="radiogroup" aria-label="{label}">{b}</div>'

def sheet(inner, handle=True, extra=""):
    h = '<i class="hd"></i>' if handle else ""
    return f'<div class="scrim"></div><div class="sheet" style="{extra}">{h}{inner}</div>'

def btn(text, kind="q", icon=None, extra="", sm=False):
    cls = ("s cta" if kind == "main" else "s") + (" sm" if sm else "")
    i = ic(icon) if icon else ""
    return f'<button class="{cls} v-btn" style="{extra}">{i}{text}</button>'

def field(content, ph=None, err=False, trail=""):
    t = content if content else f'<span class="ph">{ph}</span>'
    return f'<div class="well fld{" bad" if err else ""}"><span class="fv">{t}</span>{trail}</div>'

def disc(letter, h, sm=True):
    return f'<i class="disc{" sm" if sm else ""}" style="--h:{h}">{letter}</i>'

def tile(name, h, body="", cur=False, locked=False, close=True, mark=""):
    x = f'<button aria-label="Close {name}">{ic("x")}</button>' if close else ""
    return (f'<div class="s tc{" cur" if cur else ""}" style="--h:{h}"><div class="th">{disc(name[0], h)}<span>{name}</span>{mark}{x}</div>'
            f'<div class="pv">{body or "<b></b><i></i><i></i><i style='width:55%'></i>"}</div></div>')

def webpage(site="Field Notes", body=""):
    return f'<div class="web"><header>{site}</header>{body}</div>'
