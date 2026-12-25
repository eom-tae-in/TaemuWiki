// 노트 검사 묶음: front matter 스키마, 번호·파일 이름·계획, 위키 링크, 선수 지식 그래프, 집(aliases) 중복,
// 콜아웃 근거, 시각화 콜아웃, 문체(해요체), 용어, 단정 표현, 위키 전체 파일 이름 중복
import fs from 'node:fs';
import path from 'node:path';
import Ajv from 'ajv';
import { toString } from 'mdast-util-to-string';
import { ROOT, VAULT, REG, abs, rel, listNotes, listAllMarkdown, loadDoc, plan, partFolder, partMapFile, readYaml, walk, NOTE_RE } from '../lib/repo.mjs';
import { parseCallout, findWikilinks, isFigure, openWikilinkTarget, unwrapWikilink } from '../lib/obsidian.mjs';

const ajv = new Ajv({ allErrors: true });
const validateFm = ajv.compile(JSON.parse(fs.readFileSync(abs(`${REG}/schemas/frontmatter.schema.json`), 'utf8')));

// "절대 경로"·"절대값"은 단정이 아니라 용어이므로 제외한다
const ABSOLUTE = /(항상|절대(?! ?(경로|값))|모든|반드시)/;
// 해요체 규칙: 문장 끝의 합니다체 (인용·코드 제외)
const FORMAL = /(합니다|습니다|입니다|됩니다|십시오|습니까|합니까)(?=[.!?)」"'”]|\s*$)/;

/** 콜아웃 제목의 이모지로 표시 종류를 알아본다 (코틀린_작성_규칙 §4) */
function calloutKind(co) {
  const t = co.title;
  if (co.type === 'viz') return 'viz';
  if (t.startsWith('📜')) return 'spec';
  if (t.startsWith('🖥️') || t.startsWith('🖥')) return 'platform';
  if (t.startsWith('⚙️') || t.startsWith('⚙')) return 'impl';
  if (/^(🧪|🅱️|🅱|⚰️|⚰)/.test(t) || (co.type === 'warning' && /^⚠️?\s*폐기/.test(t))) return 'status';
  if (t.startsWith('🕰')) return 'history';
  return 'other';
}

/** 위키 전체(있으면)와 시리즈의 .md 파일 이름 → 경로 목록 */
function markdownNames() {
  const names = new Map();
  const add = (p) => {
    const n = path.basename(p).replace(/\.(md|base)$/, '');
    if (!names.has(n)) names.set(n, []);
    names.get(n).push(p);
  };
  if (VAULT) listAllMarkdown(VAULT).forEach(add);
  else listAllMarkdown(ROOT).forEach(add);
  return names;
}

export function checkDocs() {
  const errors = [];
  const warnings = [];
  const P = plan();
  const sources = readYaml(`${REG}/sources.yml`).sources;
  const sourceUrls = Object.entries(sources).filter(([, s]) => /^https?:/.test(s.url)).map(([k, s]) => [k, s.url.replace(/\/$/, '')]);
  const terms = readYaml(`${REG}/terminology.yml`).terms;
  const vizPlan = readYaml(`${REG}/viz-plan.yml`).scenes;
  const vizByCode = new Map(vizPlan.map((s) => [s.code, s]));
  const names = markdownNames();
  const known = (target) => names.has(target) || P.byFile.has(target) || P.parts.some((p) => partMapFile(p) === target);
  const notes = listNotes().map(loadDoc);
  const homes = new Map();
  let plannedLinks = 0;
  const usedFigures = new Set();

  // 0. 위키 전체 파일 이름 중복 (이 시리즈 파일이 끼어 있는 것만)
  for (const [n, ps] of names) {
    if (ps.length > 1 && ps.some((p) => p.startsWith(ROOT + path.sep))) {
      errors.push(`파일 이름 "${n}"이 위키에 ${ps.length}개 있습니다: ${ps.map((p) => path.relative(VAULT ?? ROOT, p)).join(', ')}`);
    }
  }

  for (const d of notes) {
    const at = (line) => `${d.path}${line ? ':' + line : ''}`;
    const m = path.basename(d.path).match(NOTE_RE);
    // 1. front matter
    if (!d.fm) { errors.push(`${at()} front matter가 없거나 읽을 수 없습니다 ${d.fmError ?? ''}`); continue; }
    if (!validateFm(d.fm)) {
      for (const e of validateFm.errors) errors.push(`${at()} front matter ${e.instancePath || '/'} ${e.message}${e.params?.additionalProperty ? ` (${e.params.additionalProperty})` : ''}`);
    }
    // 2. 번호·파일 이름·파트·계획
    const id = `${m[1]}-${m[2]}`;
    if (d.fm.id !== id) errors.push(`${at()} id(${d.fm.id})가 파일 이름의 번호(${id})와 다릅니다`);
    const planned = P.byFile.get(d.name);
    if (!planned) errors.push(`${at()} 계획 레지스트리(plan.yml)에 없는 파일 이름입니다`);
    else {
      if (planned.id !== d.fm.id) errors.push(`${at()} 계획의 id(${planned.id})와 다릅니다`);
      if (planned.type !== d.fm.type) warnings.push(`${at()} type이 계획(${planned.type})과 다릅니다(${d.fm.type})`);
      if (planned.title !== d.fm.title) warnings.push(`${at()} title이 계획(${planned.title})과 다릅니다`);
    }
    const part = P.partByNN.get(m[1]);
    if (!part) errors.push(`${at()} parts.yml에 없는 파트 번호입니다: ${m[1]}`);
    else {
      if (path.dirname(d.path) !== partFolder(part)) errors.push(`${at()} 폴더가 ${partFolder(part)}/ 이어야 합니다`);
      if (d.fm.part !== `[[${partMapFile(part)}]]`) errors.push(`${at()} part는 "[[${partMapFile(part)}]]"이어야 합니다`);
    }
    // 3. 선수 지식·관련 노트
    for (const key of ['prereq', 'related']) {
      for (const v of d.fm[key] ?? []) {
        const t = unwrapWikilink(v);
        if (!t || !known(t)) errors.push(`${at()} ${key}의 ${v}는 계획에도 위키에도 없습니다`);
      }
    }
    // 4. 개념의 집(aliases)은 한 노트만
    for (const a of d.fm.aliases ?? []) {
      const k = String(a).toLowerCase();
      if (homes.has(k)) errors.push(`${at()} "${a}"의 집이 ${homes.get(k)}에도 있습니다 (aliases 중복)`);
      else homes.set(k, d.path);
    }
    // 5. 출처 키
    for (const s of d.fm.sources ?? []) {
      const key = String(s).split('#')[0];
      if (!sources[key]) errors.push(`${at()} 출처 키가 sources.yml에 없습니다: ${key}`);
    }
    // 6. 시각화 장면 id
    for (const v of d.fm.viz ?? []) if (!vizPlan.some((s) => s.id === v)) errors.push(`${at()} viz ${v}가 시각화 계획(viz-plan.yml)에 없습니다`);

    const calloutOf = new Map();
    const vizInBody = new Set();
    walk(d.tree, (n, parents) => {
      const line = n.position?.start.line;
      // 7. 콜아웃
      if (n.type === 'blockquote') {
        const co = parseCallout(n);
        if (!co) return;
        const kind = calloutKind(co);
        calloutOf.set(n, kind);
        const links = [];
        walk({ type: 'root', children: co.titleNodes.concat(co.bodyNodes) }, (x) => { if (x.type === 'link') links.push(x.url); });
        const registered = links.filter((u) => sourceUrls.some(([, s]) => u.replace(/\/$/, '').startsWith(s)));
        const repoPath = /`(_examples|\.tools|_실습)\/[^`]+`/.exec(co.title + ' ' + co.bodyNodes.map((b) => toString(b)).join(' ')) || co.titleNodes.some((x) => x.type === 'inlineCode' && /^(_examples|\.tools|_실습)\//.test(x.value));
        if (kind === 'spec' && !registered.length) errors.push(`${at(line)} 📜 명세 콜아웃에는 sources.yml에 등록된 공식 출처 링크가 필요합니다`);
        if (kind === 'platform') {
          if (!/(JVM|JS|Wasm|Native|Android|Apple|iOS)/i.test(co.title)) errors.push(`${at(line)} 🖥️ 플랫폼 콜아웃 제목에 플랫폼 이름이 필요합니다`);
          if (!registered.length) errors.push(`${at(line)} 🖥️ 플랫폼 콜아웃에는 등록된 출처 링크가 필요합니다`);
        }
        if (kind === 'impl') {
          if (!/Kotlin \d+\.\d+(\.\d+)?/.test(co.title)) errors.push(`${at(line)} ⚙️ 구현 세부 콜아웃 제목에 "Kotlin x.y.z" 버전이 필요합니다`);
          const codePaths = [];
          walk({ type: 'root', children: co.titleNodes }, (x) => { if (x.type === 'inlineCode') codePaths.push(x.value); });
          for (const p of codePaths.filter((p) => /^(_examples|\.tools|_실습)\//.test(p))) if (!fs.existsSync(abs(p))) errors.push(`${at(line)} 근거 경로가 없습니다: ${p}`);
          if (!registered.length && !repoPath) errors.push(`${at(line)} ⚙️ 구현 세부 콜아웃에는 근거(출처 링크나 저장소 경로)가 필요합니다`);
        }
        if (kind === 'status') {
          if (!/\d+\.\d+/.test(co.title)) errors.push(`${at(line)} 안정성 콜아웃 제목에 버전이 필요합니다`);
          if (!registered.length) errors.push(`${at(line)} 안정성 콜아웃에는 등록된 출처 링크가 필요합니다`);
        }
        if (kind === 'history' && !/\d+\.\d+/.test(co.title)) errors.push(`${at(line)} 🕰️ 버전별 변화 콜아웃 제목에 버전이 필요합니다`);
        if (kind === 'viz') {
          const code = co.title.match(/^(V\d\d)\b/)?.[1];
          const s = code && vizByCode.get(code);
          if (!s) errors.push(`${at(line)} [!viz] 제목은 "V숫자 · 제목"이고 시각화 계획에 있어야 합니다: ${co.title}`);
          else {
            vizInBody.add(s.id);
            if (!(d.fm.viz ?? []).includes(s.id)) errors.push(`${at(line)} ${code}(${s.id})가 front matter viz에 없습니다`);
          }
        }
      }
      // 8. 위키 링크·마크다운 링크
      if (n.type === 'text' && n.value.includes('[[') && !parents.some((p) => p.type === 'link')) {
        if (parents.some((p) => p.type === 'tableCell') && /\[\[[^\]|]*$/.test(n.value)) errors.push(`${at(line)} 표 안의 링크는 [[파일명\\|글자]]처럼 \\|로 씁니다: ${n.value}`);
        const open = openWikilinkTarget(n.value);
        const links = [...findWikilinks(n.value), ...(open ? [{ raw: `[[${open}|…]]`, target: open }] : [])];
        for (const w of links) {
          if (w.target.startsWith('@')) { errors.push(`${at(line)} 풀리지 않은 키 링크: ${w.raw}`); continue; }
          if (isFigure(w)) {
            const file = `${path.dirname(d.path)}/assets/${w.target}`;
            if (!fs.existsSync(abs(file))) errors.push(`${at(line)} 그림이 노트 옆 assets/에 없습니다: ${w.raw}`);
            else usedFigures.add(file);
            continue;
          }
          if (!names.has(w.target)) {
            if (known(w.target)) plannedLinks++;
            else errors.push(`${at(line)} 링크 대상이 위키에도 계획에도 없습니다: ${w.raw}`);
          }
        }
      }
      if (n.type === 'link' && !/^[a-z]+:/i.test(n.url) && !n.url.startsWith('#')) {
        if (/\.md(#|$)/.test(n.url)) errors.push(`${at(line)} 노트 사이 링크는 [[파일명]]으로 씁니다: ${n.url}`);
      }
    });
    for (const v of d.fm.viz ?? []) if (!vizInBody.has(v)) warnings.push(`${at()} front matter viz ${v}를 본문에 [!viz]로 넣지 않았습니다`);

    // 9. 문체·용어·단정 표현 (코드·인라인 코드 제외, 링크 글자는 포함)
    walk(d.tree, (n, parents) => {
      if (n.type !== 'text' || parents.some((p) => p.type === 'yaml')) return;
      const kinds = parents.filter((p) => calloutOf.has(p)).map((p) => calloutOf.get(p));
      const line = n.position?.start.line;
      for (const term of terms) for (const bad of term.avoid ?? []) if ((term.allow ?? []).reduce((text, allowed) => text.replaceAll(allowed, ''), n.value).includes(bad)) errors.push(`${at(line)} 금지 번역어 "${bad}" → "${term.term}"`);
      if (n.value.includes('**')) errors.push(`${at(line)} 굵은 글씨가 풀리지 않습니다. 닫는 **를 조사 뒤로 옮깁니다(예: **"값"이에요**): …${n.value.slice(0, 30)}`);
      const abs_ = n.value.match(ABSOLUTE);
      if (abs_ && !kinds.includes('spec')) warnings.push(`${at(line)} 단정 표현 "${abs_[1]}" — 📜 명세 콜아웃이나 근거가 붙은 문장에서만 씁니다`);
      for (const sentence of n.value.split(/(?<=[.!?])\s+|\n/)) {
        const f = sentence.trim().match(FORMAL);
        if (f) errors.push(`${at(line)} 해요체로 씁니다: "…${sentence.trim().slice(-20)}"`);
      }
    });
  }

  // 10. 아무 노트도 쓰지 않는 그림
  for (const p of P.parts) {
    const dir = `${partFolder(p)}/assets`;
    if (!fs.existsSync(abs(dir))) continue;
    for (const f of fs.readdirSync(abs(dir))) if (/\.(svg|png|webp)$/i.test(f) && !usedFigures.has(`${dir}/${f}`)) warnings.push(`${dir}/${f} 그림을 쓰는 노트가 없습니다`);
  }

  // 11. 선수 지식 순환 (작성된 노트 기준)
  const graph = new Map(notes.filter((d) => d.fm).map((d) => [d.name, (d.fm.prereq ?? []).map(unwrapWikilink)]));
  const state = new Map();
  const cycle = (id, stack) => {
    if (state.get(id) === 1) return [...stack, id];
    if (state.get(id) === 2) return null;
    state.set(id, 1);
    for (const p of graph.get(id) ?? []) {
      const c = cycle(p, [...stack, id]);
      if (c) return c;
    }
    state.set(id, 2);
    return null;
  };
  for (const id of graph.keys()) {
    const c = cycle(id, []);
    if (c) { errors.push(`선수 지식 순환: ${c.join(' → ')}`); break; }
  }

  return { errors, warnings, info: { notes: notes.length, plannedLinks, vault: VAULT ? 'yes' : 'no' } };
}
