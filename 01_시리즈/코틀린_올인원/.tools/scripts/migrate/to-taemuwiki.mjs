// TaemuWiki 이전(ADR-0007)용 일회성 변환: 설계 단계 계획(plan-design.yml, 영문 경로)을
// NN-MM 번호와 한국어 파일 이름을 쓰는 계획 레지스트리(plan.yml)로 바꾼다.
// 사용: node migrate/to-taemuwiki.mjs <titles.yml>
// - 파트 번호: _설계문서/레지스트리/parts.yml
// - 장 개요(index.md, type: chapter)는 자동 생성되는 파트 지도(NN-00)가 맡으므로 항목을 만들지 않는다
// - 99-review.md는 NN-99_<파트>_복습
import fs from 'node:fs';
import yaml from 'js-yaml';
import { abs, REG } from '../lib/repo.mjs';

const titles = yaml.load(fs.readFileSync(process.argv[2], 'utf8'));
const design = yaml.load(fs.readFileSync(abs(`${REG}/plan-design.yml`), 'utf8'), { schema: yaml.JSON_SCHEMA }).docs;
const parts = yaml.load(fs.readFileSync(abs(`${REG}/parts.yml`), 'utf8'), { schema: yaml.JSON_SCHEMA });

const GROUPS = {
  'tracks/server/01-foundations': '서버 기초', 'tracks/server/02-ktor': 'Ktor', 'tracks/server/03-spring': '스프링과 코틀린',
  'tracks/server/04-data-access': '데이터 접근', 'tracks/server/05-other-frameworks': '그 밖의 프레임워크', 'tracks/server/06-production': '운영',
  'tracks/android/01-foundations': '안드로이드 기초', 'tracks/android/02-coroutines': '안드로이드와 코루틴', 'tracks/android/03-compose': 'Jetpack Compose',
  'tracks/android/04-architecture': '아키텍처', 'tracks/android/05-build-and-tools': '빌드와 도구',
  'cases/concurrency': '동시성 사례', 'cases/interop': '상호운용 사례', 'cases/performance': '성능 사례', 'cases/compat': '호환성 사례',
  'cases/build': '빌드 사례', 'cases/serialization': '직렬화 사례', 'cases/platform': '플랫폼 사례', 'cases/language': '언어 사례',
};
const FORBIDDEN = /[#^\[\]|\\/:*?"<>]/;

const partOf = (p) => {
  const rel = p.replace(/^docs\//, '');
  let best = null;
  for (const pt of parts) for (const f of pt.from) if (rel === f || rel.startsWith(f + '/')) if (!best || f.length > best.f.length) best = { pt, f };
  return best;
};
const sortKey = (p) => p.split('/').map((s) => (s === 'index.md' ? '0' : '1') + s).join('/');

const byPart = new Map();
for (const d of design) {
  const r = partOf(d.path);
  if (!r) throw new Error(`파트를 찾을 수 없음: ${d.path}`);
  if (!byPart.has(r.pt.nn)) byPart.set(r.pt.nn, []);
  byPart.get(r.pt.nn).push({ d, root: r.f });
}

const docs = [];
const names = new Set();
const errors = [];
for (const pt of parts) {
  const list = (byPart.get(pt.nn) ?? []).sort((a, b) => sortKey(a.d.path).localeCompare(sortKey(b.d.path)));
  let mm = 0;
  for (const { d } of list) {
    if (d.type === 'chapter') continue;
    let id;
    let title;
    if (d.path.endsWith('99-review.md')) {
      id = `${pt.nn}-99`;
      title = `${pt.name.replace(/_/g, ' ')} 복습`;
    } else {
      mm += 1;
      id = `${pt.nn}-${String(mm).padStart(2, '0')}`;
      title = titles[d.id];
    }
    if (!title) { errors.push(`제목 없음: ${d.id}`); continue; }
    if (FORBIDDEN.test(title)) errors.push(`쓸 수 없는 문자: ${d.id} "${title}"`);
    const file = `${id}_${title.trim().replace(/\s+/g, '_').replace(/_\(/g, '(')}`;
    if (names.has(file)) errors.push(`파일 이름 중복: ${file}`);
    names.add(file);
    const rel = d.path.replace(/^docs\//, '');
    const groupKey = Object.keys(GROUPS).find((g) => rel.startsWith(g + '/'));
    const { id: key, path: _p, ...rest } = d;
    docs.push({ id, file, title, key, ...(groupKey ? { group: GROUPS[groupKey] } : {}), ...rest });
  }
  if (mm > 98) errors.push(`파트 ${pt.nn}의 노트가 98개를 넘습니다`);
}
if (errors.length) { console.error(errors.join('\n')); process.exit(1); }

const header = `# 계획 레지스트리 — 앞으로 만들 모든 노트의 목록 (원본)
# - 노트 파일이 아직 없으면 "계획됨" 상태입니다. 파일이 생기면 그 노트의 front matter가 상태의 원본이 됩니다.
# - id는 NN-MM(파트-순서), file은 확장자를 뺀 파일 이름(위키 전체에서 하나뿐), key는 설계 단계의 영구 키입니다.
# - 파트 이름·순서는 parts.yml, 설계 단계 원본(영문 경로)은 plan-design.yml에 있습니다.
# - 번호를 바꾸지 말고, 사이에 끼워 넣을 때는 NN-MMa처럼 알파벳을 붙입니다.
# 생성: .tools/scripts/migrate/to-taemuwiki.mjs (2026-11-05, ADR-0007)
`;
const out = { version: 2, site: { pages_url: 'https://eom-tae-in.github.io/TaemuWiki/kotlin' }, docs };
fs.writeFileSync(abs(`${REG}/plan.yml`), header + yaml.dump(out, { lineWidth: 200, quotingType: '"' }), 'utf8');
console.log(`plan.yml: ${docs.length}개 항목`);
