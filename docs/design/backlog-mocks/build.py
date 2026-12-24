# Assembles index.html from base.css + intro.html + parts/*.html. Usage: python build.py [out.html] [part ...]
import sys, pathlib
d = pathlib.Path(__file__).parent
out = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else d / "index.html"
order = sys.argv[2:] or ["compact", "small-wins", "bookmarks-newtab", "mods"]
parts = "\n".join((d / "parts" / f"{p}.html").read_text(encoding="utf-8") for p in order if (d / "parts" / f"{p}.html").exists())
intro = (d / "intro.html").read_text(encoding="utf-8") if (d / "intro.html").exists() else ""
head = '<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Pocket Zen backlog mocks</title><meta name="claude:search" content="Design mock for four features of the Pocket Zen Android browser: compact mode with a three-way toolbar setting, small wins (launcher shortcuts, save as PDF, clear on exit, desktop site per site), bookmark folders with a new-tab view, and a Mods settings screen. Tappable phone mockups in dark, light and private modes."><link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Hanken+Grotesk:wght@400;500;600&family=Rethink+Sans:wght@500;600&display=swap"><style>'
js = """<script>
document.querySelectorAll('.ctl [data-m]').forEach(b=>b.onclick=()=>{b.parentNode.querySelectorAll('button').forEach(o=>o.setAttribute('aria-pressed',o===b));document.querySelectorAll('figure:not(.private)').forEach(f=>f.className=b.dataset.m)});
document.querySelectorAll('.phone').forEach(p=>{const show=b=>{p.querySelector('.tip')?.remove();const t=document.createElement('div'),a=b.getBoundingClientRect(),c=p.getBoundingClientRect();t.className='tip';t.setAttribute('role','status');t.textContent=b.dataset.t;p.append(t);t.style.left=Math.max(14,Math.min(346-t.offsetWidth,a.left-c.left+24-t.offsetWidth/2))+'px';{const y=a.top-c.top-t.offsetHeight+2;t.style.top=(y<44?a.bottom-c.top:y)+'px'}};p.addEventListener('click',e=>{const b=e.target.closest('.nfo'),open=p.querySelector('.tip');if(b&&open?.textContent!==b.dataset.t)show(b);else open?.remove()})});
</script>"""
out.write_text(head + (d / "base.css").read_text(encoding="utf-8") + "</style></head><body><main>" + intro + parts + "</main>" + js + "</body></html>", encoding="utf-8")
print("wrote", out)
