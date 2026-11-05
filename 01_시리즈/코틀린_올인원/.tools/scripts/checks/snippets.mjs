// 스니펫 동기화·검사 (ADR-0002). 경로는 시리즈 폴더 기준이고, 콜아웃(> ) 안의 코드 블록도 다룹니다.
// - snippet="파일#영역" 속성이 있는 코드 블록의 내용은 원본과 같아야 한다 (--write면 원본으로 채운다)
// - 4줄 이상 코틀린 코드 블록은 snippet 속성이 필수, fragment는 3줄 이하만 허용
import fs from 'node:fs';
import { pathToFileURL } from 'node:url';
import { abs, listNotes, loadDoc, parseMeta, extractSnippet, walk } from '../lib/repo.mjs';

export const name = '스니펫';

function fenceFor(code) {
  let n = 3;
  while (code.includes('`'.repeat(n))) n++;
  return '`'.repeat(n);
}

function rebuildBlock(indent, lang, meta, code) {
  const fence = fenceFor(code);
  // 콜아웃 안이면 줄마다 "> "를 붙인다. 빈 줄도 콜아웃이 끊기지 않도록 ">"를 남긴다
  const blank = indent.trimEnd();
  const body = code.split('\n').map((l) => (l ? indent + l : blank)).join('\n');
  return `${fence}${lang ?? ''}${meta ? ' ' + meta : ''}\n${body}${code ? '\n' : ''}${indent}${fence}`;
}

export function processDoc(docPath, { write = false } = {}) {
  const doc = loadDoc(docPath);
  const errors = [];
  const replacements = [];
  walk(doc.tree, (n) => {
    if (n.type !== 'code') return;
    const attrs = parseMeta(n.meta);
    const lines = n.value ? n.value.split('\n').length : 0;
    const where = `${docPath}:${n.position.start.line}`;
    if (attrs.snippet) {
      const r = extractSnippet(attrs.snippet);
      if (r.error) { errors.push(`${where} ${r.error}`); return; }
      if (r.code !== n.value) {
        if (write) {
          const start = n.position.start.offset;
          const end = n.position.end.offset;
          const lineStart = doc.text.lastIndexOf('\n', start - 1) + 1;
          const prefix = doc.text.slice(lineStart, start);
          const indent = /^[> \t]*$/.test(prefix) ? prefix : prefix.replace(/[^ ]/g, ' ');
          replacements.push({ start, end, text: rebuildBlock(indent, n.lang, n.meta, r.code) });
        } else {
          errors.push(`${where} 원본과 다릅니다 (${attrs.snippet}) — npm run snippets:sync`);
        }
      }
    } else if (n.lang === 'kotlin' || n.lang === 'kt') {
      if (!attrs.fragment) errors.push(`${where} 코틀린 코드 블록에는 snippet="…" 또는 fragment 속성이 필요합니다`);
      else if (lines > 3) errors.push(`${where} fragment는 3줄 이하만 허용합니다 (${lines}줄) — 예제 파일로 옮기고 snippet을 쓰세요`);
    }
  });
  if (write && replacements.length) {
    let text = doc.text;
    for (const r of replacements.sort((a, b) => b.start - a.start)) text = text.slice(0, r.start) + r.text + text.slice(r.end);
    fs.writeFileSync(abs(docPath), text, 'utf8');
  }
  return { errors, updated: replacements.length };
}

export function run() {
  const errors = [];
  for (const p of listNotes()) errors.push(...processDoc(p).errors);
  return { errors, warnings: [] };
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const write = process.argv.includes('--write');
  let total = 0;
  const errors = [];
  for (const p of listNotes()) {
    const r = processDoc(p, { write });
    total += r.updated;
    errors.push(...r.errors);
    if (r.updated) console.log(`채움: ${p} (${r.updated}개 블록)`);
  }
  for (const e of errors) console.error(`오류  ${e}`);
  console.log(write ? `스니펫 동기화: ${total}개 블록 갱신, 오류 ${errors.length}` : `스니펫 검사: 오류 ${errors.length}`);
  process.exit(errors.length ? 1 : 0);
}
