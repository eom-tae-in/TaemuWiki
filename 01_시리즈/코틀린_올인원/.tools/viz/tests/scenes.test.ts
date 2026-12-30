// 장면이 원본(예제 코드·컴파일 결과·실행 기록·문서)과 어긋나지 않는지 검사한다.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import yaml from 'js-yaml';
import { buildScenes } from '../scripts/build.ts';
import { validateScene } from '../engine/validate.ts';
import { read, readJson, readSceneYml } from '../scenes/lib.ts';

const scenes = await buildScenes();
const plan = yaml.load(read('_설계문서/레지스트리/plan.yml'), { schema: yaml.JSON_SCHEMA }) as { docs: { id: string; file: string }[] };
const parts = yaml.load(read('_설계문서/레지스트리/parts.yml'), { schema: yaml.JSON_SCHEMA }) as { nn: string; name: string }[];

test('장면 데이터 형식', () => {
  assert.ok(scenes.length >= 3);
  for (const s of scenes) assert.deepEqual(validateScene(s), [], s.id);
});

test('장면이 가리키는 노트는 계획에 있고, 작성된 노트는 장면을 되가리킨다', () => {
  for (const s of scenes) {
    const y = readSceneYml(s.id);
    for (const noteId of y.docs) {
      const entry = plan.docs.find((d) => d.id === noteId);
      assert.ok(entry, `${s.id} → ${noteId}가 계획에 없습니다`);
      const part = parts.find((p) => p.nn === noteId.slice(0, 2))!;
      const rel = `${part.nn}_${part.name}/${entry.file}.md`;
      if (fs.existsSync(new URL(`../../../${rel}`, import.meta.url))) {
        const fm = yaml.load(read(rel).split('---')[1], { schema: yaml.JSON_SCHEMA }) as { viz?: string[] };
        assert.ok(fm.viz?.includes(s.id), `${rel}의 viz에 ${s.id}가 없습니다`);
      }
    }
  }
});

test('코드 패널의 줄은 원본 파일의 그 줄과 같다', () => {
  for (const s of scenes) for (const sc of s.scenarios) for (const b of sc.code) {
    const lines = read(b.file).split('\n');
    b.lines.forEach((l, i) => assert.equal(lines[b.startLine - 1 + i], l, `${b.file}:${b.startLine + i}`));
  }
});

test('스마트 캐스트: 오류 단계는 compileErrors 파일의 ❌ 표시 줄과 일치한다', () => {
  const s = scenes.find((x) => x.id === 'core-smart-cast')!;
  const errorSteps = s.scenarios.flatMap((sc) => sc.steps.flatMap((st) => st.highlights.filter((h) => h.kind === 'error')));
  assert.equal(errorSteps.length, 3);
  for (const h of errorSteps) {
    assert.match(read(h.file).split('\n')[h.line - 1], /❌ 컴파일 오류\(SMARTCAST_IMPOSSIBLE\)/, `${h.file}:${h.line}`);
  }
});

test('상태 머신: 단계 수는 실행 기록의 사건 수와 같고, 출력은 기대 출력 파일과 같다', () => {
  const s = scenes.find((x) => x.id === 'conc-state-machine')!;
  const trace = readJson<{ events: unknown[] }>('.tools/viz/scenes/conc-state-machine/trace.json');
  const steps = s.scenarios[0].steps;
  assert.equal(steps.length, trace.events.length);
  const last = steps.at(-1)!.view;
  assert.equal(last.type, 'lanes');
  const golden = read('_examples/golden/conc-state-machine-demo.txt').trim().split('\n');
  assert.deepEqual(last.type === 'lanes' ? last.log?.map((x) => x.text) : [], golden);
});
