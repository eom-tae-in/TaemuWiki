// V12 컬렉션과 시퀀스 — 같은 연산 세 개가 어떤 순서로, 몇 번 실행되는지 기록으로 견준다.
// 기록은 CollectionsTest.sequencesWorkOneByOne이 확인하는 실행 결과와 같다.
import type { MemoryView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, hl, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/collections/Sequences.kt';

type Obj = MemoryView['heap'][number];

const logBox = (lines: string[], fresh = 0): Obj => ({
  id: 'log',
  label: `기록 (log) · ${lines.length}번 일함`,
  fields: lines.length ? lines.map((text, i) => ({ name: String(i + 1), value: text })) : [{ name: '-', value: '(아직 없음)' }],
  highlight: fresh > 0,
});
const box = (id: string, label: string, values: string, highlight = false): Obj => ({ id, label, fields: [{ name: '원소', value: values }], highlight });
const view = (name: string, vars: { name: string; value: string }[], heap: Obj[]): MemoryView => ({ type: 'memory', frames: [{ name, vars }], heap });

const LIST_LOG = ['두 배 1', '두 배 2', '두 배 3', '두 배 4', '고르기 2', '고르기 4', '고르기 6', '고르기 8'];
const SEQUENCE_LOG = ['두 배 1', '고르기 2', '두 배 2', '고르기 4', '두 배 3', '고르기 6'];

function byList(): Scenario {
  const code = codeBlock(SRC, 'smallest');
  const source = box('source', '원본', '1, 2, 3, 4');
  const steps: Step[] = [
    {
      caption: '컬렉션으로 두 배, 고르기, 앞의 둘을 차례로 해요. 기록은 비어 있어요.',
      highlights: [hl(code, 'fun listOrder(')],
      view: view('listOrder()', [{ name: '지금', value: '시작' }], [source, logBox([])]),
    },
    {
      caption: 'map이 원소 네 개를 모두 두 배로 만들고, 새 목록 하나를 채워요.',
      highlights: [hl(code, '.map { log += "두 배 $it"')],
      view: view('listOrder()', [{ name: '지금', value: 'map' }], [source, box('mapped', 'map이 만든 목록', '2, 4, 6, 8', true), logBox(LIST_LOG.slice(0, 4), 4)]),
      predict: {
        question: '두 배 1 다음에 기록되는 것은 무엇일까요?',
        options: ['고르기 2 (첫 원소를 이어서)', '두 배 2 (다음 원소를 두 배로)'],
        answer: 1,
        explain: '컬렉션의 map은 목록 하나를 다 만들고 나서야 다음 연산으로 넘겨요.',
      },
    },
    {
      caption: 'filter가 그 목록의 네 개를 모두 살펴보고, 또 새 목록을 만들어요.',
      highlights: [hl(code, '.filter { log += "고르기 $it"')],
      view: view('listOrder()', [{ name: '지금', value: 'filter' }], [source, box('mapped', 'map이 만든 목록', '2, 4, 6, 8'), box('filtered', 'filter가 만든 목록', '4, 6, 8', true), logBox(LIST_LOG, 4)]),
    },
    {
      caption: 'take(2)가 앞의 둘을 골라요. 8은 두 배도 하고 고르기도 했지만 버려졌어요. 일은 여덟 번, 중간 목록은 둘이에요.',
      highlights: [hl(code, '.take(2)')],
      view: view('listOrder()', [{ name: '지금', value: 'take' }], [box('result', '결과', '4, 6', true), logBox(LIST_LOG)]),
    },
  ];
  return { id: 'list', label: '① 컬렉션', code: [code], steps };
}

function bySequence(): Scenario {
  const code = codeBlock(SRC, 'smallest');
  const mapLine = (kind: 'active' | 'waiting' = 'active') => hl(code, '.map { log += "두 배 $it"', kind, 2);
  const filterLine = (kind: 'active' | 'waiting' = 'active') => hl(code, '.filter { log += "고르기 $it"', kind, 2);
  const takeLine = (kind: 'active' | 'waiting' = 'active') => hl(code, '.take(2)', kind, 2);
  const passing = (value: string, result: string, count: number, fresh: number): MemoryView =>
    view('sequenceOrder()', [{ name: '지나가는 원소', value }], [box('result', '모인 결과', result), logBox(SEQUENCE_LOG.slice(0, count), fresh)]);
  const steps: Step[] = [
    {
      caption: 'asSequence를 붙였어요. map, filter, take 줄을 지나도 계획만 세울 뿐, 기록은 비어 있어요.',
      highlights: [hl(code, '.asSequence()'), mapLine('waiting'), filterLine('waiting'), takeLine('waiting')],
      view: passing('없음', '(비어 있음)', 0, 0),
    },
    {
      caption: 'toList가 "하나 주세요"라고 하자 비로소 움직여요. 1이 두 배가 되고, 곧바로 고르기로 가요. 2는 떨어졌어요.',
      highlights: [mapLine(), filterLine(), hl(code, '.toList()', 'waiting')],
      view: passing('1 → 2 → 탈락', '(비어 있음)', 2, 2),
      predict: {
        question: '두 배 1 다음에 기록되는 것은 무엇일까요?',
        options: ['고르기 2 (첫 원소를 이어서)', '두 배 2 (다음 원소를 두 배로)'],
        answer: 0,
        explain: '시퀀스는 원소 하나를 끝까지 보내고 나서 다음 원소를 꺼내요.',
      },
    },
    {
      caption: '다음 원소 2가 4가 되고, 고르기를 통과해 결과에 담겨요.',
      highlights: [mapLine(), filterLine(), takeLine()],
      view: passing('2 → 4 → 통과', '4', 4, 2),
    },
    {
      caption: '3이 6이 되어 결과에 담겨요. 이제 두 개를 채웠어요.',
      highlights: [mapLine(), filterLine(), takeLine()],
      view: passing('3 → 6 → 통과', '4, 6', 6, 2),
    },
    {
      caption: 'take(2)가 다 찼으니 4는 꺼내지도 않아요. 일은 여섯 번, 중간 목록은 없어요.',
      highlights: [takeLine(), hl(code, '.toList()')],
      view: passing('없음 (멈춤)', '4, 6', 6, 0),
      predict: {
        question: '마지막 원소 4는 어떻게 될까요?',
        options: ['두 배가 되지만 결과에 안 들어가요', '꺼내지도 않아요'],
        answer: 1,
        explain: '필요한 만큼 모이면 앞 단계에 더 달라고 하지 않아요. 그래서 끝없는 시퀀스도 쓸 수 있어요.',
      },
    },
  ];
  return { id: 'sequence', label: '② 시퀀스', code: [code], steps };
}

function sorted(): Scenario {
  const code = codeBlock(SRC, 'stateful');
  const show = (now: string, lines: string[], held: string): MemoryView =>
    view('sortedNeedsAll()', [{ name: '지금', value: now }], [box('held', 'sorted가 쥐고 있는 원소', held), logBox(lines, lines.length)]);
  const steps: Step[] = [
    {
      caption: '시퀀스에 sorted를 끼웠어요. first는 하나만 달라고 해요.',
      highlights: [hl(code, '.sorted()')],
      view: show('시작', [], '(비어 있음)'),
    },
    {
      caption: '가장 작은 것을 알려면 끝까지 봐야 해요. 그래서 세 개를 모두 꺼내 쥐고 있어요.',
      highlights: [hl(code, '.sorted()')],
      view: show('모으기', ['꺼냄 3', '꺼냄 1', '꺼냄 2'], '3, 1, 2'),
      predict: {
        question: 'first()가 하나만 달라고 하면 원소를 몇 개 꺼낼까요?',
        options: ['한 개', '세 개 모두'],
        answer: 1,
        explain: '정렬은 전부 봐야 할 수 있는 일이에요. 끝없는 시퀀스에 sorted를 쓰면 끝나지 않아요.',
      },
    },
    {
      caption: '정렬한 뒤 1만 내보내요. 뒤의 단계는 다시 하나씩이에요.',
      highlights: [hl(code, '.sorted()')],
      view: show('내보내기', ['꺼냄 3', '꺼냄 1', '꺼냄 2', '보냄 1'], '1, 2, 3'),
    },
  ];
  return { id: 'stateful', label: '③ 전부 필요한 연산', code: [code], steps };
}

export function build(): SceneData {
  const y = readSceneYml('core-sequence-vs-collection');
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: y.model, modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어' }],
    verifiedWith: y.verified_with, sources: y.sources,
    scenarios: [byList(), bySequence(), sorted()],
  };
}
