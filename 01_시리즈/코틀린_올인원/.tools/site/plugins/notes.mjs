// 사이트가 읽는 노트 목록과 주소 규칙. 콘텐츠 설정(content.config.ts)과 remark 플러그인이 함께 쓴다.
//   00-00_코틀린_올인원_홈.md → /            NN-MM_제목.md → /NN-MM/
//   _실습/exercises/<이름>/실습_*.md → /practice/<이름>/   _실습/solutions/<이름>/해설_*.md → /solutions/<이름>/
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import yaml from 'js-yaml';

// 시리즈 폴더: _설계문서/레지스트리/plan.yml이 있는 가장 가까운 상위 폴더.
// (빌드 중에는 이 파일이 다른 위치로 번들되므로 import.meta.url 대신 작업 폴더에서 찾는다)
function findRoot() {
  for (const start of [process.cwd(), path.dirname(fileURLToPath(import.meta.url))]) {
    let dir = start;
    while (dir !== path.dirname(dir)) {
      if (fs.existsSync(path.join(dir, '_설계문서/레지스트리/plan.yml'))) return dir;
      dir = path.dirname(dir);
    }
  }
  throw new Error('시리즈 폴더(_설계문서/레지스트리/plan.yml)를 찾지 못했습니다');
}
export const ROOT = findRoot();
export const BASE = (process.env.SITE_BASE ?? '/TaemuWiki/kotlin').replace(/\/$/, '');
export const PATTERNS = ['00-00_*.md', '[0-9][0-9]_*/[0-9][0-9]-[0-9][0-9]*.md', '_실습/exercises/*/실습_*.md', '_실습/solutions/*/해설_*.md'];

/** 시리즈 폴더 기준 상대 경로 → 사이트 id(주소) */
export function idFor(rel) {
  const parts = rel.split('/');
  const name = parts.at(-1).replace(/\.md$/, '');
  if (parts[0] === '_실습') return `${parts[1] === 'exercises' ? 'practice' : 'solutions'}/${parts[2]}`;
  const m = name.match(/^(\d\d-\d\d[a-z]?)_/);
  if (!m) return null;
  return m[1] === '00-00' ? 'index' : m[1];
}

let cache = null;
export function notes() {
  if (cache) return cache;
  const files = [];
  const add = (rel) => { if (idFor(rel)) files.push(rel); };
  for (const e of fs.readdirSync(ROOT, { withFileTypes: true })) {
    if (e.isFile() && /^00-00_.*\.md$/.test(e.name)) add(e.name);
    if (e.isDirectory() && /^\d\d_/.test(e.name)) for (const f of fs.readdirSync(path.join(ROOT, e.name))) if (/^\d\d-\d\d.*\.md$/.test(f)) add(`${e.name}/${f}`);
  }
  for (const [kind, prefix] of [['exercises', '실습_'], ['solutions', '해설_']]) {
    const dir = path.join(ROOT, '_실습', kind);
    if (!fs.existsSync(dir)) continue;
    for (const d of fs.readdirSync(dir)) for (const f of fs.readdirSync(path.join(dir, d))) if (f.startsWith(prefix) && f.endsWith('.md')) add(`_실습/${kind}/${d}/${f}`);
  }
  const hrefByName = new Map(files.map((rel) => {
    const id = idFor(rel);
    return [path.basename(rel, '.md'), `${BASE}/${id === 'index' ? '' : id + '/'}`];
  }));
  const reg = (p) => yaml.load(fs.readFileSync(path.join(ROOT, '_설계문서/레지스트리', p), 'utf8'), { schema: yaml.JSON_SCHEMA });
  const plan = reg('plan.yml');
  const parts = reg('parts.yml');
  const planned = new Set(plan.docs.map((d) => d.file).concat(parts.filter((p) => p.nn !== '00').map((p) => `${p.nn}-00_${p.name}_지도`)));
  const vizByCode = new Map(reg('viz-plan.yml').scenes.map((s) => [s.code, s]));
  cache = { files, hrefByName, planned, vizByCode, plan, parts };
  return cache;
}
