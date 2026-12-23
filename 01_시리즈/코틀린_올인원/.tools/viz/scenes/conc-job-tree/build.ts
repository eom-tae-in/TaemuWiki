// V19 Job 트리 — trace.json의 순간마다 부모·자식 코루틴의 상태를 트리로 보인다.
import type { CodeBlock, Highlight, LanesView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, hl, readJson, readSceneYml } from '../lib.ts';

interface Moment { time: number; log: { text: string; line: number }[]; finished: string[]; jobs: { name: string; depth: number; state: string }[] }
interface Trace { source: string; runs: Record<string, Moment[]> }
type Lane = LanesView['lanes'][number];

const STATE: Record<string, { state: Lane['state']; text: string }> = {
  Active: { state: 'running', text: '진행 중' },
  Completing: { state: 'waiting', text: '본문은 끝, 자식을 기다림' },
  Completed: { state: 'done', text: '✓ 끝남' },
  Cancelling: { state: 'suspended', text: '취소되는 중' },
  Cancelled: { state: 'done', text: '✕ 취소됨' },
};

interface Plan { time: number; caption: string; extra?: (state: string, name: string) => string | undefined; highlights?: Highlight[]; predict?: Step['predict'] }

export function build(): SceneData {
  const y = readSceneYml('conc-job-tree');
  const trace = readJson<Trace>('.tools/viz/scenes/conc-job-tree/trace.json');
  const caller = codeBlock(trace.source, 'call-site');

  const scenario = (run: string, code: CodeBlock, more: CodeBlock[], label: string, note: string, plans: Plan[]): Scenario => {
    const moments = trace.runs[run];
    if (moments.length !== plans.length) throw new Error(`${run}: 기록 ${moments.length}개와 설명 ${plans.length}개의 수가 다릅니다`);
    const log: { text: string; time: number }[] = [];
    const steps = plans.map((plan, i): Step => {
      const m = moments[i];
      if (m.time !== plan.time) throw new Error(`${run} ${i + 1}번째 기록은 ${m.time}ms인데 설명은 ${plan.time}ms입니다`);
      const before = log.length;
      log.push(...m.log.map((l) => ({ text: l.text, time: m.time })));
      return {
        caption: plan.caption,
        highlights: [...m.log.map((l): Highlight => ({ file: code.file, line: l.line, kind: 'active' })), ...(plan.highlights ?? [])],
        view: {
          type: 'lanes',
          lanes: m.jobs.map((j) => {
            const s = STATE[j.state];
            if (!s) throw new Error(`알 수 없는 Job 상태: ${j.state}`);
            return { id: j.name, label: `${'　'.repeat(j.depth)}${j.depth ? '└ ' : ''}${j.name}`, state: s.state, stateText: s.text, note: plan.extra?.(j.state, j.name) };
          }),
          logTitle: 'log', log: log.map((l, k) => ({ actor: 'log', text: `${l.time}ms ${l.text}`, fresh: k >= before })),
        },
        predict: plan.predict,
      };
    });
    return { id: run, label, note, code: [code, ...more], steps };
  };

  const partSource = '_examples/concurrency/src/commonMain/kotlin/conc/context/JobTree.kt';
  const part = codeBlock(partSource, 'cancel-part');
  const fails = codeBlock(trace.source, 'trip-fails');
  const scenarios = [
    scenario('waits', codeBlock(trace.source, 'trip'), [caller], '① 부모는 자식을 기다려요', '코드에 join이 한 번도 없어요. 기다리는 일은 coroutineScope가 해요.', [
      { time: 0, caption: '0ms. planTrip의 본문은 자식 둘을 시작하고 바로 끝났어요. 하지만 여행은 끝난 것이 아니라 자식을 기다려요. 숙소가 사진을 또 시작해 나무가 두 층이 됐어요.' },
      {
        time: 100, caption: '100ms. 숙소의 본문도 끝났어요. 숙소 역시 자기 자식인 사진을 기다려요.',
        predict: { question: '숙소의 마지막 줄이 실행됐어요. 숙소 코루틴의 상태는?', options: ['끝났어요', '사진을 기다려요'], answer: 1, explain: '코루틴은 본문과 자식이 모두 끝나야 끝나요.' },
      },
      { time: 200, caption: '200ms. 사진이 끝나자 기다리던 숙소도 끝났어요. 여행은 아직 항공권을 기다려요.' },
      {
        time: 300, caption: '300ms. 마지막 자식인 항공권이 끝나자 여행이 끝나고, planTrip을 부른 곳이 다음 줄로 가요.',
        predict: { question: '"계획 완성"은 언제 찍힐까요?', options: ['0ms. 본문이 끝났을 때', '300ms. 자식이 모두 끝났을 때'], answer: 1, explain: 'coroutineScope는 안에서 시작한 코루틴이 모두 끝나야 돌아와요. 부른 쪽은 "돌아오면 다 끝났다"고 믿어도 돼요.' },
      },
    ]),
    scenario('fails', fails, [caller], '② 하나가 실패하면 함께 멈춰요', '숙소와 사진에는 취소를 처리하는 코드가 없어요.', [
      { time: 0, caption: '0ms. 시작은 같아요. 이번에는 항공권이 100ms 뒤에 매진을 알려요.' },
      {
        time: 100, caption: '100ms. 항공권이 예외를 던지자 부모인 여행이 취소되고, 숙소와 사진까지 취소됐어요. 예외는 planTripSoldOut을 부른 곳의 catch로 나왔어요. "사진: 내려받음"은 찍히지 않아요.',
        highlights: [hl(fails, 'throw SoldOut', 'error')],
        extra: (_, name) => (name === '항공권' ? '실패한 코루틴' : name === '여행' ? '자식의 예외를 받아 부른 곳으로 던짐' : '형제의 실패로 취소'),
        predict: { question: '항공권이 실패했어요. 200ms에 끝날 예정이던 사진은 어떻게 될까요?', options: ['그대로 내려받아요', '취소돼요'], answer: 1, explain: '실패는 위로 올라가 부모를 취소하고, 부모의 취소는 아래로 내려가 남은 자식을 모두 멈춰요.' },
      },
    ]),
    scenario('cancels-part', part, [codeBlock(partSource, 'dinner')], '③ 가지 하나만 취소해요', '취소는 아래로만 내려가요. 실패와 다른 점이에요.', [
      { time: 0, caption: '0ms. 저녁 아래에 국과 밥이, 국 아래에 육수가 있어요. 저녁의 본문은 자식 둘을 시작하고 끝나서 기다리는 중이에요.' },
      {
        time: 100, caption: '100ms. soup.cancel()을 불렀어요. 국과 그 자식인 육수만 취소되고, 저녁과 밥은 그대로예요. 취소는 부모에게 "실패"로 전해지지 않아요.',
        highlights: [hl(part, 'soup.cancel()')],
        predict: { question: '국 코루틴만 취소했어요. 밥은 어떻게 될까요?', options: ['함께 취소돼요', '계속해요'], answer: 1, explain: '형제가 함께 멈추는 것은 예외로 실패했을 때예요. cancel()은 정상적인 끝내기라 부모를 건드리지 않아요.' },
      },
      { time: 300, caption: '300ms. 밥이 끝나자 저녁도 끝났어요. 저녁은 취소되지 않고 "완료"예요.' },
    ]),
  ];
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'observed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '실행 기록' }], verifiedWith: y.verified_with, sources: y.sources, scenarios,
  };
}
