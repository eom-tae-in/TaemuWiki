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

/** 마지막 로그 뒤에 "더 찍히지 않는다"를 보이는 단계 */
export interface LogEnding { caption: string; lanes: Lane[]; highlight: Highlight; predict?: Step['predict'] }

/** 실제 실행에서 남긴 로그를 한 줄에 한 단계씩 보인다. 기록과 설명의 순서가 다르면 빌드를 실패시킨다 */
export function logScenario(input: { id: string; label: string; note?: string; code: CodeBlock; more?: CodeBlock[]; entries: LogEntry[]; plans: LogPlan[]; ending?: LogEnding }): Scenario {
  const { id, label, note, code, more = [], entries, plans, ending } = input;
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
  if (ending) {
    const log = entries.map((e) => ({ actor: e.text.split(':')[0], text: e.text }));
    steps.push({ caption: ending.caption, highlights: [ending.highlight], view: { type: 'lanes', lanes: ending.lanes, logTitle: 'log', log }, predict: ending.predict });
  }
  return { id, label, note, code: [code, ...more], steps };
}

export interface TimedEntry extends LogEntry { time: number }

/** 같은 시각에 찍힌 로그 묶음에 붙이는 설명 */
export interface TimePlan { time: number; caption: string; lanes: Lane[]; highlights?: Highlight[]; predict?: Step['predict'] }

/** 가상 시각과 함께 남긴 로그를 시각마다 한 단계씩 보인다. 시각이 다르면 빌드를 실패시킨다 */
export function timedScenario(input: { id: string; label: string; note?: string; code: CodeBlock; more?: CodeBlock[]; entries: TimedEntry[]; plans: TimePlan[] }): Scenario {
  const { id, label, note, code, more = [], entries, plans } = input;
  const times = [...new Set(entries.map((e) => e.time))];
  if (times.join() !== plans.map((p) => p.time).join()) throw new Error(`${id}: 기록의 시각은 ${times}인데 설명의 시각은 ${plans.map((p) => p.time)}입니다`);
  const steps = plans.map((plan): Step => ({
    caption: plan.caption,
    highlights: [...entries.filter((e) => e.time === plan.time).map((e): Highlight => ({ file: code.file, line: e.line, kind: 'active' })), ...(plan.highlights ?? [])],
    view: {
      type: 'lanes', lanes: plan.lanes, logTitle: 'log',
      log: entries.filter((e) => e.time <= plan.time).map((e) => ({ actor: e.text.split(':')[0], text: `${e.time}ms ${e.text}`, fresh: e.time === plan.time })),
    },
    predict: plan.predict,
  }));
  return { id, label, note, code: [code, ...more], steps };
}

export interface JobMoment { time: number; log: { text: string; line: number }[]; finished: string[]; jobs: { name: string; depth: number; state: string }[] }

const JOB_STATE: Record<string, { state: Lane['state']; text: string }> = {
  Active: { state: 'running', text: '진행 중' },
  Completing: { state: 'waiting', text: '본문은 끝, 자식을 기다림' },
  Completed: { state: 'done', text: '✓ 끝남' },
  Cancelling: { state: 'suspended', text: '취소되는 중' },
  Cancelled: { state: 'done', text: '✕ 취소됨' },
};

/** 한 순간에 붙이는 설명. extra는 Job 이름마다 붙일 말 */
export interface JobPlan { time: number; caption: string; extra?: (name: string) => string | undefined; highlights?: Highlight[]; predict?: Step['predict'] }

/** Job 트리의 실제 기록을 순간마다 한 단계씩 보인다. rename은 이름 없는 Job의 표시 이름이고, null이면 감춘다 */
export function jobTreeScenario(input: { id: string; label: string; note?: string; code: CodeBlock; more?: CodeBlock[]; moments: JobMoment[]; plans: JobPlan[]; rename?: Record<string, string | null> }): Scenario {
  const { id, label, note, code, more = [], moments, plans, rename = {} } = input;
  if (moments.length !== plans.length) throw new Error(`${id}: 기록 ${moments.length}개와 설명 ${plans.length}개의 수가 다릅니다`);
  const blocks = [code, ...more];
  const inBlocks = (line: number) => blocks.some((b) => b.file === code.file && line >= b.startLine && line < b.startLine + b.lines.length);
  const log: { text: string; time: number }[] = [];
  const steps = plans.map((plan, i): Step => {
    const moment = moments[i];
    if (moment.time !== plan.time) throw new Error(`${id} ${i + 1}번째 기록은 ${moment.time}ms인데 설명은 ${plan.time}ms입니다`);
    const before = log.length;
    log.push(...moment.log.map((l) => ({ text: l.text, time: moment.time })));
    const visible = moment.jobs.filter((j) => rename[j.name] !== null);
    const top = Math.min(...visible.map((j) => j.depth));
    return {
      caption: plan.caption,
      highlights: [...moment.log.filter((l) => inBlocks(l.line)).map((l): Highlight => ({ file: code.file, line: l.line, kind: 'active' })), ...(plan.highlights ?? [])],
      view: {
        type: 'lanes',
        lanes: visible.map((j) => {
          const s = JOB_STATE[j.state];
          if (!s) throw new Error(`알 수 없는 Job 상태: ${j.state}`);
          const depth = j.depth - top;
          return { id: j.name, label: `${'　'.repeat(depth)}${depth ? '└ ' : ''}${rename[j.name] ?? j.name}`, state: s.state, stateText: s.text, note: plan.extra?.(j.name) };
        }),
        logTitle: 'log', log: log.map((l, k) => ({ actor: 'log', text: `${l.time}ms ${l.text}`, fresh: k >= before })),
      },
      predict: plan.predict,
    };
  });
  return { id, label, note, code: blocks, steps };
}
