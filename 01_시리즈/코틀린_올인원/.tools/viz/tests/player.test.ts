import { test } from 'node:test';
import assert from 'node:assert/strict';
import { Player, type Clock } from '../engine/player.ts';
import type { SceneData, Step } from '../engine/types.ts';

const step = (caption: string, extra: Partial<Step> = {}): Step => ({
  caption, highlights: [], view: { type: 'types', rows: [] }, ...extra,
});

function scene(): SceneData {
  return {
    id: 't', code: 'V00', title: 't', kind: 'T', learningGoal: '', model: 'concept', modelNote: '', verifiedWith: {}, sources: [],
    layers: [{ id: 'language', label: '언어' }, { id: 'jvm', label: 'JVM' }],
    scenarios: [
      {
        id: 'a', label: 'A', code: [],
        steps: [
          step('1'),
          step('2', { captions: { jvm: '2-jvm' } }),
          step('3', { predict: { question: '?', options: ['x', 'y'], answer: 1, explain: '' } }),
          step('4'),
        ],
      },
      { id: 'b', label: 'B', code: [], steps: [step('b1'), step('b2')] },
    ],
  };
}

/** 가짜 시계: tick()을 부를 때만 예약한 함수를 실행한다 */
function fakeClock() {
  let pending: (() => void) | null = null;
  const clock: Clock = { setTimeout: (fn) => { pending = fn; return 1; }, clearTimeout: () => { pending = null; } };
  return { clock, tick: () => { const f = pending; pending = null; f?.(); }, get pending() { return pending !== null; } };
}

test('다음·이전·처음으로', () => {
  const p = new Player(scene());
  assert.equal(p.state.step, 0);
  p.next();
  assert.equal(p.state.step, 1);
  p.prev();
  assert.equal(p.state.step, 0);
  p.prev();
  assert.equal(p.state.step, 0, '처음에서 이전은 아무 일도 하지 않는다');
  p.next(); p.reset();
  assert.equal(p.state.step, 0);
});

test('예측 질문이 있는 단계로는 답하기 전에 넘어가지 않는다', () => {
  const p = new Player(scene());
  p.next();
  assert.equal(p.next(), false);
  assert.equal(p.state.awaitingPrediction, true);
  assert.equal(p.state.step, 1);
  p.answer(0);
  assert.equal(p.state.step, 2);
  assert.deepEqual(p.state.lastAnswer, { chosen: 0, correct: false });
  p.next();
  assert.equal(p.state.step, 3);
  assert.equal(p.state.lastAnswer, undefined);
});

test('예측 모드를 끄면 질문 없이 넘어간다', () => {
  const p = new Player(scene());
  p.predictMode = false;
  p.next(); p.next();
  assert.equal(p.state.step, 2);
});

test('층에 따라 설명이 바뀐다', () => {
  const p = new Player(scene());
  p.next();
  assert.equal(p.caption(), '2');
  p.selectLayer('jvm');
  assert.equal(p.caption(), '2-jvm');
  p.selectLayer('없는 층');
  assert.equal(p.state.layer, 'jvm');
});

test('자동 재생은 예측 질문에서 멈추고 끝에서 멈춘다', () => {
  const c = fakeClock();
  const p = new Player(scene(), c.clock);
  p.play();
  assert.equal(p.state.playing, true);
  c.tick();
  assert.equal(p.state.step, 1);
  c.tick();
  assert.equal(p.state.awaitingPrediction, true);
  assert.equal(p.state.playing, false);
  p.answer(1);
  p.play();
  c.tick();
  assert.equal(p.state.step, 3);
  assert.equal(p.state.playing, false, '마지막 단계에서 멈춘다');
  assert.equal(c.pending, false);
});

test('시나리오를 바꾸면 처음 단계로 간다', () => {
  const p = new Player(scene());
  p.next();
  p.selectScenario(1);
  assert.equal(p.state.scenario, 1);
  assert.equal(p.state.step, 0);
  assert.equal(p.caption(), 'b1');
});
