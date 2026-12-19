// Renders a.md / b.md with GitHub's own markdown API (so GitHub's sanitizer decides what survives)
// and wraps the result in CSS that approximates GitHub's README box, light and dark.
// Usage: node build.mjs   (needs `gh` signed in; read-only call, nothing is stored on GitHub)
import { execFileSync } from 'node:child_process';
import { readFileSync, writeFileSync } from 'node:fs';

const css = `
:root{color-scheme:light dark;--fg:#1f2328;--muted:#59636e;--canvas:#fff;--subtle:#f6f8fa;--border:#d1d9e0;--link:#0969da;--codebg:rgba(129,139,152,.12);--note:#0969da;--bar:#f6f8fa}
@media (prefers-color-scheme:dark){:root{--fg:#f0f6fc;--muted:#9198a1;--canvas:#0d1117;--subtle:#151b23;--border:#3d444d;--link:#4493f8;--bar:#151b23;--note:#1f6feb}}
*{box-sizing:border-box}
body{margin:0;background:var(--canvas);color:var(--fg);font:16px/1.5 -apple-system,BlinkMacSystemFont,"Segoe UI","Noto Sans",Helvetica,Arial,sans-serif;-webkit-text-size-adjust:100%}
.mock-note{max-width:896px;margin:16px auto 8px;padding:0 16px;font-size:12px;color:var(--muted)}
.box{max-width:896px;margin:0 auto 48px;border:1px solid var(--border);border-radius:6px}
.box>header{padding:8px 16px;border-bottom:1px solid var(--border);background:var(--bar);border-radius:6px 6px 0 0;font-size:14px;font-weight:600}
.markdown-body{padding:32px;word-wrap:break-word}
@media (max-width:600px){.markdown-body{padding:16px}.box{border-left:0;border-right:0;border-radius:0}}
.markdown-body>:first-child{margin-top:0!important}.markdown-body>:last-child{margin-bottom:0!important}
.markdown-body a{color:var(--link);text-decoration:none}.markdown-body a:hover{text-decoration:underline}
.markdown-body h1,.markdown-body h2{font-weight:600;line-height:1.25;padding-bottom:.3em;border-bottom:1px solid var(--border);margin:24px 0 16px}
.markdown-body h1{font-size:2em}.markdown-body h2{font-size:1.5em}
.markdown-body p,.markdown-body ul,.markdown-body ol,.markdown-body table,.markdown-body pre,.markdown-body blockquote,.markdown-body details,.markdown-body .markdown-alert{margin:0 0 16px}
.markdown-body ul,.markdown-body ol{padding-left:2em}.markdown-body li+li{margin-top:.25em}
.markdown-body code{padding:.2em .4em;font-size:85%;background:var(--codebg);border-radius:6px;font-family:ui-monospace,SFMono-Regular,"SF Mono",Menlo,Consolas,monospace}
.markdown-body pre{padding:16px;overflow:auto;font-size:85%;line-height:1.45;background:var(--subtle);border-radius:6px}
.markdown-body pre code{padding:0;background:transparent;font-size:100%}
.markdown-body table{display:block;width:max-content;max-width:100%;overflow:auto;border-spacing:0;border-collapse:collapse}
.markdown-body th,.markdown-body td{padding:6px 13px;border:1px solid var(--border);vertical-align:top}
.markdown-body th{font-weight:600;text-align:left}.markdown-body tr{background:var(--canvas);border-top:1px solid var(--border)}
.markdown-body tr:nth-child(2n){background:var(--subtle)}
.markdown-body img{max-width:100%;background-color:transparent}
.markdown-body blockquote{padding:0 1em;color:var(--muted);border-left:.25em solid var(--border)}
.markdown-body blockquote>:last-child{margin-bottom:0}
.markdown-body .markdown-alert{padding:.5rem 1rem;color:inherit;border-left:.25em solid var(--note)}
.markdown-body .markdown-alert>:last-child{margin-bottom:0}
.markdown-body .markdown-alert-title{display:flex;align-items:center;gap:.5rem;font-weight:500;font-size:14px;line-height:1;color:var(--note)}
.markdown-body .markdown-alert-title svg{fill:currentColor}
.markdown-body summary{cursor:pointer}
`;

const page = (label, body) => `<!DOCTYPE html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>README mock, direction ${label}</title><style>${css}</style></head>
<body><div class="mock-note">Mock, direction ${label}. Approximates how GitHub renders the README (rendered by GitHub's markdown API, styled to match). Not the live README.</div>
<div class="box"><header>README</header><article class="markdown-body">${body}</article></div></body></html>`;

for (const k of (process.argv.length > 2 ? process.argv.slice(2) : ['a', 'b', 'c'])) {
  const md = readFileSync(`${k}.md`, 'utf8');
  const out = execFileSync('gh', ['api', '-X', 'POST', 'markdown', '--input', '-'], {
    input: JSON.stringify({ text: md, mode: 'gfm', context: 'TheConcernedOne/zen-android-unofficial' }),
    encoding: 'utf8',
  }).replaceAll('docs/design/readme-mock/', '');
  writeFileSync(`${k}.html`, page(k.toUpperCase(), out));
  console.log(k, out.length, 'bytes of rendered markdown');
}
