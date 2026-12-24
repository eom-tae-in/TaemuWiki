// 노트를 Obsidian 본문과 같은 너비(700px)로 그려서 PNG로 저장해요. 그림이 정말 읽히는지 눈으로 볼 때 써요.
//
//   npm i marked mermaid@11 pretendard     (이 파일을 복사해 둔 작업 폴더에서 한 번. mermaid 13은 여기서 오류가 났어요)
//   node note_preview.mjs 노트.md 나올폴더
//
// Obsidian과 똑같지는 않아요. 접힌 상자는 접힌 채로 보여주고, 수식은 글자 그대로 나와요.
import fs from 'fs'; import path from 'path'; import {createRequire} from 'module'; import {pathToFileURL} from 'url';
const here = createRequire(import.meta.url);
const {marked} = await import(pathToFileURL(here.resolve('marked')));
let chromium;
try { ({chromium} = here('playwright')); } catch { ({chromium} = createRequire('/opt/node22/lib/node_modules/')('playwright')); }

const [note, outDir = '.'] = process.argv.slice(2);
const SLICE = 1600, WIDTH = 700, SMALL = 12;
const pkg = name => path.join(process.cwd(), 'node_modules', name);
const skip = new Set(['.git', 'node_modules', '.obsidian', '.trash']);
function search(dir, name) {
  for (const e of fs.readdirSync(dir, {withFileTypes: true})) {
    if (e.isDirectory() ? skip.has(e.name) : e.name !== name) continue;
    const p = path.join(dir, e.name);
    if (!e.isDirectory()) return p;
    const hit = search(p, name); if (hit) return hit;
  }
}
function image(name) {
  const dir = path.dirname(path.resolve(note));
  for (const p of [path.join(dir, name), path.join(dir, 'assets', path.basename(name))]) if (fs.existsSync(p)) return p;
  let top = dir;
  while (top !== path.dirname(top)) { if (fs.existsSync(path.join(top, '.obsidian')) || fs.existsSync(path.join(top, '.git'))) return search(top, path.basename(name)); top = path.dirname(top); }
}
const graphs = [];
const picture = (name, w) => { const p = image(decodeURI(name)); return p ? `<img src="${pathToFileURL(p)}" data-name="${path.basename(p)}"${w ? ` width="${w}"` : ''}>` : `<p class="miss">그림 없음: ${name}</p>`; };
let text = fs.readFileSync(note, 'utf8').replace(/^---\n[\s\S]*?\n---\n/, '');
const kept = [];                                   // 코드 블록 안은 바꾸지 않아요
text = text.replace(/^(`{3,})(\w*)[^\n]*\n([\s\S]*?)^\1/gm, (m, _, lang, code) => {
  if (lang === 'mermaid') { graphs.push(code); return `<div class="mermaid" data-i="${graphs.length - 1}"></div>`; }
  kept.push(m); return `@@${kept.length - 1}@@`; });
text = text.replace(/!\[\[([^\]|]+)(?:\|(\d+))?[^\]]*\]\]/g, (m, n, w) => picture(n, w))
  .replace(/!\[[^\]]*\]\((?!http)([^)\s]+)[^)]*\)/g, (m, n) => picture(n))
  .replace(/\[\[([^\]|\\]*)(?:\\?\|([^\]]*))?\]\]/g, (m, a, b) => `<a>${b || a}</a>`)
  .replace(/^> \[!(\w+)\]([-+]?)[ ]*(.*)$/gm, (m, k, c, t) => `> <b>${c === '-' ? '▸ ' : ''}${t || k}</b>${c === '-' ? '<!--fold-->' : ''}\n>`)
  .replace(/@@(\d+)@@/g, (m, i) => kept[+i].replace(/^(`{3,}\w*)[^\n]*/, '$1'));
const body = marked.parse(text).replace(/<blockquote>[\s\S]*?<\/blockquote>/g, x => x.includes('<!--fold-->') ? `<blockquote>${x.match(/<b>.*?<\/b>/)[0]}</blockquote>` : x);
const html = `<!doctype html><meta charset="utf-8"><style>
@font-face{font-family:Pretendard;src:url(${pathToFileURL(pkg('pretendard'))}/dist/web/variable/woff2/PretendardVariable.woff2);font-weight:45 920}
body{font:16px/1.6 Pretendard;width:${WIDTH}px;margin:24px auto;color:#222}img,svg{max-width:100%}
table{border-collapse:collapse;font-size:15px}td,th{border:1px solid #ddd;padding:4px 10px}
pre{background:#f6f6f6;padding:12px;font-size:14px;overflow:hidden}code{background:#f3f3f3;font-family:monospace}
blockquote{background:#eef4ff;margin:14px 0;padding:8px 14px;border-left:4px solid #58f}a{color:#75c}
.mermaid{text-align:center;margin:14px 0}.miss{color:red;font-weight:700}</style><body>${body}</body>`;

fs.mkdirSync(outDir, {recursive: true});
const page = path.join(outDir, `_${path.basename(note, '.md')}_${process.pid}.html`); fs.writeFileSync(page, html);
// 그림을 <img>로 넣으면 그림 속 글꼴은 컴퓨터에 깔린 것을 써요. 여기서는 Pretendard로 보이게 글을 그대로 펼쳐요
const browser = await chromium.launch();
const tab = await browser.newPage({viewport: {width: WIDTH + 60, height: 1000}});
await tab.goto(pathToFileURL(path.resolve(page)).href);
const svgs = {};
for (const src of await tab.$$eval('img', x => x.map(i => i.src).filter(s => s.endsWith('.svg')))) svgs[src] = fs.readFileSync(new URL(src), 'utf8');
if (graphs.length) await tab.addScriptTag({path: pkg('mermaid') + '/dist/mermaid.min.js'});
const report = await tab.evaluate(async ({svgs, graphs}) => {
  await document.fonts.ready;
  for (const i of [...document.images]) if (svgs[i.src]) { const d = document.createElement('div'); d.innerHTML = svgs[i.src].replace(/<\?xml.*?\?>/, ''); d.dataset.name = i.dataset.name; i.replaceWith(d); }
  if (graphs.length) mermaid.initialize({startOnLoad: false, fontFamily: 'Pretendard'});
  for (const e of document.querySelectorAll('.mermaid')) { e.innerHTML = (await mermaid.render('g' + e.dataset.i, graphs[+e.dataset.i])).svg; e.dataset.name = `Mermaid ${+e.dataset.i + 1}번째`; }
  await new Promise(r => setTimeout(r, 300));
  return [...document.querySelectorAll('[data-name]')].map(d => { const s = d.querySelector('svg'); if (!s) return null;
    const k = s.getBoundingClientRect().width / (s.viewBox.baseVal.width || s.getBoundingClientRect().width);
    const t = [...s.querySelectorAll('text, foreignObject span, foreignObject p')].filter(x => x.textContent.trim()).map(x => parseFloat(getComputedStyle(x).fontSize) * k);
    return {name: d.dataset.name, small: t.length ? Math.min(...t) : 99, y: Math.round(d.getBoundingClientRect().top + scrollY)}; }).filter(Boolean);
}, {svgs, graphs});
const height = await tab.evaluate(() => document.body.scrollHeight + 48);
let last = 0, gap = 0; for (const r of report) { gap = Math.max(gap, r.y - last); last = r.y; } gap = Math.max(gap, height - last);
console.log(`${path.basename(note)}: 길이 ${(height / 1000).toFixed(1)}화면, 그림 ${report.length}개, 그림과 그림 사이 최대 ${(gap / 1000).toFixed(1)}화면 (한 화면 = 1,000px)`);
for (const r of report) console.log(`  ${r.small < SMALL ? '작음' : '좋음'} ${r.small.toFixed(1)}px  ${r.name}`);
await tab.setViewportSize({width: WIDTH + 60, height});
const base = path.basename(note, '.md');
for (let y = 0, i = 1; y < height; y += SLICE, i++) await tab.screenshot({path: path.join(outDir, `${base}_${String(i).padStart(2, '0')}.png`), clip: {x: 0, y, width: WIDTH + 60, height: Math.min(SLICE, height - y)}});
await browser.close(); fs.unlinkSync(page);
console.log(`  화면 ${Math.ceil(height / SLICE)}장을 ${outDir}에 저장했어요. 열어서 직접 보세요`);
