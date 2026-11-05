// 홈(00-00_코틀린_올인원_홈.md)과 파트 지도(NN-00_파트이름_지도.md)를 계획 레지스트리와 노트 상태로 만든다.
// 지도는 노트가 하나라도 있는 파트만 만든다. 아직 노트가 없는 파트는 홈에 이름과 계획 수만 보인다.
// 사용: node checks/maps.mjs [--write]
import fs from 'node:fs';
import path from 'node:path';
import { pathToFileURL } from 'node:url';
import { abs, listNotes, loadDoc, plan, partFolder, partMapFile, NOTE_RE } from '../lib/repo.mjs';

export const name = '홈·파트 지도';
const HOME = '00-00_코틀린_올인원_홈.md';
const STATUS = { planned: '계획', draft: '초안', review: '검토 중', verified: '검증됨', outdated: '다시 확인' };
const TYPE = { concept: '개념', 'deep-dive': '심화', practice: '실습', guide: '가이드', case: '사례', reference: '레퍼런스', roadmap: '경로', review: '복습' };
const label = (s) => s.replace(/_/g, ' ');
const cell = (file, text) => `[[${file}\\|${text}]]`;
const bar = (done, total) => {
  const n = total ? Math.round((done / total) * 10) : 0;
  return `${'▰'.repeat(n)}${'▱'.repeat(10 - n)} ${done}/${total}`;
};

function state() {
  const P = plan();
  const written = new Map(listNotes().map(loadDoc).filter((d) => d.fm).map((d) => [d.name, d.fm]));
  const practice = new Map();
  const exDir = abs('_실습/exercises');
  if (fs.existsSync(exDir)) {
    for (const d of fs.readdirSync(exDir)) {
      const md = fs.readdirSync(path.join(exDir, d)).find((f) => f.startsWith('실습_') && f.endsWith('.md'));
      if (md) practice.set(d.slice(0, 2), md.replace(/\.md$/, ''));
    }
  }
  return { P, written, practice };
}

function partMap(part, { P, written, practice }) {
  const docs = P.docs.filter((d) => d.id.startsWith(part.nn + '-'));
  const idx = P.parts.indexOf(part);
  const withNotes = (p) => P.docs.some((d) => d.id.startsWith(p.nn + '-') && written.has(d.file));
  const prev = P.parts.slice(0, idx).reverse().find(withNotes);
  const next = P.parts.slice(idx + 1).find(withNotes);
  const out = [
    '---',
    `title: ${label(part.name)} 지도`,
    `aliases: [코틀린 ${label(part.name)}]`,
    'tags: [kotlin]',
    '---',
    '',
    `# ${part.nn}. ${label(part.name)} — 지도`,
    '',
    '> [!abstract] 이 파트에서 다루는 것',
    `> ${part.desc ? part.desc : '이 파트의 노트 목록이에요.'}`,
    `> 홈: [[${HOME.replace(/\.md$/, '')}|코틀린 올인원 홈]] · 진행: ${bar(docs.filter((d) => written.get(d.file)?.status === 'verified').length, docs.length)} (검증됨 기준)`,
    '',
    '> [!info] 자동 생성 노트',
    '> `npm run maps`가 계획 레지스트리와 노트 상태로 만들어요. 직접 고치지 않아요. 흐린 링크는 아직 쓰지 않은 노트예요.',
    '',
    '## 노트',
    '',
  ];
  let group = undefined;
  const table = () => out.push('| 번호 | 노트 | 유형 | 상태 | 요약 |', '|---|---|---|---|---|');
  if (!docs.some((d) => d.group)) table();
  for (const d of docs) {
    if (d.group !== group && d.group) {
      group = d.group;
      out.push('', `### ${group}`, '');
      table();
    }
    const fm = written.get(d.file);
    const st = STATUS[fm?.status ?? 'planned'];
    const summary = String(d.summary ?? '').replace(/\|/g, '\\|').replace(/\n/g, ' ');
    out.push(`| ${d.id} | ${cell(d.file, d.title)} | ${TYPE[d.type] ?? d.type} | ${st} | ${summary} |`);
  }
  if (practice.has(part.nn)) out.push('', '## 실습', '', `- [[${practice.get(part.nn)}]]`);
  out.push('', '---', '');
  const nav = [];
  if (prev) nav.push(`⬅️ [[${partMapFile(prev)}|${prev.nn}. ${label(prev.name)}]]`);
  if (next) nav.push(`➡️ [[${partMapFile(next)}|${next.nn}. ${label(next.name)}]]`);
  out.push(nav.length ? nav.join(' · ') : '', '');
  return out.join('\n');
}

function home({ P, written, practice }) {
  const counts = { planned: 0, draft: 0, review: 0, verified: 0, outdated: 0 };
  for (const d of P.docs) counts[written.get(d.file)?.status ?? 'planned']++;
  const out = [
    '---',
    'title: 코틀린 올인원',
    'aliases: [코틀린 올인원, Kotlin 올인원, 코틀린 올인원 홈]',
    'tags: [kotlin]',
    '---',
    '',
    '# 🟣 코틀린 올인원',
    '',
    '> [!abstract] 이 시리즈는',
    '> 코틀린 언어와 생태계를 **비전공자도 따라올 수 있게, 숙련자도 깊이 확인할 수 있게** 정리해요. 개념마다 왜 필요한지 → 어떻게 쓰는지 → 내부에서 어떻게 동작하는지 → 언제 무엇을 고르는지 순서로 설명하고, 본문의 코드·컴파일러 메시지·바이트코드·시각화는 실행 가능한 원본에서 가져와 자동으로 검증해요.',
    `> 처음이면 [[00-01_코틀린_올인원_시작하기|시작하기]]부터 읽어요. 시각화는 [웹 사이트](${P.site.pages_url}/)에서 단계별로 조작하며 볼 수 있어요.`,
    '',
    '> [!info] 자동 생성 노트',
    '> `npm run maps`가 계획 레지스트리와 노트 상태로 만들어요. 직접 고치지 않아요.',
    '',
    '## 진행 현황',
    '',
    `| 전체 | 계획 | 초안 | 검토 중 | 검증됨 | 다시 확인 |`,
    '|---|---|---|---|---|---|',
    `| ${P.docs.length} | ${counts.planned} | ${counts.draft} | ${counts.review} | ${counts.verified} | ${counts.outdated} |`,
    '',
    '## 📚 파트',
  ];
  let area = null;
  for (const part of P.parts) {
    const docs = P.docs.filter((d) => d.id.startsWith(part.nn + '-'));
    if (!docs.length) continue;
    if (part.area !== area) {
      area = part.area;
      out.push('', `### ${label(area)}`, '', '| 파트 | 노트 | 작성 |', '|---|---|---|');
    }
    const done = docs.filter((d) => written.has(d.file)).length;
    const name = `${part.nn}. ${label(part.name)}`;
    const hasMap = part.nn !== '00' && done > 0;
    const first = part.nn === '00' ? cell(docs[0].file, name) : hasMap ? cell(partMapFile(part), name) : name;
    out.push(`| ${first} | ${docs.length} | ${done ? bar(done, docs.length) : '—'} |`);
  }
  out.push('', '## 🛠️ 실습', '', '| 파트 | 실습 |', '|---|---|');
  for (const [nn, md] of [...practice].sort()) out.push(`| ${nn}. ${label(P.partByNN.get(nn)?.name ?? '')} | [[${md}]] |`);
  out.push(
    '',
    '## 🧭 규칙과 설계',
    '',
    '- [[코틀린_작성_규칙]] · [[코틀린_검증_기준]] · [[코틀린_집필_절차]] · [[코틀린_도구_사용법]]',
    '- [[코틀린_진행_현황]] · [[코틀린_변경_이력]] · 설계 문서: [[코틀린_설계_00_개요]]',
    '',
  );
  return out.join('\n');
}

export function generate() {
  const s = state();
  const files = new Map([[HOME, home(s)]]);
  for (const part of s.P.parts) {
    if (part.nn === '00') continue;
    const hasNotes = s.P.docs.some((d) => d.id.startsWith(part.nn + '-') && s.written.has(d.file));
    if (hasNotes) files.set(`${partFolder(part)}/${partMapFile(part)}.md`, partMap(part, s));
  }
  return files;
}

export function run() {
  const errors = [];
  for (const [p, content] of generate()) {
    const cur = fs.existsSync(abs(p)) ? fs.readFileSync(abs(p), 'utf8') : null;
    if (cur !== content) errors.push(`${p} 이(가) 최신이 아닙니다 — npm run maps`);
  }
  return { errors, warnings: [] };
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const write = process.argv.includes('--write');
  let n = 0;
  for (const [p, content] of generate()) {
    const cur = fs.existsSync(abs(p)) ? fs.readFileSync(abs(p), 'utf8') : null;
    if (cur === content) continue;
    n++;
    if (write) {
      fs.mkdirSync(path.dirname(abs(p)), { recursive: true });
      fs.writeFileSync(abs(p), content, 'utf8');
      console.log(`기록: ${p}`);
    } else console.log(`최신 아님: ${p}`);
  }
  console.log(write ? `홈·파트 지도: ${n}개 갱신` : `홈·파트 지도: 최신이 아닌 파일 ${n}개`);
  process.exit(!write && n ? 1 : 0);
}
