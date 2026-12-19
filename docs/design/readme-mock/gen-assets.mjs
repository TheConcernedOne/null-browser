// Generates the direction-C SVG tiles and phone placeholders (light + dark variants) into ./assets.
// Palette from DESIGN.md. Each file is a self-contained card, so it reads on either GitHub theme even if
// <picture> picks the "wrong" variant (GitHub follows the OS setting, not its own theme override).
import { writeFileSync } from 'node:fs';
const out = 'assets';
const FONT = '-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,Helvetica,Arial,sans-serif';
const T = {
  dark:  { fill: '#221E25', line: '#8B8490', lo: .8, ink: '#EDE7EC', muted: '#B8AFB6', acc: '#F4B48A', priv: '#DDB8FF', ground: '#1B191D', card: '#211E24', tile: '#2B282D', off: '#4A464C', bar: '#EDE7EC', barO: .1 },
  light: { fill: '#EFE9E5', line: '#231E22', lo: .35, ink: '#231E22', muted: '#5A5156', acc: '#9A4F28', priv: '#6B4A8F', ground: '#EDE6E2', card: '#FCFAF8', tile: '#E3DCD8', off: '#C4BAB4', bar: '#231E22', barO: .1 },
};
const tiles = {
  tabs: ['Tabs &amp; groups', 'Tabs and groups', '<rect x="3" y="9" width="20" height="16" rx="3"/><path d="M9 9V7a3 3 0 0 1 3-3h14a3 3 0 0 1 3 3v12a3 3 0 0 1-3 3h-3"/>'],
  private: ['Private tabs', 'Private tabs', '<path d="M3 16s5-9 13-9 13 9 13 9-5 9-13 9S3 16 3 16z"/><circle cx="16" cy="16" r="3.5"/><path d="M6 27L26 5"/>', true],
  addons: ['Add-ons', 'Add-ons', '<path d="M5 10H12a3.5 3.5 0 0 1 7 0H27V16a3.5 3.5 0 0 1 0 7V27H5Z"/>'],
  passwords: ['Passwords', 'Passwords', '<circle cx="10" cy="22" r="5"/><path d="M14 18L27 5M22 10l4 4M19 13l3 3"/>'],
  import: ['Firefox import', 'Firefox import', '<path d="M16 4v16M9 14l7 7 7-7M5 26h22"/>'],
  media: ['Media, PiP', 'Media and picture-in-picture', '<rect x="3" y="6" width="26" height="20" rx="4"/><path d="M13 12l6 4-6 4z"/>'],
  translate: ['Translation', 'Translation', '<circle cx="16" cy="16" r="12"/><path d="M4 16h24M16 4c4 3.5 4 20.5 0 24M16 4c-4 3.5-4 20.5 0 24"/>'],
  noaccount: ['No account', 'No account', '<path d="M16 3l11 4v8c0 7-5 11-11 14C10 26 5 22 5 15V7z"/><path d="M11 16l4 4 7-8"/>'],
};
for (const th of ['dark', 'light']) {
  const c = T[th];
  for (const [k, [label, alt, glyph, priv]] of Object.entries(tiles)) {
    writeFileSync(`${out}/tile-${k}-${th}.svg`, `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 164 64" width="164" height="64" role="img" aria-label="${alt}">
  <rect x=".5" y=".5" width="163" height="63" rx="14" fill="${c.fill}" stroke="${c.line}" stroke-opacity="${c.lo}"/>
  <g transform="translate(14 16)" fill="none" stroke="${priv ? c.priv : c.acc}" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${glyph}</g>
  <text x="54" y="37" font-family="${FONT}" font-size="14" font-weight="500" fill="${c.ink}">${label}</text>
</svg>
`);
  }
  const bar = (x, y, w, o = c.barO) => `<rect x="${x}" y="${y}" width="${w}" height="7" rx="3.5" fill="${c.bar}" fill-opacity="${o}"/>`;
  const phone = (name, label, inner) => writeFileSync(`${out}/phone-${name}-${th}.svg`, `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 180 372" width="180" height="372" role="img" aria-label="${label} screen: screenshot coming soon">
  <rect x=".75" y=".75" width="178.5" height="370.5" rx="28" fill="${c.ground}" stroke="${c.muted}" stroke-opacity=".85" stroke-width="1.5" stroke-dasharray="5 4"/>
  ${inner}
  <rect x="24" y="166" width="132" height="48" rx="14" fill="${c.tile}" stroke="${c.muted}" stroke-opacity=".85" stroke-dasharray="4 3"/>
  <g font-family="${FONT}" text-anchor="middle"><text x="90" y="186" font-size="13" font-weight="600" fill="${c.ink}">${label}</text><text x="90" y="203" font-size="12" fill="${c.muted}">Coming soon</text></g>
</svg>
`);
  phone('browse', 'Browse', `
  <rect x="8" y="8" width="164" height="296" rx="16" fill="${c.card}" stroke="${c.bar}" stroke-opacity=".2"/>
  <rect x="22" y="26" width="136" height="64" rx="10" fill="${c.bar}" fill-opacity=".07"/>
  ${bar(22,106,110)}${bar(22,122,136)}${bar(22,138,92)}${bar(22,236,128)}${bar(22,252,136)}${bar(22,268,70)}
  <rect x="8" y="314" width="164" height="42" rx="14" fill="${c.tile}"/>
  <circle cx="30" cy="335" r="8" fill="none" stroke="${c.acc}" stroke-width="1.8"/><circle cx="30" cy="335" r="3.6" fill="none" stroke="${c.ink}" stroke-opacity=".6" stroke-width="1.3"/>
  ${bar(48,331.5,80,.16)}`);
  phone('tabs', 'Tabs', `
  <rect x="18" y="26" width="68" height="108" rx="12" fill="${c.tile}"/><rect x="94" y="26" width="68" height="108" rx="12" fill="${c.tile}" stroke="${c.acc}" stroke-opacity=".8"/>
  <rect x="18" y="246" width="68" height="108" rx="12" fill="${c.tile}"/><rect x="94" y="246" width="68" height="108" rx="12" fill="${c.tile}"/>
  ${bar(26,36,40,.18)}${bar(102,36,36,.18)}${bar(26,256,32,.18)}${bar(102,256,44,.18)}`);
  phone('settings', 'Settings', `
  ${bar(20,30,70,.2)}
  ${[62,100,138,236,274,312].map((y, i) => `<rect x="16" y="${y}" width="148" height="30" rx="10" fill="${c.tile}"/>${bar(28,y+11,60+((y*7)%30),.16)}<rect x="132" y="${y+9}" width="24" height="12" rx="6" fill="${i % 2 ? c.off : c.acc}" fill-opacity="${i % 2 ? 1 : .6}"/>`).join('')}`);
}
// c.md references each file as <picture><source media="(prefers-color-scheme: dark)" srcset=NAME-dark.svg><img src=NAME-light.svg></picture>.
