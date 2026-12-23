// TaemuWiki 이전(ADR-0007)용 일회성 변환: 노트 안의 설계 키 링크를 파일 이름 링크로 바꾼다.
//   [[@core.functions.closures|클로저]] → [[12-06_클로저|클로저]]
//   [[@exercise]] → 그 파트의 실습 노트 (예: [[실습_12_함수와_람다]])
// 장 개요 키(예: core.null-safety)는 파트 지도로 바꾼다. 시각화 장면·계획의 docs 키도 노트 id로 바꾼다.
// 사용: node migrate/resolve-keys.mjs <파일>...   |   node migrate/resolve-keys.mjs --viz
import fs from 'node:fs';
import path from 'node:path';
import yaml from 'js-yaml';
import { abs, plan, partMapFile, REG } from '../lib/repo.mjs';

const P = plan();
const design = yaml.load(fs.readFileSync(abs(`${REG}/plan-design.yml`), 'utf8'), { schema: yaml.JSON_SCHEMA }).docs;
const partOfPath = (p) => {
  const r = p.replace(/^docs\//, '');
  let best = null;
  for (const pt of P.parts) for (const f of pt.from) if (r === f || r.startsWith(f + '/')) if (!best || f.length > best.f.length) best = { pt, f };
  return best?.pt;
};
const chapterMap = new Map(design.filter((d) => d.type === 'chapter').map((d) => [d.id, partMapFile(partOfPath(d.path))]));
const fileOfKey = (key) => P.byKey.get(key)?.file ?? chapterMap.get(key) ?? null;
const idOfKey = (key) => P.byKey.get(key)?.id ?? null;

function practiceFor(nn) {
  const dir = abs('_실습/exercises');
  for (const d of fs.readdirSync(dir)) {
    if (!d.startsWith(nn + '-')) continue;
    const md = fs.readdirSync(path.join(dir, d)).find((f) => f.startsWith('실습_'));
    if (md) return md.replace(/\.md$/, '');
  }
  return null;
}

if (process.argv[2] === '--viz') {
  for (const dir of fs.readdirSync(abs('.tools/viz/scenes'), { withFileTypes: true })) {
    const f = abs(`.tools/viz/scenes/${dir.name}/scene.yml`);
    if (!dir.isDirectory() || !fs.existsSync(f)) continue;
    const text = fs.readFileSync(f, 'utf8').replace(/^docs: \[([^\]]*)\]/m, (_, list) => `docs: [${list.split(',').map((k) => k.trim()).map((k) => (idOfKey(k) ? `"${idOfKey(k)}"` : k)).join(', ')}]`);
    fs.writeFileSync(f, text, 'utf8');
  }
  const vp = abs(`${REG}/viz-plan.yml`);
  const text = fs.readFileSync(vp, 'utf8').replace(/^(\s+- )([a-z][\w.-]+)$/gm, (m, pre, key) => (idOfKey(key) ? `${pre}"${idOfKey(key)}"` : m));
  fs.writeFileSync(vp, text, 'utf8');
  console.log('시각화 docs 키를 노트 id로 바꿈');
  process.exit(0);
}

let unresolved = 0;
for (const f of process.argv.slice(2)) {
  let text = fs.readFileSync(f, 'utf8');
  const nn = path.basename(f).match(/^(\d\d)-/)?.[1] ?? path.basename(f).match(/_(\d\d)_/)?.[1];
  text = text.replace(/\[\[@exercise\]\]/g, () => {
    const p = nn && practiceFor(nn);
    if (!p) { unresolved++; console.error(`${f}: 실습 노트를 찾지 못함`); return '[[@exercise]]'; }
    return `[[${p}]]`;
  });
  text = text.replace(/\[\[@([a-z][\w.-]*)((?:\\?\|)[^\]]*)?\]\]/g, (m, key, alias) => {
    const file = fileOfKey(key);
    if (!file) { unresolved++; console.error(`${f}: 키를 찾지 못함 ${key}`); return m; }
    return `[[${file}${alias ?? ''}]]`;
  });
  fs.writeFileSync(f, text, 'utf8');
  console.log(`바꿈: ${path.basename(f)}`);
}
process.exit(unresolved ? 1 : 0);
