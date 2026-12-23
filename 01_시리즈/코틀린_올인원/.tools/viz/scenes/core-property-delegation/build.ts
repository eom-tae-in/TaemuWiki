// V09 위임 프로퍼티 — 읽고 쓰는 줄이 대리 객체의 함수로 이어지는 길을 호출 스택과 함께 보여준다.
// 기록의 순서는 DelegationTest.delegatedProperties가 확인하는 실행 결과와 같다.
import type { MemoryView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, hl, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/delegation/DelegatedProperties.kt';

type Frame = MemoryView['frames'][number];
type Obj = MemoryView['heap'][number];
const mem = (frames: Frame[], heap: Obj[]): MemoryView => ({ type: 'memory', frames, heap });

const logBox = (lines: string[], highlight = false): Obj => ({
  id: 'log',
  label: '기록 (log)',
  fields: lines.length ? lines.map((text, i) => ({ name: String(i + 1), value: text })) : [{ name: '-', value: '(아직 없음)' }],
  highlight,
});

function traced(): Scenario {
  const code = codeBlock(SRC, 'trace');
  const player: Obj = { id: 'P', label: 'Player', fields: [{ name: 'score$delegate', value: '', ref: 'T' }] };
  const delegate = (stored: string, highlight = false): Obj => ({ id: 'T', label: 'Traced', fields: [{ name: 'stored', value: stored }], highlight });
  const main: Frame = { name: 'tracePlayer()', vars: [{ name: 'player', value: '', ref: 'P' }] };
  const setter: Frame = { name: 'setValue(…)', vars: [{ name: 'property.name', value: '"score"' }, { name: 'value', value: '10' }, { name: 'this', value: '', ref: 'T' }] };
  const getter: Frame = { name: 'getValue(…)', vars: [{ name: 'property.name', value: '"score"' }, { name: 'this', value: '', ref: 'T' }] };
  const steps: Step[] = [
    {
      caption: 'Player의 score에는 by가 붙어 있어요. 읽고 쓰는 일을 Traced 객체에 맡긴다는 뜻이에요.',
      highlights: [hl(code, 'var score: Int by')],
      view: mem([{ name: 'tracePlayer()', vars: [] }], [logBox([])]),
    },
    {
      caption: 'Player를 만들면 by 뒤의 Traced(0, log)도 함께 만들어져요. Player 안에는 점수가 아니라 대리 객체를 가리키는 자리가 있어요.',
      highlights: [hl(code, 'val player = Player(log)'), hl(code, 'var score: Int by', 'waiting')],
      view: mem([main], [player, delegate('0', true), logBox([])]),
      predict: {
        question: '점수 0은 어디에 저장돼 있을까요?',
        options: ['Player 객체 안의 score', 'Player가 가리키는 Traced 객체 안'],
        answer: 1,
        explain: 'Player에는 대리 객체를 가리키는 자리만 있어요. 값을 어떻게 저장할지는 대리 객체가 정해요.',
      },
    },
    {
      caption: 'player.score = 10은 대입처럼 보이지만 대리 객체의 setValue를 불러요. 프로퍼티의 이름도 함께 받아요.',
      highlights: [hl(code, 'operator fun setValue'), hl(code, 'player.score = 10', 'waiting')],
      view: mem([setter, main], [player, delegate('0'), logBox(['setValue(score, 10)'], true)]),
    },
    {
      caption: 'setValue가 stored에 10을 넣고 끝나요.',
      highlights: [hl(code, 'stored = value'), hl(code, 'player.score = 10', 'waiting')],
      view: mem([setter, main], [player, delegate('10', true), logBox(['setValue(score, 10)'])]),
    },
    {
      caption: '이번에는 읽어요. player.score는 getValue를 부르고, 그 결과가 식의 값이 돼요.',
      highlights: [hl(code, 'operator fun getValue'), hl(code, 'log += "점수 ${player.score}"', 'waiting')],
      view: mem([getter, main], [player, delegate('10'), logBox(['setValue(score, 10)', 'getValue(score)'], true)]),
    },
    {
      caption: '받은 10으로 글자를 만들어 적어요. 읽고 쓴 코드는 보통 프로퍼티와 똑같이 생겼어요.',
      highlights: [hl(code, 'log += "점수 ${player.score}"')],
      view: mem([main], [player, delegate('10'), logBox(['setValue(score, 10)', 'getValue(score)', '점수 10'], true)]),
    },
  ];
  return { id: 'traced', label: '① 읽기와 쓰기', code: [code], steps };
}

function lazyScenario(): Scenario {
  const code = codeBlock(SRC, 'lazy-trace');
  const report: Obj = { id: 'R', label: 'Report', fields: [{ name: 'summary$delegate', value: '', ref: 'L' }] };
  const lazyBox = (value: string, highlight = false): Obj => ({
    id: 'L',
    label: 'Lazy',
    fields: [{ name: '값', value }, { name: '람다', value: value === '(아직 없음)' ? '기다리는 중' : '더 필요 없음' }],
    highlight,
  });
  const main: Frame = { name: 'traceLazy()', vars: [{ name: 'report', value: '', ref: 'R' }] };
  const lambda: Frame = { name: 'lazy의 람다', vars: [] };
  const EMPTY = '(아직 없음)';
  const reads = 'log += report.summary';
  const steps: Step[] = [
    {
      caption: 'Report를 만들었어요. lazy는 람다를 받아 두기만 하고 실행하지 않아요.',
      highlights: [hl(code, 'val report = Report(log)'), hl(code, 'val summary: String by lazy', 'waiting')],
      view: mem([main], [report, lazyBox(EMPTY, true), logBox([])]),
    },
    {
      caption: '"만들었다"를 적어요. 아직 계산한 것은 없어요.',
      highlights: [hl(code, 'log += "만들었다"')],
      view: mem([main], [report, lazyBox(EMPTY), logBox(['만들었다'], true)]),
      predict: {
        question: '"만들었다"와 "계산" 중 무엇이 먼저 기록될까요?',
        options: ['계산. 객체를 만들 때 프로퍼티도 채워지니까요', '만들었다. 아직 아무도 summary를 안 읽었으니까요'],
        answer: 1,
        explain: 'lazy의 람다는 처음 읽는 순간에 실행돼요.',
      },
    },
    {
      caption: 'summary를 처음 읽어요. 값이 없으니 람다를 실행해요.',
      highlights: [hl(code, 'log += "계산"'), hl(code, reads, 'waiting')],
      view: mem([lambda, main], [report, lazyBox(EMPTY), logBox(['만들었다', '계산'], true)]),
    },
    {
      caption: '람다의 결과를 저장하고 돌려줘요. 이제 람다는 필요 없어요.',
      highlights: [hl(code, reads)],
      view: mem([main], [report, lazyBox('"합계 42"', true), logBox(['만들었다', '계산', '합계 42'])]),
    },
    {
      caption: '두 번째로 읽어요. 저장한 값을 바로 돌려줘서 "계산"은 다시 적히지 않아요.',
      highlights: [hl(code, reads, 'active', 2)],
      view: mem([main], [report, lazyBox('"합계 42"'), logBox(['만들었다', '계산', '합계 42', '합계 42'], true)]),
      predict: {
        question: '두 번째 읽기에서 "계산"이 또 기록될까요?',
        options: ['네. 읽을 때마다 람다가 실행돼요', '아니요. 저장한 값을 돌려줘요'],
        answer: 1,
        explain: 'lazy는 한 번 계산한 값을 기억해요. 바탕이 되는 값이 나중에 바뀌어도 다시 계산하지 않아요.',
      },
    },
  ];
  return { id: 'lazy', label: '② lazy의 처음과 그다음', code: [code], steps };
}

export function build(): SceneData {
  const y = readSceneYml('core-property-delegation');
  return {
    id: y.id,
    code: y.code,
    title: y.title,
    kind: y.kind,
    learningGoal: y.learning_goal.trim(),
    model: y.model,
    modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어' }],
    scenarios: [traced(), lazyScenario()],
    verifiedWith: y.verified_with,
    sources: y.sources,
  };
}
