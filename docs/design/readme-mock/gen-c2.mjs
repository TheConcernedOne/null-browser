// Direction C2 assets: two borderless feature columns and one 3-phone placeholder row, light + dark, into ./assets.
// Transparent backgrounds; one accent; all icons share one 24px box and a 1.5px stroke.
import { writeFileSync } from 'node:fs';
const FONT = '-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,Helvetica,Arial,sans-serif';
const T = {
  dark:  { ink: '#EDE7EC', muted: '#B8AFB6', icon: '#B8AFB6', acc: '#F4B48A', ground: '#1B191D', card: '#211E24', tile: '#38353A', off: '#55515A', bar: '#EDE7EC', bo: .17, blk: .12, edge: '#B8AFB6' },
  light: { ink: '#231E22', muted: '#5A5156', icon: '#5A5156', acc: '#9A4F28', ground: '#EDE6E2', card: '#FCFAF8', tile: '#D8D0CC', off: '#BDB2AC', bar: '#231E22', bo: .1, blk: .07, edge: '#5A5156' },
};
const G = { // 32-unit glyphs, drawn at scale .75 (24px)
  tabs: '<rect x="3" y="9" width="20" height="16" rx="3"/><path d="M9 9V7a3 3 0 0 1 3-3h14a3 3 0 0 1 3 3v12a3 3 0 0 1-3 3h-3"/>',
  private: '<path d="M3 16s5-9 13-9 13 9 13 9-5 9-13 9S3 16 3 16z"/><circle cx="16" cy="16" r="3.5"/><path d="M6 27L26 5"/>',
  addons: '<path d="M5 10H12a3.5 3.5 0 0 1 7 0H27V16a3.5 3.5 0 0 1 0 7V27H5Z"/>',
  passwords: '<circle cx="10" cy="22" r="5"/><path d="M14 18L27 5M22 10l4 4M19 13l3 3"/>',
  import: '<path d="M16 4v16M9 14l7 7 7-7M5 26h22"/>',
  media: '<rect x="3" y="6" width="26" height="20" rx="4"/><path d="M13 12l6 4-6 4z"/>',
  translate: '<circle cx="16" cy="16" r="12"/><path d="M4 16h24M16 4c4 3.5 4 20.5 0 24M16 4c-4 3.5-4 20.5 0 24"/>',
  noaccount: '<path d="M16 3l11 4v8c0 7-5 11-11 14C10 26 5 22 5 15V7z"/><path d="M11 16l4 4 7-8"/>',
};
const cols = [
  ['col1', [['tabs', 'Tabs and groups', 'Thumbnails, search, Undo'], ['private', 'Private tabs', 'In memory, optional passcode'], ['addons', 'Add-ons', 'Firefox add-ons, uBlock Origin'], ['passwords', 'Passwords', 'Encrypted on the device']]],
  ['col2', [['import', 'Import from Firefox', 'Bookmarks, history, logins'], ['media', 'Media', 'Background audio and PiP'], ['translate', 'Translation', 'On-device, per page'], ['noaccount', 'No account', 'No usage data']]],
];
const ROW = 56;
for (const th of Object.keys(T)) {
  const c = T[th];
  for (const [name, rows] of cols) {
    const alt = rows.map(([, t, d]) => `${t}: ${d}`).join('. ');
    writeFileSync(`assets/c2-${name}-${th}.svg`, `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 330 ${ROW * rows.length - 6}" width="330" height="${ROW * rows.length - 6}" role="img" aria-label="${alt}">
${rows.map(([g, t, d], i) => `  <g transform="translate(0 ${i * ROW})">
    <g transform="translate(0 14) scale(.75)" fill="none" stroke="${c.icon}" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${G[g]}</g>
    <text x="40" y="22" font-family="${FONT}" font-size="15" font-weight="600" fill="${c.ink}">${t}</text>
    <text x="40" y="39" font-family="${FONT}" font-size="13" fill="${c.muted}">${d}</text>
  </g>`).join('\n')}
</svg>
`);
  }
  const bar = (x, y, w, o = c.bo) => `<rect x="${x}" y="${y}" width="${w}" height="7" rx="3.5" fill="${c.bar}" fill-opacity="${o}"/>`;
  const phones = {
    browse: `<rect x="8" y="8" width="164" height="296" rx="16" fill="${c.card}" stroke="${c.bar}" stroke-opacity=".2"/>
      <rect x="22" y="26" width="136" height="64" rx="10" fill="${c.bar}" fill-opacity="${c.blk}"/>${bar(22,106,110)}${bar(22,122,136)}${bar(22,138,92)}<rect x="22" y="164" width="136" height="56" rx="10" fill="${c.bar}" fill-opacity="${c.blk}"/>${bar(22,236,128)}${bar(22,252,136)}${bar(22,268,70)}
      <rect x="8" y="314" width="164" height="42" rx="14" fill="${c.tile}"/><circle cx="30" cy="335" r="8" fill="none" stroke="${c.acc}" stroke-width="1.8"/><circle cx="30" cy="335" r="3.6" fill="none" stroke="${c.ink}" stroke-opacity=".6" stroke-width="1.3"/>${bar(48,331.5,80,.16)}`,
    tabs: `${[26, 110, 194, 278].map((y, r) => [18, 94].map((x, k) => `<rect x="${x}" y="${y}" width="68" height="72" rx="12" fill="${c.tile}"${r === 0 && k === 1 ? ` stroke="${c.acc}" stroke-opacity=".8"` : ''}/>${bar(x + 8, y + 10, 30 + ((x + y) % 14), .2)}`).join('')).join('')}`,
    settings: `${bar(20,30,70,.2)}${[62,100,138,176,214,252,290,328].map((y, i) => `<rect x="16" y="${y}" width="148" height="30" rx="10" fill="${c.tile}"/>${bar(28,y+11,60+((y*7)%30),.16)}<rect x="132" y="${y+9}" width="24" height="12" rx="6" fill="${i % 3 === 0 ? c.acc : c.off}" fill-opacity="${i % 3 === 0 ? .6 : 1}"/>`).join('')}`,
  };
  const S = 176 / 180, GAP = 36;
  writeFileSync(`assets/c2-phones-${th}.svg`, `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 600 364" width="600" height="364" role="img" aria-label="Three phone screens, screenshots coming soon: browsing, tab manager, settings">
${Object.values(phones).map((inner, i) => `  <g transform="translate(${i * (176 + GAP)} 0) scale(${S})">
    <rect x=".75" y=".75" width="178.5" height="370.5" rx="28" fill="${c.ground}" stroke="${c.edge}" stroke-opacity=".85" stroke-width="1.5" stroke-dasharray="5 4"/>
    ${inner}
  </g>`).join('\n')}
</svg>
`);
}
