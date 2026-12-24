// 시리즈 공통 유틸: 경로, YAML, 노트 목록, Markdown 파싱, 계획 레지스트리
// 기준 폴더(ROOT)는 시리즈 폴더(01_시리즈/코틀린_올인원)이고, VAULT는 그 위의 위키 루트입니다.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import yaml from 'js-yaml';
import { unified } from 'unified';
import remarkParse from 'remark-parse';
import remarkGfm from 'remark-gfm';
import remarkFrontmatter from 'remark-frontmatter';

export const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../../..');
/** 위키 루트(.obsidian이 있는 폴더). 시리즈만 따로 꺼낸 경우에는 null */
export const VAULT = (() => {
  const v = path.resolve(ROOT, '../..');
  return fs.existsSync(path.join(v, '.obsidian')) ? v : null;
})();
export const REG = '_설계문서/레지스트리';
export const rel = (p) => path.relative(ROOT, p).split(path.sep).join('/');
export const abs = (p) => path.join(ROOT, p);

export const readYaml = (p) => yaml.load(fs.readFileSync(abs(p), 'utf8'), { schema: yaml.JSON_SCHEMA });

const processor = unified().use(remarkParse).use(remarkGfm).use(remarkFrontmatter, ['yaml']);
export const parseMarkdown = (text) => processor.parse(text);

/** 노트 파일 이름 규칙: NN-MM_제목.md (MM 뒤에 a~z 하나까지 허용) */
export const NOTE_RE = /^(\d\d)-(\d\d[a-z]?)_(.+)\.md$/;

/** 파트 폴더(NN_이름)와 00_가이드 안의 노트 목록. 홈·파트 지도(자동 생성)는 generated로 표시 */
export function listNotes({ includeGenerated = false } = {}) {
  const out = [];
  for (const e of fs.readdirSync(ROOT, { withFileTypes: true })) {
    if (e.isFile() && NOTE_RE.test(e.name) && includeGenerated) out.push(e.name);
    if (!e.isDirectory() || !/^\d\d_/.test(e.name)) continue;
    for (const f of fs.readdirSync(abs(e.name))) {
      const m = f.match(NOTE_RE);
      if (!m) continue;
      if (m[2] === '00' && !includeGenerated) continue;
      out.push(`${e.name}/${f}`);
    }
  }
  return out.sort();
}

/** 시리즈 안의 모든 .md 파일 (숨김 폴더·빌드 산출물 제외) — 이름 중복·링크 대상 확인용 */
export function listAllMarkdown(base = ROOT) {
  const out = [];
  const walk = (dir) => {
    for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
      if (e.name.startsWith('.') || e.name === 'node_modules' || e.name === 'build') continue;
      const p = path.join(dir, e.name);
      if (e.isDirectory()) walk(p);
      else if (e.name.endsWith('.md') || e.name.endsWith('.base')) out.push(p);
    }
  };
  walk(base);
  return out;
}

/** 노트를 읽어 front matter, mdast, 원문을 돌려준다 */
export function loadDoc(relPath) {
  const text = fs.readFileSync(abs(relPath), 'utf8');
  const tree = parseMarkdown(text);
  const fmNode = tree.children.find((n) => n.type === 'yaml');
  let fm = null;
  let fmError = null;
  if (fmNode) {
    try {
      fm = yaml.load(fmNode.value, { schema: yaml.JSON_SCHEMA });
    } catch (e) {
      fmError = e.message;
    }
  }
  return { path: relPath, name: path.basename(relPath, '.md'), text, tree, fm, fmError };
}

let planCache = null;
/** 계획 레지스트리: id(NN-MM) / file(파일 이름) / key(설계 단계 키) → 항목, 파트 목록 */
export function plan() {
  if (planCache) return planCache;
  const data = readYaml(`${REG}/plan.yml`);
  const parts = readYaml(`${REG}/parts.yml`);
  const byId = new Map();
  const byFile = new Map();
  const byKey = new Map();
  for (const d of data.docs) {
    byId.set(d.id, d);
    byFile.set(d.file, d);
    if (d.key) byKey.set(d.key, d);
  }
  const partByNN = new Map(parts.map((p) => [p.nn, p]));
  planCache = { docs: data.docs, byId, byFile, byKey, parts, partByNN, site: data.site ?? {} };
  return planCache;
}

/** 파트 폴더 이름과 지도 파일 이름 */
export const partFolder = (p) => `${p.nn}_${p.name}`;
export const partMapFile = (p) => (p.nn === '00' ? '00-00_코틀린_올인원_홈' : `${p.nn}-00_${p.name}_지도`);   // 00_가이드는 지도 대신 홈

/** mdast 순회 (부모 정보 포함) */
export function walk(node, fn, parents = []) {
  fn(node, parents);
  if (node.children) for (const c of node.children) walk(c, fn, [...parents, node]);
}

/** 코드 블록의 meta 문자열을 속성으로 파싱: `title="a b" snippet="x#y" fragment` */
export function parseMeta(meta) {
  const attrs = {};
  if (!meta) return attrs;
  const re = /([\w-]+)(?:="([^"]*)")?/g;
  let m;
  while ((m = re.exec(meta))) attrs[m[1]] = m[2] ?? true;
  return attrs;
}

const REGION_START = /^(?:\/\/|#|<!--) region (.+?)(?: -->)?$/;
const REGION_END = /^(?:\/\/|#|<!--) endregion(?: -->)?$/;

/** 원본 파일에서 영역(// region NAME … // endregion, toml·yaml은 # region, xml은 <!-- region NAME -->)을 꺼낸다. 영역이 없으면 파일 전체. 경로는 시리즈 폴더 기준 */
export function extractSnippet(spec) {
  const [file, region] = spec.split('#');
  const p = abs(file);
  if (!fs.existsSync(p)) return { error: `원본 파일이 없습니다: ${file}` };
  const lines = fs.readFileSync(p, 'utf8').replace(/\r\n/g, '\n').split('\n');
  let body;
  if (!region) {
    body = lines;
    while (body.length && body.at(-1) === '') body = body.slice(0, -1);
  } else {
    const start = lines.findIndex((l) => l.trim().match(REGION_START)?.[1] === region);
    if (start < 0) return { error: `영역이 없습니다: ${spec}` };
    body = [];
    let depth = 0;
    for (let i = start + 1; i < lines.length; i++) {
      const t = lines[i].trim();
      if (REGION_START.test(t)) { depth++; continue; }
      if (REGION_END.test(t)) {
        if (depth === 0) break;
        depth--;
        continue;
      }
      body.push(lines[i]);
    }
    while (body.length && body.at(-1).trim() === '') body.pop();
    while (body.length && body[0].trim() === '') body.shift();
  }
  const indent = Math.min(...body.filter((l) => l.trim()).map((l) => l.match(/^ */)[0].length));
  const dedented = body.map((l) => (l.trim() ? l.slice(Number.isFinite(indent) ? indent : 0) : ''));
  return { code: dedented.join('\n') };
}
