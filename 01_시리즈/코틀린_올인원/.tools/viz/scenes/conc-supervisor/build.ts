// V20 함께 실패하기와 따로 실패하기 — 같은 자식들을 두 스코프에 넣은 실행 기록을 나란히 비교한다.
import type { SceneData } from '../../engine/types.ts';
import { codeBlock, hl, jobTreeScenario, readJson, readSceneYml, type JobMoment } from '../lib.ts';

interface Trace { source: string; runs: Record<string, JobMoment[]> }

export function build(): SceneData {
  const y = readSceneYml('conc-supervisor');
  const trace = readJson<Trace>('.tools/viz/scenes/conc-supervisor/trace.json');
  const code = codeBlock(trace.source, 'morning');
  const caller = codeBlock(trace.source, 'morning-caller');
  const more = [caller];
  const failing = hl(code, 'throw Offline', 'error');

  const scenarios = [
    jobTreeScenario({
      id: 'together', label: '① coroutineScope: 함께 실패해요', note: '처리기를 달아 뒀는데도 쓰이지 않아요.',
      code, more, moments: trace.runs.together, rename: { '부른 곳': null, '부른 곳 안': '화면 (coroutineScope)' },
      plans: [
        { time: 0, caption: '0ms. 날씨와 뉴스를 함께 불러와요. 날씨는 100ms에 실패하고, 뉴스는 200ms에 올 예정이에요.', highlights: [hl(code, 'fun morningTogether')] },
        {
          time: 100, caption: '100ms. 날씨가 실패하자 화면이 취소되고, 멀쩡한 뉴스까지 취소됐어요. 예외는 openMorning의 catch로 나왔어요. 처리기는 조용해요.',
          highlights: [failing], extra: (name) => (name === '날씨' ? '실패한 코루틴' : name === '뉴스' ? '형제의 실패로 취소' : '예외를 부른 곳으로 던짐'),
          predict: { question: '날씨가 실패했어요. 뉴스는 어떻게 될까요?', options: ['200ms에 보여요', '취소돼요'], answer: 1, explain: 'coroutineScope에서 자식의 실패는 전체의 실패예요.' },
        },
      ],
    }),
    jobTreeScenario({
      id: 'apart', label: '② supervisorScope: 따로 실패해요', note: '자식들의 코드는 ①과 글자 하나 다르지 않아요.',
      code, more, moments: trace.runs.apart, rename: { '부른 곳': null, '부른 곳 안': '화면 (supervisorScope)' },
      plans: [
        { time: 0, caption: '0ms. 시작은 같아요. 울타리만 supervisorScope로 바꿨어요.', highlights: [hl(code, 'fun morningApart')] },
        {
          time: 100, caption: '100ms. 날씨는 실패했지만 화면과 뉴스는 그대로예요. 부모가 예외를 받지 않으니 갈 곳은 처리기뿐이에요.',
          highlights: [failing, hl(caller, 'val handler')], extra: (name) => (name === '날씨' ? '실패한 코루틴' : undefined),
          predict: { question: '이번에 날씨의 예외는 어디로 갈까요?', options: ['openMorning의 catch', 'CoroutineExceptionHandler'], answer: 1, explain: '감독하는 스코프는 자식의 실패를 받지 않아요. 바로 아래의 launch는 뿌리 코루틴처럼 처리기로 보내요.' },
        },
        { time: 200, caption: '200ms. 뉴스가 도착했고, 화면은 정상으로 끝났어요. 처리기가 없었다면 100ms의 예외는 "아무도 받지 않은 예외"가 돼요.' },
      ],
    }),
  ];
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'observed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '실행 기록' }], verifiedWith: y.verified_with, sources: y.sources, scenarios,
  };
}
