// 장면 빌더 공통 도구. 장면의 코드와 데이터는 손으로 옮겨 적지 않고 원본 파일에서 읽는다.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import yaml from 'js-yaml';
import type { CodeBlock, Highlight, HighlightKind, LanesView, Scenario, Step } from '../engine/types.ts';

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
  if (!d) throw new Error(`${file}:${line}에 기록된 진단이 없습니다 — Gradle 작업 :verifier:writeCompileErrorReport로 보고서를 다시 만드세요`);
  return { name: d.name, message: d.message, compiler: report.compiler };
}

export interface LogEntry { text: string; line: number; thread: string }
export type Lane = LanesView['lanes'][number];

/** 로그 한 줄에 붙이는 설명. held는 그 순간 멈춰 있는 줄(코드 조각 안의 글자) */
export interface LogPlan { text: string; caption: string; lanes: Lane[]; held?: string; predict?: Step['predict'] }

/** 실제 실행에서 남긴 로그를 한 줄에 한 단계씩 보인다. 기록과 설명의 순서가 다르면 빌드를 실패시킨다 */
export function logScenario(input: { id: string; label: string; note?: string; code: CodeBlock; more?: CodeBlock[]; entries: LogEntry[]; plans: LogPlan[] }): Scenario {
  const { id, label, note, code, more = [], entries, plans } = input;
  if (entries.length !== plans.length) throw new Error(`${id}: 기록 ${entries.length}개와 설명 ${plans.length}개의 수가 다릅니다`);
  const steps = plans.map((plan, i): Step => {
    const entry = entries[i];
    if (entry.text !== plan.text) throw new Error(`${id} ${i + 1}번째 기록이 "${entry.text}"인데 설명은 "${plan.text}"입니다`);
    return {
      caption: plan.caption,
      highlights: [{ file: code.file, line: entry.line, kind: 'active' }, ...(plan.held ? [hl(code, plan.held, 'suspended')] : [])],
      view: {
        type: 'lanes',
        lanes: plan.lanes,
        logTitle: 'log',
        log: entries.slice(0, i + 1).map((e, k) => ({ actor: e.text.split(':')[0], text: e.text, fresh: k === i })),
      },
      predict: plan.predict,
    };
  });
  return { id, label, note, code: [code, ...more], steps };
}
