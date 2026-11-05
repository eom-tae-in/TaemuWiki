// V01 변수와 객체 참조 — 호출 스택의 프레임과 힙의 객체, 그 사이의 참조를 단계별로 보여준다 (개념 모델).
import type { MemoryView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, diagnosticAt, hl, lineOf, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/foundations/memory/VariablesAndMemory.kt';
const ERR = '_examples/core/src/compileErrors/kotlin/core/foundations/ValReassignment.kt';

type Frame = MemoryView['frames'][number];
type Obj = MemoryView['heap'][number];
const mem = (frames: Frame[], heap: Obj[] = []): MemoryView => ({ type: 'memory', frames, heap });
const v = (name: string, value: string, ref?: string) => ({ name, value, ref });
const box = (id: string, count: number, hi = false, note?: string): Obj => ({ id, label: 'Box 객체', fields: [{ name: 'count', value: String(count) }], highlight: hi, note });

function framesScenario(): Scenario {
  const b = codeBlock(SRC, 'frames');
  const total = (a = '(아직 없음)', bb = '(아직 없음)'): Frame => ({ name: 'totalArea()', vars: [v('a', a), v('b', bb)] });
  const areaF = (w: number, h: number, result?: number, leaving = false): Frame => ({
    name: `area(${w}, ${h})`, leaving,
    vars: [v('width', String(w)), v('height', String(h)), v('result', result === undefined ? '(아직 없음)' : String(result))],
  });
  const steps: Step[] = [
    { caption: 'totalArea()가 시작돼요. 호출 스택에 totalArea의 프레임이 생기고, 지역 변수 a와 b의 자리가 있어요.', highlights: [hl(b, 'fun totalArea')], view: mem([total()]) },
    { caption: 'area(2, 3)을 불러요. totalArea의 프레임 위에 area의 새 프레임이 쌓이고, 매개변수 width=2, height=3이 들어가요.', highlights: [hl(b, 'fun area'), hl(b, 'val a = area(2, 3)', 'waiting')], view: mem([areaF(2, 3), total()]) },
    { caption: 'area의 지역 변수 result에 6이 들어가요. 이 result는 area의 프레임 안에만 있어요.', highlights: [hl(b, 'val result'), hl(b, 'val a = area(2, 3)', 'waiting')], view: mem([areaF(2, 3, 6), total()]) },
    { caption: 'area가 6을 돌려주고 끝나요. area의 프레임은 사라지고, 돌려받은 값 6이 a에 들어가요.', highlights: [hl(b, 'val a = area(2, 3)')], view: mem([areaF(2, 3, 6, true), total('6')]) },
    {
      caption: 'area(4, 5)를 불러요. 앞의 프레임과는 다른, 새 프레임이 생겨요. result도 새로 생겨요.',
      highlights: [hl(b, 'fun area'), hl(b, 'val b = area(4, 5)', 'waiting')],
      view: mem([areaF(4, 5), total('6')]),
      predict: { question: '두 번째 area 호출에서 result는 처음에 무엇일까요?', options: ['첫 번째 호출의 6이 남아 있어요', '아직 없어요. 새 프레임의 새 변수예요'], answer: 1, explain: '지역 변수는 호출마다 새 프레임에 새로 생겨요. 첫 번째 호출의 프레임은 이미 사라졌어요.' },
    },
    { caption: 'result에 20이 들어가요.', highlights: [hl(b, 'val result'), hl(b, 'val b = area(4, 5)', 'waiting')], view: mem([areaF(4, 5, 20), total('6')]) },
    { caption: 'area가 20을 돌려주고 프레임이 사라져요. b에 20이 들어가요.', highlights: [hl(b, 'val b = area(4, 5)')], view: mem([areaF(4, 5, 20, true), total('6', '20')]) },
    { caption: 'totalArea가 a + b = 26을 돌려주고, totalArea의 프레임도 사라져요.', highlights: [hl(b, 'return a + b')], view: mem([{ ...total('6', '20'), leaving: true }]) },
  ];
  return { id: 'frames', label: '① 함수 호출과 프레임', code: [b], steps };
}

function heapScenario(): Scenario {
  const b = codeBlock(SRC, 'heap');
  const use = (ref?: string): Frame => ({ name: 'useBox()', vars: [ref ? v('mine', '', ref) : v('mine', '(아직 없음)')] });
  const steps: Step[] = [
    { caption: 'useBox()가 시작되고 makeBox()를 불러요.', highlights: [hl(b, 'val mine = makeBox()')], view: mem([use()]) },
    { caption: 'Box(1)로 객체를 만들어요. 객체는 프레임 밖(힙)에 생기고, 변수 box에는 그 객체로 가는 참조(화살표)가 들어가요.', highlights: [hl(b, 'val box = Box(1)'), hl(b, 'val mine = makeBox()', 'waiting')], view: mem([{ name: 'makeBox()', vars: [v('box', '', 'B')] }, use()], [box('B', 1, true)]) },
    {
      caption: 'makeBox가 box의 참조를 돌려주고 끝나요. makeBox의 프레임은 사라지지만, mine이 같은 객체를 가리키므로 객체는 남아요.',
      highlights: [hl(b, 'return box'), hl(b, 'val mine = makeBox()')],
      view: mem([{ name: 'makeBox()', vars: [v('box', '', 'B')], leaving: true }, use('B')], [box('B', 1, true)]),
      predict: { question: 'makeBox가 끝나면 Box 객체는 어떻게 될까요?', options: ['makeBox의 프레임과 함께 사라져요', 'mine이 가리키고 있어서 남아요'], answer: 1, explain: '프레임에 있던 것은 객체가 아니라 객체로 가는 참조예요. 참조를 돌려받은 mine이 객체를 계속 가리켜요.' },
    },
    { caption: 'mine.count += 1로 객체의 count를 2로 바꿔요. 바뀌는 것은 힙의 객체예요.', highlights: [hl(b, 'mine.count += 1')], view: mem([use('B')], [box('B', 2, true)]) },
    { caption: 'mine.count인 2를 돌려줘요. useBox가 끝나 이 객체를 가리키는 참조가 하나도 남지 않으면, 객체는 나중에 정리될 수 있어요(가비지 컬렉션).', highlights: [hl(b, 'return mine.count')], view: mem([{ ...use('B'), leaving: true }], [box('B', 2, false, '가리키는 참조가 없어지면 정리 대상')]) },
  ];
  return { id: 'heap', label: '② 객체는 프레임 밖에', code: [b], steps };
}

function aliasScenario(): Scenario {
  const b = codeBlock(SRC, 'alias');
  const f = (first?: string, second?: string): Frame => ({ name: 'sharedReference()', vars: [first ? v('first', '', first) : v('first', '(아직 없음)'), second ? v('second', '', second) : v('second', '(아직 없음)')] });
  const steps: Step[] = [
    { caption: 'Box(10)을 만들고 first가 그 객체를 가리켜요.', highlights: [hl(b, 'val first = Box(10)')], view: mem([f('B')], [box('B', 10, true)]) },
    { caption: 'second = first는 객체를 복사하지 않아요. 같은 객체로 가는 참조가 하나 더 생겨요. 화살표 두 개가 한 객체를 가리켜요.', highlights: [hl(b, 'val second = first')], view: mem([f('B', 'B')], [box('B', 10, true)]) },
    {
      caption: 'second.count = 99로 객체를 바꿔요.',
      highlights: [hl(b, 'second.count = 99')],
      view: mem([f('B', 'B')], [box('B', 99, true)]),
      predict: { question: 'second.count를 99로 바꾼 뒤 first.count는 얼마일까요?', options: ['10', '99'], answer: 1, explain: 'first와 second는 같은 객체를 가리켜요. 객체가 하나뿐이므로 어느 이름으로 보든 99예요.' },
    },
    { caption: 'first.count와 second.count는 둘 다 99예요. 이름은 둘, 객체는 하나예요.', highlights: [hl(b, 'return listOf(first.count, second.count)')], view: mem([f('B', 'B')], [box('B', 99)]) },
  ];
  return { id: 'alias', label: '③ 두 변수, 한 객체', code: [b], steps };
}

function valScenario(): Scenario {
  const b = codeBlock(SRC, 'val-reference');
  const e = codeBlock(ERR, 'val-reassignment');
  const f = (ref = 'B'): Frame => ({ name: 'valFixesOnlyTheReference()', vars: [v('box (val)', '', ref)] });
  const d = diagnosticAt(ERR, lineOf(e, 'counter = Counter(3)'));
  const steps: Step[] = [
    { caption: 'val box가 Box(1) 객체를 가리켜요. val은 "box가 이 객체를 가리킨다"는 연결을 고정해요.', highlights: [hl(b, 'val box = Box(1)')], view: mem([f()], [box('B', 1, true)]) },
    {
      caption: 'box.count = 5는 돼요. 화살표는 그대로이고, 화살표 끝의 객체 내용만 바뀌어요.',
      highlights: [hl(b, 'box.count = 5')],
      view: mem([f()], [box('B', 5, true)]),
      predict: { question: 'box는 val인데, box.count = 5는 컴파일될까요?', options: ['안 돼요. val이니까요', '돼요. val은 참조만 고정해요'], answer: 1, explain: 'val이 막는 것은 box에 다른 참조를 다시 넣는 것이에요. box가 가리키는 객체의 프로퍼티(count는 var)를 바꾸는 것은 막지 않아요.' },
    },
    {
      caption: `반면 val 변수에 다른 객체의 참조를 다시 넣으려고 하면 컴파일러가 거부해요. 실제 오류: ${d.name} — ${d.message}`,
      highlights: [hl(e, 'counter = Counter(3)', 'error')],
      view: mem([{ name: 'reassignVal()', vars: [v('counter (val)', '', 'C')] }], [{ id: 'C', label: 'Counter 객체', fields: [{ name: 'count', value: '2' }], highlight: true, note: '다른 객체로 화살표를 옮길 수 없어요' }]),
    },
  ];
  return { id: 'val', label: '④ val이 고정하는 것', note: '마지막 단계의 코드는 컴파일되지 않아요. 오류는 실제 컴파일 결과예요.', code: [b, e], steps };
}

export function build(): SceneData {
  const y = readSceneYml('found-references');
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'concept', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어 (개념 모델)' }],
    verifiedWith: y.verified_with, sources: y.sources,
    scenarios: [framesScenario(), heapScenario(), aliasScenario(), valScenario()],
  };
}
