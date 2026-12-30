// V13 컬렉션 인터페이스 계층 — 읽기 전용과 가변이 어떻게 이어지는지, 값이 갈 수 있는 자리를 따라간다 (개념 모델).
import type { GraphView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, diagnosticAt, hl, lineOf, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/collections/CollectionTypes.kt';
const ERR = '_examples/core/src/compileErrors/kotlin/core/collections/CollectionRules.kt';

type NodeState = GraphView['rows'][number][number]['state'];

const ROWS: [string, number][][] = [
  [['Iterable', 0.4]],
  [['Collection', 0.4], ['Map', 0.88]],
  [['List', 0.12], ['MutableCollection', 0.4], ['Set', 0.66], ['MutableMap', 0.88]],
  [['MutableList', 0.2], ['MutableSet', 0.58]],
];
const EDGES: [string, string][] = [
  ['Collection', 'Iterable'], ['List', 'Collection'], ['Set', 'Collection'], ['MutableCollection', 'Collection'],
  ['MutableList', 'List'], ['MutableList', 'MutableCollection'], ['MutableSet', 'Set'], ['MutableSet', 'MutableCollection'],
  ['MutableMap', 'Map'],
];

function map(states: Record<string, NodeState>, path: [string, string][] = [], note?: string): GraphView {
  for (const [from, to] of path) if (!EDGES.some(([a, b]) => a === from && b === to)) throw new Error(`지도에 없는 길: ${from} → ${to}`);
  return {
    type: 'graph',
    title: '위로 갈 수 있는 길 (가진 타입 → 넘길 수 있는 자리)',
    rows: ROWS.map((row) => row.map(([id, x]) => ({ id, label: id, x, state: states[id] }))),
    edges: EDGES.map(([from, to]) => ({ from, to, state: path.some(([a, b]) => a === from && b === to) ? 'path' : undefined })),
    note,
  };
}

function climb(): Scenario {
  const small = codeBlock(SRC, 'smallest');
  const err = codeBlock(ERR, 'read-only');
  const addError = diagnosticAt(ERR, lineOf(err, 'fruits.add('));
  const steps: Step[] = [
    { caption: '아래로 갈수록 할 수 있는 일이 많아요. 위로 갈수록 받을 수 있는 것이 많아요.', highlights: [], view: map({}) },
    {
      caption: 'total은 Collection을 받아요. List도 Set도 위로 가면 Collection에 닿으니 둘 다 넘길 수 있어요.',
      highlights: [hl(small, 'fun total('), hl(small, 'total(listOf('), hl(small, 'total(setOf(')],
      view: map({ List: 'active', Set: 'active', Collection: 'target' }, [['List', 'Collection'], ['Set', 'Collection']]),
    },
    {
      caption: 'Map에서 Collection으로 가는 길은 없어요. 그래서 values를 꺼내 넘겨요. values는 Collection이에요.',
      highlights: [hl(small, '.values')],
      view: map({ Map: 'blocked', Collection: 'target' }, [], 'Map은 열쇠와 값의 짝이라, 따로 떨어진 갈래예요.'),
      predict: { question: 'mapOf(…)를 total에 그대로 넘길 수 있을까요?', options: ['돼요. 맵도 컬렉션이에요', '안 돼요. Map에서 Collection으로 가는 길이 없어요'], answer: 1, explain: '맵은 컬렉션 API의 한 식구지만 Collection 인터페이스를 물려받지 않아요. keys, values, entries를 꺼내면 돼요.' },
    },
    {
      caption: `List에는 add가 없어요. 고치는 일은 한 칸 아래에만 있어요. 실제 오류: ${addError.name} — ${addError.message}`,
      highlights: [hl(err, 'fruits.add(', 'error')],
      view: map({ List: 'active', MutableList: 'blocked' }, [], '아래로 내려가는 화살표는 없어요.'),
    },
  ];
  return { id: 'climb', label: '① 넘길 수 있는 자리', code: [small, err], steps };
}

function sameObject(): Scenario {
  const code = codeBlock(SRC, 'view-or-copy');
  const steps: Step[] = [
    { caption: 'mutableListOf로 고칠 수 있는 목록을 만들었어요. 타입은 MutableList예요.', highlights: [hl(code, 'val source =')], view: map({ MutableList: 'active' }) },
    {
      caption: 'view는 같은 목록을 List로 부르는 이름이에요. 위로 한 칸 올라갔을 뿐, 새로 만든 것은 없어요.',
      highlights: [hl(code, 'val view:')],
      view: map({ MutableList: 'active', List: 'target' }, [['MutableList', 'List']]),
    },
    {
      caption: 'source에 "다"를 더하면 view로 봐도 셋이에요. 읽기 전용은 "내가 못 고친다"이지 "안 바뀐다"가 아니에요. toList로 만든 copy는 그대로 둘이에요.',
      highlights: [hl(code, 'source += "다"'), hl(code, 'val copy:', 'waiting')],
      view: map({ MutableList: 'active', List: 'target' }, [['MutableList', 'List']], '화살표는 타입의 관계예요. 객체는 하나예요.'),
      predict: { question: 'source에 하나를 더한 뒤 view의 크기는요?', options: ['둘. List는 읽기 전용이에요', '셋. 같은 목록을 보고 있어요'], answer: 1, explain: 'List로 받아도 뒤에 있는 객체는 여전히 고칠 수 있는 목록이에요.' },
    },
  ];
  return { id: 'view', label: '② 읽기 전용과 불변', code: [code], steps };
}

export function build(): SceneData {
  const y = readSceneYml('core-collection-hierarchy');
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: y.model, modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어 (개념 모델)' }],
    verifiedWith: y.verified_with, sources: y.sources,
    scenarios: [climb(), sameObject()],
  };
}
