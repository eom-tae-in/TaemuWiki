// V11 타입 계층 — 서브타입 관계를 아래에서 위로 가는 화살표로 그리고, 값이 갈 수 있는 자리를 따라간다 (개념 모델).
import type { GraphView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, diagnosticAt, hl, lineOf, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/types/TypeHierarchy.kt';
const ERR = '_examples/core/src/compileErrors/kotlin/core/types/HierarchyRules.kt';

type NodeState = GraphView['rows'][number][number]['state'];

const ROWS: [string, number][][] = [
  [['Any?', 0.62]],
  [['Any', 0.28], ['Number?', 0.62], ['String?', 0.9]],
  [['Number', 0.12], ['String', 0.42], ['Int?', 0.66]],
  [['Int', 0.07], ['Long', 0.26], ['Nothing?', 0.82]],
  [['Nothing', 0.42]],
];
const EDGES: [string, string][] = [
  ['Any', 'Any?'], ['Number?', 'Any?'], ['String?', 'Any?'],
  ['Number', 'Any'], ['Number', 'Number?'], ['String', 'Any'], ['String', 'String?'], ['Int?', 'Number?'],
  ['Int', 'Number'], ['Int', 'Int?'], ['Long', 'Number'], ['Nothing?', 'Int?'], ['Nothing?', 'String?'],
  ['Nothing', 'Int'], ['Nothing', 'Long'], ['Nothing', 'String'], ['Nothing', 'Nothing?'],
];

function map(states: Record<string, NodeState>, path: [string, string][] = [], note?: string): GraphView {
  for (const [from, to] of path) if (!EDGES.some(([a, b]) => a === from && b === to)) throw new Error(`지도에 없는 길: ${from} → ${to}`);
  return {
    type: 'graph',
    title: '위로 갈 수 있는 길 (서브타입 → 상위 타입)',
    rows: ROWS.map((row) => row.map(([id, x]) => ({ id, label: id, x, state: states[id] }))),
    edges: EDGES.map(([from, to]) => ({ from, to, state: path.some(([a, b]) => a === from && b === to) ? 'path' : undefined })),
    note,
  };
}

function climbScenario(): Scenario {
  const any = codeBlock(SRC, 'any');
  const sub = codeBlock(SRC, 'subtype-not-subclass');
  const err = codeBlock(ERR, 'hierarchy-rules');
  const nullError = diagnosticAt(ERR, lineOf(err, 'val something: Any'));
  const longError = diagnosticAt(ERR, lineOf(err, 'val big: Long'));
  const steps: Step[] = [
    { caption: '화살표는 "이 타입의 값을 저 자리에 쓸 수 있다"는 뜻이에요. 맨 위는 Any?, 맨 아래는 Nothing이에요.', highlights: [], view: map({}) },
    {
      caption: '숫자 1의 타입은 Int예요. Number를 지나 Any, 그리고 Any?까지 올라갈 수 있어요. 그래서 List<Any?>에 담겨요.',
      highlights: [hl(any, 'val mixedBag')],
      view: map({ Int: 'active', Number: 'path', Any: 'path', 'Any?': 'target' }, [['Int', 'Number'], ['Number', 'Any'], ['Any', 'Any?']]),
    },
    {
      caption: 'String은 String?의 자리에 들어가요. 클래스는 하나지만 타입은 둘이고, null을 허락하는 쪽이 위예요.',
      highlights: [hl(sub, 'lengthOrZero(name)')],
      view: map({ String: 'active', 'String?': 'target' }, [['String', 'String?']]),
      predict: { question: 'String?를 받는 함수에 String을 넣을 수 있을까요?', options: ['안 돼요. 다른 타입이에요', '돼요. String에서 String?로 가는 길이 있어요'], answer: 1, explain: 'null일 수도 있는 자리에 null이 아닌 값을 넣는 것은 늘 안전해요.' },
    },
    {
      caption: `거꾸로 내려갈 수는 없어요. Any?의 값은 null일 수 있어서 Any 자리에 들어가지 못해요. 실제 오류: ${nullError.name} — ${nullError.message}`,
      highlights: [hl(err, 'val something: Any', 'error')],
      view: map({ 'Any?': 'active', Any: 'blocked' }, [], 'Any?에서 Any로 가는 화살표는 없어요.'),
    },
    {
      caption: `Int에서 Long으로 가는 길도 없어요. 두 타입은 Number 아래에 나란히 있어요. 실제 오류: ${longError.name} — ${longError.message}`,
      highlights: [hl(err, 'val big: Long', 'error')],
      view: map({ Int: 'active', Long: 'blocked', Number: 'path' }, [['Int', 'Number']], '옆으로 가는 화살표는 없어요. toLong()은 길을 가는 것이 아니라 새 값을 만드는 일이에요.'),
      predict: { question: 'Int를 Long 자리에 그대로 넣을 수 있을까요?', options: ['Long이 더 크니까 돼요', '안 돼요. 나란히 있는 타입이에요'], answer: 1, explain: '담을 수 있는 수의 크기와 서브타입 관계는 다른 이야기예요. 코틀린은 변환을 적게 해요.' },
    },
  ];
  return { id: 'climb', label: '① 위로 올라가기', code: [any, sub, err], steps };
}

function nothingScenario(): Scenario {
  const nothing = codeBlock(SRC, 'nothing');
  const everywhere = codeBlock(SRC, 'nothing-fits-everywhere');
  const steps: Step[] = [
    { caption: 'fail은 예외를 던지고 돌아오지 않아요. 결과의 타입은 Nothing, 지도의 맨 아래예요. 이 타입의 값은 세상에 하나도 없어요.', highlights: [hl(nothing, 'fun fail')], view: map({ Nothing: 'active' }) },
    {
      caption: 'text ?: fail(…)에서 왼쪽은 String, 오른쪽은 Nothing이에요. Nothing에서 String으로 가는 길이 있어서 전체가 String이 돼요.',
      highlights: [hl(nothing, 'val value: String')],
      view: map({ Nothing: 'active', String: 'target' }, [['Nothing', 'String']]),
      predict: { question: 'text ?: fail("…")의 타입은 무엇일까요?', options: ['Any', 'String?', 'String'], answer: 2, explain: 'null이면 fail이 돌아오지 않으니, 값이 나왔다면 String이에요.' },
    },
    { caption: '같은 fail을 Int가 필요한 자리에도 써요. Nothing은 Int 아래에도 있어요. 함수 하나가 어느 자리에나 들어가요.', highlights: [hl(nothing, 'return value.toIntOrNull()')], view: map({ Nothing: 'active', Int: 'target' }, [['Nothing', 'Int']]) },
    {
      caption: 'null의 타입은 Nothing?예요. 위로 가면 Int?와 String?에 닿지만 Int나 String으로 가는 길은 없어요. null을 담으려면 물음표가 필요한 이유예요.',
      highlights: [hl(everywhere, 'val missing: String? = null')],
      view: map({ 'Nothing?': 'active', 'Int?': 'path', 'String?': 'target' }, [['Nothing?', 'String?'], ['Nothing?', 'Int?']]),
      predict: { question: 'null을 넣을 수 있는 자리는 어디일까요?', options: ['String과 Int', 'String?와 Int?', '아무 데나'], answer: 1, explain: 'Nothing?에서 위로 가는 화살표는 물음표가 붙은 타입에만 이어져요.' },
    },
  ];
  return { id: 'nothing', label: '② 맨 아래의 Nothing', code: [nothing, everywhere], steps };
}

function meetScenario(): Scenario {
  const common = codeBlock(SRC, 'common-supertype');
  const steps: Step[] = [
    { caption: 'if의 두 갈래가 모두 Int예요. 만나는 자리도 Int예요.', highlights: [hl(common, 'val sameKind')], view: map({ Int: 'target' }) },
    {
      caption: '한쪽은 Int, 한쪽은 null(Nothing?)이에요. 둘 다 올라갈 수 있는 가장 가까운 자리는 Int?예요.',
      highlights: [hl(common, 'val withNull')],
      view: map({ Int: 'active', 'Nothing?': 'active', 'Int?': 'target' }, [['Int', 'Int?'], ['Nothing?', 'Int?']]),
      predict: { question: 'if (flag) 1 else null의 타입은 무엇일까요?', options: ['Int', 'Int?', 'Any?'], answer: 1, explain: 'Any?에도 둘 다 들어가지만, 컴파일러는 가장 가까운 자리를 골라요.' },
    },
    { caption: 'error("끝")의 타입은 Nothing이에요. Nothing은 이미 Int 아래에 있으니 만나는 자리는 Int 그대로예요.', highlights: [hl(common, 'val withThrow')], view: map({ Nothing: 'active', Int: 'target' }, [['Nothing', 'Int']]) },
    {
      caption: 'Int와 String은 이 지도에서 Any까지 올라가야 만나요. 실제 컴파일러는 둘이 함께 가진 성질(비교할 수 있음 등)까지 기억하지만, 숫자로도 글자로도 바로 쓸 수 없다는 점은 같아요.',
      highlights: [hl(common, 'val mixed')],
      view: map({ Int: 'active', String: 'active', Number: 'path', Any: 'target' }, [['Int', 'Number'], ['Number', 'Any'], ['String', 'Any']]),
    },
  ];
  return { id: 'meet', label: '③ 갈래가 만나는 자리', code: [common], steps };
}

export function build(): SceneData {
  const y = readSceneYml('core-type-hierarchy');
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'concept', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어 (개념 모델)' }],
    verifiedWith: y.verified_with, sources: y.sources,
    scenarios: [climbScenario(), nothingScenario(), meetScenario()],
  };
}
