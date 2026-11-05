// 일회성 이행 스크립트: 설계 문서 02(상세 목차)를 읽어 meta/plan.yml(계획 레지스트리)을 만든다.
// 이행 이후에는 meta/plan.yml이 원본이며, 이 스크립트는 기록용으로 남긴다. (ADR-0003)
//
// 사용: node tools/migrate/design-to-plan.mjs [--force]

import fs from 'node:fs';
import path from 'node:path';
import yaml from 'js-yaml';

const ROOT = path.resolve(path.dirname(new URL(import.meta.url).pathname), '../..');
const designPath = path.join(ROOT, 'meta/design/02-detailed-toc.md');
const codesPath = path.join(ROOT, 'meta/chapter-codes.yml');
const outPath = path.join(ROOT, 'meta/plan.yml');

if (fs.existsSync(outPath) && !process.argv.includes('--force')) {
  console.error('meta/plan.yml이 이미 있습니다. 덮어쓰려면 --force');
  process.exit(1);
}

const codes = yaml.load(fs.readFileSync(codesPath, 'utf8')).areas;
const text = fs.readFileSync(designPath, 'utf8');

const PILOT = new Set([
  'core.null-safety.smart-casts',
  'core.functions.closures',
  'core.functions.deep-lambda-compilation',
  'conc.internals.state-machine',
]);

const entries = [];
let area = null; // e.g. "30-core" | "tracks" | "cases" | "reference" | "roadmaps"
let chapter = null; // e.g. "03-null-safety" | "tracks/server"

const stripNum = (s) => s.replace(/^\d\d-/, '');

function idFor(relPath) {
  // relPath: path under docs/ (e.g. "30-core/03-null-safety/40-smart-casts.md")
  const parts = relPath.split('/');
  const file = parts.at(-1);
  const slug = stripNum(file.replace(/\.md$/, ''));
  if (relPath === 'index.md') return 'home';
  if (parts[0] === 'tracks') {
    const key = `tracks/${parts[1]}`;
    const a = codes[key];
    if (!a) throw new Error(`unknown track ${key}`);
    if (parts.length === 3) return file === 'index.md' ? a.code : `${a.code}.${slug}`;
    const ch = a.chapters[parts[2]];
    if (!ch) throw new Error(`unknown track chapter ${relPath}`);
    return file === 'index.md' ? `${a.code}.${ch}` : `${a.code}.${ch}.${slug}`;
  }
  if (parts[0] === 'cases') {
    if (parts.length === 2) return file === 'index.md' ? 'case' : `case.${slug}`;
    return `case.${parts[1]}.${slug}`;
  }
  if (parts[0] === 'reference') return file === 'index.md' ? 'ref' : `ref.${slug}`;
  if (parts[0] === 'roadmaps') return file === 'index.md' ? 'roadmap' : `roadmap.${slug}`;
  const a = codes[parts[0]];
  if (!a) throw new Error(`unknown area ${relPath}`);
  const ch = a.chapters[parts[1]];
  if (!ch) throw new Error(`unknown chapter ${relPath}`);
  return file === 'index.md' ? `${a.code}.${ch}` : `${a.code}.${ch}.${slug}`;
}

function sectionNumber(file) {
  const m = file.match(/^(\d\d)-/);
  return m ? Number(m[1]) : null;
}

function typeFor(relPath, desc) {
  const file = relPath.split('/').at(-1);
  const n = sectionNumber(file);
  if (file === 'index.md') return relPath.startsWith('roadmaps/') ? 'roadmap' : 'chapter';
  if (file === '99-review.md') return 'review';
  if (n !== null && n >= 90 && n <= 98) return 'deep-dive';
  if (relPath.startsWith('cases/')) return 'case';
  if (relPath.startsWith('reference/')) return 'reference';
  if (relPath.startsWith('roadmaps/')) return 'roadmap';
  if (/(design|decisions|pitfalls|anti-patterns|-vs-|when-to|choosing)/.test(file)) return 'practice';
  return 'concept';
}

function phaseFor(id, relPath, type) {
  if (PILOT.has(id)) return 1;
  const [a, ch] = relPath.split('/');
  const n = sectionNumber(relPath.split('/').at(-1));
  const deep = type === 'deep-dive';
  if (relPath === 'index.md') return 0;
  if (a === '10-foundations') return ch?.startsWith('04') ? 3 : ch?.startsWith('06') ? 5 : 2;
  if (a === '20-intro') return 2;
  if (a === '30-core') {
    const c = Number(ch.slice(0, 2));
    if (c >= 13 || deep) return 4;
    return 2;
  }
  if (a === '40-concurrency') return 3;
  if (a === '50-libraries') return 5;
  if (a === '60-platforms') {
    if (ch.startsWith('01')) return 3;
    if (ch.startsWith('02')) return n !== null && n >= 70 && n <= 98 ? 4 : relPath.endsWith('99-review.md') ? 4 : 3;
    return 7;
  }
  if (a === '70-multiplatform') return 7;
  if (a === '80-tooling') {
    if (ch.startsWith('02')) return 4;
    if (ch.startsWith('01') && [20, 30, 40].includes(n)) return 3;
    if (ch.startsWith('04') && [10, 20].includes(n)) return 2;
    return 5;
  }
  if (a === '90-engineering') {
    if (ch.startsWith('04')) return 4;
    if (ch.startsWith('05')) return 6;
    if (ch.startsWith('01') && [60, 70].includes(n)) return 6;
    return 8;
  }
  if (a === 'tracks') {
    if (ch === 'server' || ch === 'android') return 6;
    if (ch === 'compose-multiplatform') return 7;
    return 9;
  }
  if (a === 'cases') return ch === 'concurrency' ? 3 : 9;
  if (a === 'reference') return relPath.endsWith('java-to-kotlin-cheatsheet.md') ? 3 : 9;
  if (a === 'roadmaps') {
    const m = { 'r1-beginner.md': 2, 'r2-java-to-kotlin.md': 3, 'r3-core-deep.md': 4, 'r4-coroutines.md': 3, 'r5-jvm-backend.md': 6, 'r6-android-compose.md': 6, 'r7-multiplatform.md': 7, 'r8-library-compiler.md': 8 };
    return m[relPath.split('/')[1]] ?? 9;
  }
  return 9;
}

function push(relPath, desc) {
  const id = idFor(relPath);
  const type = typeFor(relPath, desc);
  const vizCodes = [...desc.matchAll(/★(V\d\d)/g)].map((m) => m[1]);
  const platforms = [...desc.matchAll(/\[(JVM|JS|Wasm|Native)\]/g)].map((m) => m[1].toLowerCase());
  const entry = {
    id,
    path: `docs/${relPath}`,
    type,
    phase: phaseFor(id, relPath, type),
    summary: desc
      .replace(/\s*◆/g, '')
      .replace(/\s*★V\d\d/g, '')
      .replace(/^—\s*/, '')
      .trim() || undefined,
  };
  if (/◆/.test(desc)) entry.canonical = true;
  if (vizCodes.length) entry.viz = vizCodes;
  if (/\(상태/.test(desc)) entry.status_sensitive = true;
  if (platforms.length) entry.platforms = [...new Set(platforms)];
  if (type === 'deep-dive' || /\[L3\]/.test(desc)) entry.level = 'L3';
  if (entries.some((e) => e.id === id)) throw new Error(`duplicate id ${id} (${relPath})`);
  entries.push(entry);
}

const chapterIndexSeen = new Set();
function ensureChapterIndex(dir) {
  if (chapterIndexSeen.has(dir)) return;
  chapterIndexSeen.add(dir);
  push(`${dir}/index.md`, '장 개요');
}

for (const raw of text.split('\n')) {
  const line = raw.replace(/\r$/, '');
  let m;
  if ((m = line.match(/^## docs\/([a-z0-9-]+)/))) {
    area = m[1];
    chapter = null;
    continue;
  }
  if (line.startsWith('## ')) {
    area = null;
    chapter = null;
    continue;
  }
  if ((m = line.match(/^### ([a-z0-9/-]+?)\/?(\s|$)/))) {
    chapter = m[1].replace(/\/$/, '');
    if (area && area !== 'tracks' && /^\d\d-/.test(chapter)) {
      ensureChapterIndex(`${area}/${chapter}`);
    }
    continue;
  }
  if (!area) continue;
  // 표 형식(docs/ 최상위)은 무시, 목록 항목만
  m = line.match(/^(\s*)- `([^`]+\.md)`\s*(.*)$/);
  if (!m) continue;
  const [, indent, file, rest] = m;
  const desc = rest.replace(/^—\s*/, '');
  if (area === 'roadmaps') { push(`roadmaps/${file}`, desc); continue; }
  if (area === 'reference') { push(`reference/${file}`, desc); continue; }
  if (area === 'cases') {
    if (indent.length > 0) push(`cases/${file}`, desc); // 사례 파일 예시
    else push(`cases/${file}`, desc); // index.md
    continue;
  }
  if (area === 'tracks') {
    const track = chapter; // tracks/server …
    if (!track || !track.startsWith('tracks/')) continue;
    const t = track.split('/')[1];
    if (file.includes('/')) {
      const dir = file.split('/')[0];
      if (!chapterIndexSeen.has(`tracks/${t}/${dir}`)) {
        chapterIndexSeen.add(`tracks/${t}/${dir}`);
        push(`tracks/${t}/${dir}/index.md`, '장 개요');
      }
      push(`tracks/${t}/${file}`, desc);
    } else {
      push(`tracks/${t}/${file}`, desc);
    }
    continue;
  }
  if (!chapter) continue;
  const rel = `${area}/${chapter}/${file}`;
  if (file === 'index.md') {
    // 15-language-previews처럼 index.md를 명시한 경우: 이미 만든 자동 항목의 요약만 갱신
    const id = idFor(rel);
    const e = entries.find((x) => x.id === id);
    if (e) e.summary = desc;
    continue;
  }
  push(rel, desc);
}

// docs/index.md (시작 페이지)
entries.unshift({ id: 'home', path: 'docs/index.md', type: 'guide', phase: 0, summary: '시작 페이지: 프로젝트 소개, 자가 진단(나는 어떤 경로?), 문서 유형 안내, 표시 읽는 법' });

// 장 복습·개요의 단계: 장 안 본문 절의 단계에 맞춘다
const byDir = new Map();
for (const e of entries) {
  const dir = path.posix.dirname(e.path);
  if (!byDir.has(dir)) byDir.set(dir, []);
  byDir.get(dir).push(e);
}
for (const [, list] of byDir) {
  const body = list.filter((e) => e.type === 'concept' || e.type === 'practice');
  if (!body.length) continue;
  const minP = Math.min(...body.map((e) => (e.phase === 1 ? 99 : e.phase)));
  const maxP = Math.max(...body.map((e) => (e.phase === 1 ? 0 : e.phase)));
  for (const e of list) {
    if (e.type === 'chapter') e.phase = minP === 99 ? e.phase : minP;
    if (e.type === 'review') e.phase = maxP || e.phase;
  }
}

const header = `# 계획 레지스트리 — 앞으로 만들 모든 문서의 목록 (원본)
# - 문서 파일이 아직 없으면 "계획됨(planned)" 상태로 간주합니다.
# - 문서 파일이 생기면 그 문서의 front matter가 상태(status)의 원본이 됩니다.
# - id는 영구 식별자, path는 현재 위치입니다. 경로를 옮기면 meta/redirects.yml에 기록합니다.
# - phase는 집필 단계(meta/design/05 §3-1), viz는 시각화 코드(viz/plan.yml).
# 최초 생성: tools/migrate/design-to-plan.mjs (설계 문서 02 기준, 2026-10-23)
`;

const doc = { version: 1, docs: entries };
fs.writeFileSync(outPath, header + yaml.dump(doc, { lineWidth: 160, noRefs: true }), 'utf8');

const counts = {};
for (const e of entries) counts[e.phase] = (counts[e.phase] ?? 0) + 1;
console.log(`plan.yml: ${entries.length}개 문서`, counts);
