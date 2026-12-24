// 레퍼런스(99 파트)와 가이드(00 파트) 노트 안의 자동 표를 노트 front matter와 레지스트리로 만든다.
// 노트에는 `<!-- 자동: 이름 -->` … `<!-- 자동 끝 -->` 사이만 덮어쓰고, 바깥의 글은 건드리지 않는다.
// 사용: node checks/references.mjs [--write]
import fs from 'node:fs';
import { pathToFileURL } from 'node:url';
import { REG, abs, listNotes, loadDoc, partFolder, plan, readYaml } from '../lib/repo.mjs';
import { unwrapWikilink } from '../lib/obsidian.mjs';

const REFERENCE_PART = '99';
const BLOCK = /<!-- 자동: ([\w-]+) -->\n[\s\S]*?<!-- 자동 끝 -->/g;
const LEVEL = {
  stable: '안정', beta: '🅱️ 베타', alpha: '🧪 Alpha', experimental: '🧪 실험적', preview: '🧪 미리보기',
  delicate: '⚠️ 조심해서', design: '✏️ 설계 중', deprecated: '⚰️ 폐기', removed: '⚰️ 사라짐',
};
const KIND = { docs: '문서', spec: '명세', keep: '설계 제안', api: 'API', repo: '저장소', blog: '블로그' };
const CONSONANTS = [...'ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ'];
const PLAIN_CONSONANT = { ㄲ: 'ㄱ', ㄸ: 'ㄷ', ㅃ: 'ㅂ', ㅆ: 'ㅅ', ㅉ: 'ㅈ' };

const korean = new Intl.Collator('ko', { numeric: true });
const escapeCell = (text) => String(text).replace(/(?<!\\)\|/g, '\\|').replace(/\n/g, ' ');
const table = (heads, rows) => [`| ${heads.join(' | ')} |`, `|${heads.map(() => '---').join('|')}|`, ...rows.map((row) => `| ${row.join(' | ')} |`)];
const groupBy = (items, keyOf) => {
  const groups = new Map();
  for (const item of items) {
    const key = keyOf(item);
    if (!groups.has(key)) groups.set(key, []);
    groups.get(key).push(item);
  }
  return groups;
};

function load() {
  const P = plan();
  const notes = listNotes().map(loadDoc).filter((note) => note.fm);
  const order = new Map(P.docs.map((doc, index) => [doc.file, index]));
  notes.sort((a, b) => order.get(a.name) - order.get(b.name));
  const written = new Map(notes.map((note) => [note.name, note]));
  const link = (file, text) => `[[${file}\\|${escapeCell(text)}]]`;
  const noteById = (id) => {
    const doc = P.byId.get(id);
    return doc ? link(doc.file, `${doc.id} ${doc.title}`) : id;
  };
  const shortById = (file) => link(file, P.byFile.get(file)?.id ?? file);
  return { P, notes, written, link, noteById, shortById, order };
}

/** 낱말의 첫 글자로 찾아보기 자리를 정한다: 한글은 초성, 로마자는 대문자, 나머지는 기호 */
function drawerOf(word) {
  const first = word.replace(/^[^0-9A-Za-z가-힣]+(?=[0-9A-Za-z가-힣])/, '')[0] ?? word[0];
  const syllable = first.charCodeAt(0) - 0xac00;
  if (syllable >= 0 && syllable < 11172) {
    const consonant = CONSONANTS[Math.floor(syllable / 588)];
    return { drawer: PLAIN_CONSONANT[consonant] ?? consonant, row: first };
  }
  if (/[A-Za-z]/.test(first)) {
    const letters = word.replace(/^[^A-Za-z]+/, '').slice(0, 2).toLowerCase().replace(/[^a-z]/g, '');
    return { drawer: first.toUpperCase(), row: letters };
  }
  return { drawer: '숫자와 기호', row: /[0-9]/.test(first) ? '0–9' : '기호' };
}

const drawerRank = (drawer) => (/[ㄱ-ㅎ]/.test(drawer) ? 0 : /[A-Z]/.test(drawer) ? 1 : 2);

function words({ notes, link }) {
  const entries = new Map();
  for (const note of notes) {
    for (const word of [note.fm.title, ...(note.fm.aliases ?? [])].map(String)) {
      const key = `${word.toLowerCase()}→${note.name}`;
      if (!entries.has(key)) entries.set(key, { word, file: note.name, ...drawerOf(word) });
    }
  }
  const drawers = [...groupBy(entries.values(), (entry) => entry.drawer)]
    .sort(([a], [b]) => drawerRank(a) - drawerRank(b) || korean.compare(a, b));
  const out = [];
  for (const [drawer, items] of drawers) {
    const rows = [...groupBy(items, (entry) => entry.row)].sort(([a], [b]) => korean.compare(a, b));
    out.push(`### ${drawer}`, '', ...table(['첫머리', '찾는 말'], rows.map(([row, list]) => [
      row,
      list.sort((a, b) => korean.compare(a.word, b.word)).map((entry) => link(entry.file, entry.word)).join(' · '),
    ])), '');
  }
  return out;
}

function scenes({ P, notes, noteById }) {
  const planned = readYaml(`${REG}/viz-plan.yml`).scenes;
  const notesOf = groupBy(notes.flatMap((note) => (note.fm.viz ?? []).map((scene) => ({ scene, id: note.fm.id }))), (entry) => entry.scene);
  const rows = planned
    .filter((scene) => notesOf.has(scene.id))
    .map((scene) => [scene.code, escapeCell(scene.title), notesOf.get(scene.id).map((entry) => noteById(entry.id)).join('<br>')]);
  return table(['장면', '무엇을 볼까', '노트'], rows);
}

function glossary({ P, noteById }) {
  const { groups } = readYaml(`${REG}/glossary.yml`);
  return groups.flatMap((group) => [
    `### ${group.title}`, '',
    ...table(['말', '영어', '한 줄 뜻', '노트'], [...group.terms]
      .sort((a, b) => korean.compare(a.term, b.term))
      .map((entry) => [`**${escapeCell(entry.term)}**`, escapeCell(entry.en), escapeCell(entry.def), noteById(entry.doc)])),
    '',
  ]);
}

function sources({ notes, shortById }) {
  const registry = readYaml(`${REG}/sources.yml`).sources;
  const { sites } = readYaml(`${REG}/source-sites.yml`);
  const quotedBy = groupBy(
    notes.flatMap((note) => [...new Set((note.fm.sources ?? []).map((source) => String(source).split('#')[0]))].map((key) => ({ key, file: note.name }))),
    (entry) => entry.key,
  );
  const used = Object.entries(registry).filter(([key]) => quotedBy.has(key)).map(([key, source]) => ({ key, ...source, site: key.split(':')[0] }));
  const bySite = groupBy(used, (source) => sites.find((site) => site.keys.includes(source.site))?.title ?? '그 밖의 도구와 라이브러리');
  const titles = [...sites.map((site) => site.title), '그 밖의 도구와 라이브러리'].filter((title) => bySite.has(title));
  return titles.flatMap((title) => [
    `### ${title}`, '',
    ...table(['자료', '종류', '읽은 날', '인용한 노트'], bySite.get(title)
      .sort((a, b) => a.key.localeCompare(b.key))
      .map((source) => [`[${escapeCell(source.key.replace(/^[^:]+:/, '') || source.key)}](${source.url})`, KIND[source.kind] ?? source.kind, source.checked, quotedBy.get(source.key).map((entry) => shortById(entry.file)).join(' ')])),
    '',
  ]);
}

const prerequisitesOf = (note) => (note?.fm.prereq ?? []).map(unwrapWikilink);

function reachableFrom(file, nextOf) {
  const seen = new Set();
  const visit = (current) => {
    for (const next of nextOf(current)) if (!seen.has(next)) { seen.add(next); visit(next); }
  };
  visit(file);
  return seen;
}

function roots({ notes, written, noteById }) {
  const followers = new Map();
  for (const note of notes) {
    for (const file of reachableFrom(note.name, (name) => prerequisitesOf(written.get(name)))) followers.set(file, (followers.get(file) ?? 0) + 1);
  }
  const top = [...followers].filter(([file]) => written.has(file)).sort((a, b) => b[1] - a[1]).slice(0, 15);
  return table(['노트', '이 노트에 기대는 노트'], top.map(([file, count]) => [noteById(written.get(file).fm.id), `${count}편`]));
}

function prerequisites({ P, notes, written, link, shortById, order }) {
  const opens = groupBy(notes.flatMap((note) => prerequisitesOf(note).map((file) => ({ file, opened: note.name }))), (entry) => entry.file);
  const inOrder = (files) => [...files].sort((a, b) => order.get(a) - order.get(b)).map(shortById).join(' ') || '—';
  const out = [];
  for (const part of P.parts) {
    const members = notes.filter((note) => note.fm.id.startsWith(`${part.nn}-`) && note.fm.type !== 'reference' && (prerequisitesOf(note).length || opens.has(note.name)));
    if (!members.length) continue;
    out.push(`### ${part.nn}. ${part.name.replace(/_/g, ' ')}`, '', ...table(['노트', '먼저 볼 것', '이어지는 노트'], members.map((note) => [
      link(note.name, `${note.fm.id} ${note.fm.title}`),
      inOrder(prerequisitesOf(note)),
      inOrder((opens.get(note.name) ?? []).map((entry) => entry.opened)),
    ])), '');
  }
  return out;
}

const stabilityTable = (section, heads, cellsOf) => ({ noteById }) => {
  const entries = readYaml(`${REG}/stability-matrix.yml`)[section];
  return table(heads, entries.map((entry) => cellsOf(entry, noteById(entry.doc)).map((cell) => cell || '—')));
};
const titled = (entry) => `${entry.title}${entry.note ? `<br>${entry.note}` : ''}`;

function versions() {
  const registry = readYaml(`${REG}/versions.yml`);
  const { shown } = registry;
  return table(['무엇', '버전', '어디에 쓰나요'], shown.map((entry) => [entry.title, `\`${registry[entry.key]}\``, escapeCell(entry.use)]));
}

/** 예제의 빌드 파일을 모두 이어 붙인 글 */
function buildFiles() {
  const isBuildFile = (name) => name.endsWith('.gradle.kts') || name === 'libs.versions.toml';
  const skipped = new Set(['build', 'node_modules', '.gradle', '.kotlin', 'src']);
  const read = (folder) => fs.readdirSync(folder, { withFileTypes: true }).flatMap((entry) => {
    const path = `${folder}/${entry.name}`;
    if (entry.isDirectory()) return skipped.has(entry.name) ? [] : read(path);
    return isBuildFile(entry.name) ? [fs.readFileSync(path, 'utf8')] : [];
  });
  return read(abs('_examples')).join('\n');
}

function versionsOf(coordinate, text) {
  const name = coordinate.replace(/\./g, '\\.');
  const direct = [...text.matchAll(new RegExp(`"${name}(?::|"\\)? version ")([0-9][^"]*)"`, 'g'))].map((match) => match[1]);
  const referred = [...text.matchAll(new RegExp(`"${name}", version\\.ref = "([^"]+)"`, 'g'))]
    .map((match) => text.match(new RegExp(`^${match[1]} = "([^"]+)"`, 'm'))?.[1]);
  return [...new Set([...direct, ...referred])].filter(Boolean).sort(korean.compare);
}

function others() {
  const text = buildFiles();
  return table(['무엇', '버전', '어디에 쓰나요'], readYaml(`${REG}/versions.yml`).others.map((entry) => {
    const found = versionsOf(entry.coordinate, text);
    if (!found.length) throw new Error(`versions.yml others의 ${entry.coordinate}를 예제 빌드 파일에서 찾지 못했습니다`);
    return [entry.title, found.map((version) => `\`${version}\``).join(', '), escapeCell(entry.use)];
  }));
}

const READING_MINUTES = /읽는 시간 약 (\d+)/;

/** ['01', '02', '03', '05']를 '01–03, 05'로 줄인다. 물결표는 둘이 모이면 취소선이 된다 */
function rangesOf(numbers) {
  const runs = [];
  for (const number of [...numbers].sort()) {
    const run = runs.at(-1);
    if (run && Number(number) === Number(run.at(-1)) + 1) run.push(number);
    else runs.push([number]);
  }
  return runs.map((run) => (run.length > 1 ? `${run[0]}–${run.at(-1)}` : run[0])).join(', ');
}

function levels({ notes }) {
  const partOf = (note) => note.fm.id.slice(0, 2);
  const mainLevelOf = (members) => [...groupBy(members, (note) => note.fm.level)].sort((a, b) => b[1].length - a[1].length || a[0] - b[0])[0][0];
  const taught = notes.filter((note) => !['00', REFERENCE_PART].includes(partOf(note)));
  const mainLevels = [...groupBy(taught, partOf)].map(([part, members]) => ({ part, level: mainLevelOf(members) }));
  return table(['회독 레벨', '노트', '읽는 시간', '이 레벨이 가장 많은 파트'], [1, 2, 3].map((level) => {
    const members = taught.filter((note) => note.fm.level === level);
    const minutes = members.reduce((sum, note) => sum + Number(note.text.match(READING_MINUTES)?.[1] ?? 0), 0);
    return [level, `${members.length}편`, `약 ${Math.round(minutes / 60)}시간`, rangesOf(mainLevels.filter((entry) => entry.level === level).map((entry) => entry.part))];
  }));
}

const BLOCKS = {
  levels, words, scenes, glossary, sources, roots, prerequisites, versions, others,
  'language-preview': stabilityTable('language_preview', ['기능', '단계', '이 단계가 된 판', '켜는 방법', '노트'], (e, note) => [titled(e), LEVEL[e.level], e.since, e.enable, note]),
  'language-stable': stabilityTable('language_stable', ['기능', '처음 들어온 판', '안정된 판', '노트'], (e, note) => [titled(e), e.preview, e.since, note]),
  'stdlib-stable': stabilityTable('stdlib_stable', ['API', '처음 들어온 판', '안정된 판', '노트'], (e, note) => [titled(e), e.preview, e.since, note]),
  components: stabilityTable('components', ['무엇', '단계', '이 단계가 된 판', '노트'], (e, note) => [titled(e), LEVEL[e.level], e.since, note]),
  libraries: stabilityTable('libraries', ['라이브러리', '단계', '이 단계가 된 판', '노트'], (e, note) => [titled(e), LEVEL[e.level], e.since, note]),
  markers: stabilityTable('markers', ['동의 표식', '붙어 있는 것', '노트'], (e, note) => [e.title, e.what, note]),
  coroutines: stabilityTable('coroutines', ['API', '단계', '동의 표식', '노트'], (e, note) => [titled(e), LEVEL[e.level], e.enable, note]),
  gone: stabilityTable('gone', ['무엇', '사라진 판', '대신 쓰는 것', '노트'], (e, note) => [e.title, e.since, e.instead, note]),
};

export function generate() {
  const errors = [];
  const files = new Map();
  const context = load();
  const folders = ['00', REFERENCE_PART].map((part) => `${partFolder(context.P.partByNN.get(part))}/`);
  for (const note of context.notes.filter((candidate) => folders.some((folder) => candidate.path.startsWith(folder)))) {
    const content = note.text.replace(BLOCK, (whole, name) => {
      if (!BLOCKS[name]) { errors.push(`${note.path} 모르는 자동 표 이름입니다: ${name}`); return whole; }
      return [`<!-- 자동: ${name} -->`, '', ...BLOCKS[name](context), '', '<!-- 자동 끝 -->'].join('\n').replace(/\n{3,}/g, '\n\n');
    });
    if (content !== note.text) files.set(note.path, content);
  }
  return { files, errors };
}

/** 용어 사전과 안정성 표가 가리키는 노트가 계획에 있는지, 용어 표준의 말이 사전에 다 있는지 */
function checkRegistries() {
  const errors = [];
  const P = plan();
  const { groups } = readYaml(`${REG}/glossary.yml`);
  const entries = groups.flatMap((group) => group.terms);
  const matrix = Object.values(readYaml(`${REG}/stability-matrix.yml`)).filter(Array.isArray).flat();
  const known = readYaml(`${REG}/sources.yml`).sources;
  for (const entry of [...entries, ...matrix]) if (!P.byId.has(entry.doc)) errors.push(`레지스트리의 "${entry.term ?? entry.title}"가 가리키는 노트 ${entry.doc}가 계획에 없습니다`);
  for (const entry of matrix) if (entry.src && !known[entry.src]) errors.push(`stability-matrix.yml "${entry.title}"의 출처 ${entry.src}가 sources.yml에 없습니다`);
  for (const [term, same] of groupBy(entries, (entry) => entry.term)) if (same.length > 1) errors.push(`glossary.yml에 "${term}"이 ${same.length}번 있습니다`);
  const english = new Map(entries.map((entry) => [entry.term, entry.en]));
  for (const standard of readYaml(`${REG}/terminology.yml`).terms) {
    if (!english.has(standard.term)) errors.push(`용어 표준의 "${standard.term}"이 glossary.yml에 없습니다`);
    else if (english.get(standard.term) !== standard.en) errors.push(`"${standard.term}"의 영어가 다릅니다: 용어 표준 ${standard.en}, 사전 ${english.get(standard.term)}`);
  }
  return errors;
}

export function run() {
  const { files, errors } = generate();
  for (const path of files.keys()) errors.push(`${path}의 자동 표가 최신이 아닙니다 — npm run references`);
  return { errors: [...errors, ...checkRegistries()], warnings: [] };
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const write = process.argv.includes('--write');
  const { files, errors } = generate();
  for (const error of errors) console.error(`오류  ${error}`);
  for (const [path, content] of files) {
    if (write) fs.writeFileSync(abs(path), content, 'utf8');
    console.log(`${write ? '기록' : '최신 아님'}: ${path}`);
  }
  console.log(`레퍼런스 표: ${files.size}개 ${write ? '갱신' : '최신이 아님'}`);
  process.exit(errors.length || (!write && files.size) ? 1 : 0);
}
