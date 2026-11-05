// 장면 빌더 공통 도구. 장면의 코드와 데이터는 손으로 옮겨 적지 않고 원본 파일에서 읽는다.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import yaml from 'js-yaml';
import type { CodeBlock, Highlight, HighlightKind } from '../engine/types.ts';

// ROOT = 시리즈 폴더(01_시리즈/코틀린_올인원). 장면 코드는 _examples/, 장면 정의는 .tools/viz/scenes/에 있다.
export const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../../..');
export const read = (p: string) => fs.readFileSync(path.join(ROOT, p), 'utf8').replace(/\r\n/g, '\n');
export const readJson = <T>(p: string): T => JSON.parse(read(p)) as T;
export const readSceneYml = (id: string) => yaml.load(read(`.tools/viz/scenes/${id}/scene.yml`), { schema: yaml.JSON_SCHEMA }) as Record<string, any>;

/** 원본 파일의 // region 영역을 실제 줄 번호와 함께 읽는다. */
export function codeBlock(file: string, region: string): CodeBlock {
  const all = read(file).split('\n');
  const start = all.findIndex((l) => l.trim() === `// region ${region}`);
  if (start < 0) throw new Error(`영역이 없습니다: ${file}#${region}`);
  const end = all.findIndex((l, i) => i > start && l.trim() === '// endregion');
  if (end < 0) throw new Error(`영역이 닫히지 않았습니다: ${file}#${region}`);
  let first = start + 1;
  let last = end - 1;
  while (first <= last && !all[first].trim()) first++;
  while (last >= first && !all[last].trim()) last--;
  return { file, region, startLine: first + 1, lines: all.slice(first, last + 1) };
}

/** 코드 조각 안에서 needle을 포함하는 n번째 줄의 파일 줄 번호. 없으면 빌드를 실패시킨다. */
export function lineOf(block: CodeBlock, needle: string, nth = 1): number {
  let seen = 0;
  for (let i = 0; i < block.lines.length; i++) {
    if (block.lines[i].includes(needle) && ++seen === nth) return block.startLine + i;
  }
  throw new Error(`"${needle}"(${nth}번째)를 ${block.file}#${block.region}에서 찾지 못했습니다`);
}

export const hl = (block: CodeBlock, needle: string, kind: HighlightKind = 'active', nth = 1): Highlight => ({
  file: block.file,
  line: lineOf(block, needle, nth),
  kind,
});

export interface CompileDiagnostic { file: string; line: number; name: string; message: string }
export function compileDiagnostics(): { compiler: string; diagnostics: CompileDiagnostic[] } {
  return readJson('_examples/golden/compile-errors.json');
}

/** 컴파일 실패 기대 파일의 특정 줄에 기록된 실제 진단을 찾는다. */
export function diagnosticAt(file: string, line: number) {
  const report = compileDiagnostics();
  const d = report.diagnostics.find((x) => x.file === file && x.line === line);
  if (!d) throw new Error(`${file}:${line}에 기록된 진단이 없습니다 — .tools/scripts/offline/verify-jvm.sh --write 또는 Gradle 보고서를 다시 만드세요`);
  return { name: d.name, message: d.message, compiler: report.compiler };
}
