// V21 협력적 취소 — 같은 함수에 확인하는 코드를 넣지 않은 실행과 yield를 넣은 실행을 비교한다.
import type { SceneData } from '../../engine/types.ts';
import { codeBlock, hl, logScenario, readJson, readSceneYml, type Lane, type LogEntry } from '../lib.ts';

interface Trace { source: string; runs: Record<string, LogEntry[]> }

const body = (state: Lane['state'], stateText: string, note?: string): Lane => ({ id: 'body', label: '코루틴의 본문', state, stateText, note });
const job = (cancelled: boolean, note?: string): Lane => ({ id: 'job', label: 'Job의 표시', state: cancelled ? 'suspended' : 'running', stateText: cancelled ? '취소됨' : '활성', note });

export function build(): SceneData {
  const y = readSceneYml('conc-cooperative-cancellation');
  const trace = readJson<Trace>('.tools/viz/scenes/conc-cooperative-cancellation/trace.json');
  const code = codeBlock(trace.source, 'sort-photos');
  const more = [codeBlock(trace.source, 'sort-runs')];
  const first = [
    { text: '사진 1', caption: '첫 사진을 정리했어요. 아직 아무도 취소하지 않았어요.', lanes: [body('running', '실행 중'), job(false)] },
    { text: '사진 2', caption: '둘째 사진이에요. 바로 다음 줄에서 취소가 들어와요.', lanes: [body('running', '실행 중'), job(false)] },
  ];

  const scenarios = [
    logScenario({
      id: 'ignoring', label: '① 확인하지 않아요', note: 'betweenPhotos가 아무 일도 하지 않아요.', code, more, entries: trace.runs.ignoring,
      plans: [
        ...first,
        {
          text: '취소됨', caption: 'cancel()이 돌아온 다음 줄이 그대로 실행됐어요. Job에는 "취소됨" 표시가 남았지만 본문은 그것을 본 적이 없어요.',
          lanes: [body('running', '실행 중'), job(true, '표시만 남았어요')],
          predict: { question: 'cancel()을 불렀어요. 바로 아래 줄은 실행될까요?', options: ['실행돼요', '거기서 멈춰요'], answer: 0, explain: '취소는 표시를 남기는 일이에요. 실행을 끊지 않아요.' },
        },
        {
          text: '사진 3', caption: '중단하는 곳도 확인하는 곳도 없으니 셋째 사진으로 넘어갔어요.', lanes: [body('running', '실행 중'), job(true)],
          predict: { question: '취소된 코루틴이 다음 바퀴로 갈까요?', options: ['가요', '안 가요'], answer: 0, explain: 'suspend 함수라도 실제로 중단하거나 확인하는 곳이 없으면 멈출 기회가 없어요.' },
        },
        { text: '사진 4', caption: '마지막 사진까지 정리했어요. 사용자는 이미 화면을 떠났는데 일은 계속돼요.', lanes: [body('running', '실행 중'), job(true)] },
        { text: '다 정리함', caption: '끝까지 다 하고서야 끝났어요. 취소한 보람이 없어요.', lanes: [body('done', '끝까지 실행함'), job(true)] },
      ],
    }),
    logScenario({
      id: 'yielding', label: '② 사진마다 yield()해요', note: '바꾼 것은 betweenPhotos에 넣은 yield() 하나예요.', code, more, entries: trace.runs.yielding,
      plans: [
        ...first,
        { text: '취소됨', caption: '여기까지는 ①과 같아요. 취소는 여전히 표시일 뿐이에요.', lanes: [body('running', '실행 중'), job(true, '표시만 남았어요')] },
      ],
      ending: {
        caption: 'betweenPhotos의 yield()가 표시를 보고 CancellationException을 던졌어요. 예외가 반복문과 함수를 빠져나가 코루틴이 끝나요. "사진 3"도 "다 정리함"도 찍히지 않아요.',
        lanes: [body('done', '✕ 예외로 빠져나감', 'CancellationException'), job(true)],
        highlight: hl(code, 'betweenPhotos()', 'error'),
        predict: { question: '이번에는 betweenPhotos()가 yield()예요. 다음은?', options: ['사진 3', '예외가 나서 끝나요'], answer: 1, explain: 'yield()는 자리를 양보하면서 취소됐는지도 확인해요.' },
      },
    }),
  ];
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'observed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '실행 기록' }], verifiedWith: y.verified_with, sources: y.sources, scenarios,
  };
}
