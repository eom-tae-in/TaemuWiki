// V04 클로저 — 호출 스택과 "함수 밖에 남는 것"을 단계별로 보여준다. 언어 층(개념 모델)과 JVM 층(실제 구현)을 바꿔 볼 수 있다.
import type { MemoryView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, hl, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/functions/Closures.kt';

type Frame = MemoryView['frames'][number];
type Obj = MemoryView['heap'][number];
const mem = (frames: Frame[], heap: Obj[]): MemoryView => ({ type: 'memory', frames, heap });

/** 같은 단계를 두 층으로: 언어 층은 "변수 상자", JVM 층은 Ref.IntRef 객체와 invokedynamic 람다 */
function counterScenario(): Scenario {
  const def = codeBlock(SRC, 'counter');
  const use = codeBlock(SRC, 'counter-usage');
  const varA = (n: number, hi = false): Obj => ({ id: 'A', label: '변수 count', fields: [{ name: '값', value: String(n) }], highlight: hi });
  const varB = (n: number, hi = false): Obj => ({ id: 'B', label: '변수 count', fields: [{ name: '값', value: String(n) }], highlight: hi });
  const lam = (id: string, to: string, hi = false): Obj => ({ id, label: '람다', fields: [{ name: '캡처한 count', value: '', ref: to }], highlight: hi });
  const refA = (n: number, hi = false): Obj => ({ id: 'A', label: 'kotlin.jvm.internal.Ref$IntRef', fields: [{ name: 'element', value: String(n) }], highlight: hi });
  const refB = (n: number, hi = false): Obj => ({ id: 'B', label: 'kotlin.jvm.internal.Ref$IntRef', fields: [{ name: 'element', value: String(n) }], highlight: hi });
  const jl = (id: string, to: string, hi = false): Obj => ({ id, label: 'Function0 (invokedynamic으로 만든 람다 객체)', fields: [{ name: '캡처한 인자', value: '', ref: to }], highlight: hi });
  const demo = (first?: string, second?: string): Frame => ({ name: 'counterDemo()', vars: [{ name: 'first', value: first ? '' : '(아직 없음)', ref: first }, { name: 'second', value: second ? '' : '(아직 없음)', ref: second }] });

  const steps: Step[] = [
    {
      caption: 'counterDemo가 makeCounter()를 불러요.',
      highlights: [hl(use, 'val first = makeCounter()')],
      view: mem([demo()], []),
    },
    {
      caption: 'makeCounter의 프레임이 생기고, 지역 변수 count가 0으로 만들어져요.',
      captions: { jvm: 'count는 int 지역 변수가 아니라 Ref.IntRef 상자 객체로 만들어져요(new Ref$IntRef). 지역 변수 슬롯에는 상자의 참조가 들어가요.' },
      highlights: [hl(def, 'var count = 0'), hl(use, 'val first = makeCounter()', 'waiting')],
      view: mem([{ name: 'makeCounter()', vars: [{ name: 'count', value: '', ref: 'A' }] }, demo()], [varA(0, true)]),
      views: { jvm: mem([{ name: 'makeCounter()', vars: [{ name: 'count (슬롯 0)', value: '', ref: 'A' }] }, demo()], [refA(0, true)]) },
    },
    {
      caption: '람다를 만들어요. 람다는 값 0을 복사하는 것이 아니라 변수 count(A)에 대한 연결을 가져요.',
      captions: { jvm: 'invokedynamic이 상자 A를 인자로 받아 Function0 객체를 만들어요. 람다 본문은 makeCounter$lambda$0(Ref$IntRef)라는 정적 메서드예요.' },
      highlights: [hl(def, 'return {'), hl(use, 'val first = makeCounter()', 'waiting')],
      view: mem([{ name: 'makeCounter()', vars: [{ name: 'count', value: '', ref: 'A' }] }, demo()], [varA(0), lam('λ1', 'A', true)]),
      views: { jvm: mem([{ name: 'makeCounter()', vars: [{ name: 'count (슬롯 0)', value: '', ref: 'A' }] }, demo()], [refA(0), jl('λ1', 'A', true)]) },
    },
    {
      caption: 'makeCounter가 람다를 반환해요. 프레임은 사라지지만 count(A)는 람다 λ1이 붙잡고 있어 남아요.',
      captions: { jvm: '프레임과 슬롯은 사라져요. 상자 A는 힙의 객체이고 λ1이 참조하므로 가비지 컬렉션 대상이 아니에요.' },
      highlights: [hl(use, 'val first = makeCounter()')],
      view: mem([{ name: 'makeCounter()', vars: [{ name: 'count', value: '', ref: 'A' }], leaving: true }, demo('λ1')], [varA(0, true), lam('λ1', 'A')]),
      views: { jvm: mem([{ name: 'makeCounter()', vars: [{ name: 'count (슬롯 0)', value: '', ref: 'A' }], leaving: true }, demo('λ1')], [refA(0, true), jl('λ1', 'A')]) },
      predict: { question: 'makeCounter가 반환하면 count(변수 A)는 어떻게 될까요?', options: ['프레임과 함께 사라져요', '람다가 연결을 가지고 있어 남아요'], answer: 1, explain: '캡처된 변수는 그것을 캡처한 람다가 살아 있는 동안 남아요.' },
    },
    {
      caption: 'makeCounter()를 다시 불러요. 새 프레임, 새 변수 count(B)가 생겨요. A와는 별개예요.',
      captions: { jvm: '두 번째 호출은 새 Ref$IntRef(B)를 만들어요.' },
      highlights: [hl(def, 'var count = 0'), hl(use, 'val second = makeCounter()', 'waiting')],
      view: mem([{ name: 'makeCounter()', vars: [{ name: 'count', value: '', ref: 'B' }] }, demo('λ1')], [varA(0), lam('λ1', 'A'), varB(0, true)]),
      views: { jvm: mem([{ name: 'makeCounter()', vars: [{ name: 'count (슬롯 0)', value: '', ref: 'B' }] }, demo('λ1')], [refA(0), jl('λ1', 'A'), refB(0, true)]) },
    },
    {
      caption: '두 번째 람다 λ2는 B를 캡처한 채 반환돼요.',
      highlights: [hl(use, 'val second = makeCounter()')],
      view: mem([demo('λ1', 'λ2')], [varA(0), lam('λ1', 'A'), varB(0), lam('λ2', 'B', true)]),
      views: { jvm: mem([demo('λ1', 'λ2')], [refA(0), jl('λ1', 'A'), refB(0), jl('λ2', 'B', true)]) },
    },
    {
      caption: 'first()를 부르면 λ1의 본문이 실행되어 A를 1로 올리고 1을 돌려줘요.',
      captions: { jvm: 'λ1.invoke()가 makeCounter$lambda$0(A)를 부르고, A.element를 읽어(getfield) 1을 더해 써요(putfield).' },
      highlights: [hl(def, 'count += 1'), hl(use, 'first(),', 'waiting', 1)],
      view: mem([{ name: '람다 λ1 본문', vars: [{ name: 'count', value: '', ref: 'A' }] }, demo('λ1', 'λ2')], [varA(1, true), lam('λ1', 'A'), varB(0), lam('λ2', 'B')]),
      views: { jvm: mem([{ name: 'makeCounter$lambda$0(Ref$IntRef)', vars: [{ name: '매개변수 (상자)', value: '', ref: 'A' }] }, demo('λ1', 'λ2')], [refA(1, true), jl('λ1', 'A'), refB(0), jl('λ2', 'B')]) },
    },
    {
      caption: 'first()를 한 번 더 부르면 같은 A를 2로 올려요.',
      highlights: [hl(def, 'count += 1'), hl(use, 'first(),', 'waiting', 2)],
      view: mem([{ name: '람다 λ1 본문', vars: [{ name: 'count', value: '', ref: 'A' }] }, demo('λ1', 'λ2')], [varA(2, true), lam('λ1', 'A'), varB(0), lam('λ2', 'B')]),
      views: { jvm: mem([{ name: 'makeCounter$lambda$0(Ref$IntRef)', vars: [{ name: '매개변수 (상자)', value: '', ref: 'A' }] }, demo('λ1', 'λ2')], [refA(2, true), jl('λ1', 'A'), refB(0), jl('λ2', 'B')]) },
    },
    {
      caption: 'second()는 λ2를 통해 B만 올려요. A는 그대로 2예요.',
      highlights: [hl(def, 'count += 1'), hl(use, 'second(),', 'waiting')],
      view: mem([{ name: '람다 λ2 본문', vars: [{ name: 'count', value: '', ref: 'B' }] }, demo('λ1', 'λ2')], [varA(2), lam('λ1', 'A'), varB(1, true), lam('λ2', 'B')]),
      views: { jvm: mem([{ name: 'makeCounter$lambda$0(Ref$IntRef)', vars: [{ name: '매개변수 (상자)', value: '', ref: 'B' }] }, demo('λ1', 'λ2')], [refA(2), jl('λ1', 'A'), refB(1, true), jl('λ2', 'B')]) },
      predict: { question: 'first()를 두 번 부른 뒤 second()는 무엇을 돌려줄까요?', options: ['3', '1'], answer: 1, explain: 'second는 makeCounter를 따로 불러 만든 람다라서 자기만의 count(B)를 캡처했어요.' },
    },
    {
      caption: '결과는 [1, 2, 1]이에요. 두 카운터는 각자의 변수를 가져요.',
      highlights: [hl(use, 'return listOf(')],
      view: mem([demo('λ1', 'λ2')], [varA(2), lam('λ1', 'A'), varB(1), lam('λ2', 'B')]),
      views: { jvm: mem([demo('λ1', 'λ2')], [refA(2), jl('λ1', 'A'), refB(1), jl('λ2', 'B')]) },
    },
  ];
  return { id: 'counter', label: '① 카운터 두 개', code: [def, use], steps };
}

function laterChangesScenario(): Scenario {
  const b = codeBlock(SRC, 'sees-later-changes');
  const frame = (greetMade = true): Frame => ({ name: 'captureSeesLaterChanges()', vars: [{ name: 'log', value: '', ref: 'L' }, { name: 'name', value: '', ref: 'N' }, greetMade ? { name: 'greet', value: '', ref: 'λ' } : { name: 'greet', value: '(아직 없음)' }] });
  const logObj = (items: string[], hi = false): Obj => ({ id: 'L', label: '목록 log', fields: items.map((x, i) => ({ name: String(i), value: x })), highlight: hi, note: items.length ? undefined : '(비어 있음)' });
  const nameVar = (v: string, hi = false): Obj => ({ id: 'N', label: '변수 name', fields: [{ name: '값', value: `"${v}"` }], highlight: hi });
  const lam: Obj = { id: 'λ', label: '람다 greet', fields: [{ name: '캡처한 log', value: '', ref: 'L' }, { name: '캡처한 name', value: '', ref: 'N' }] };
  const jName = (v: string, hi = false): Obj => ({ id: 'N', label: 'kotlin.jvm.internal.Ref$ObjectRef', fields: [{ name: 'element', value: `"${v}"` }], highlight: hi });
  const jLam: Obj = { id: 'λ', label: 'Function0 (invokedynamic)', fields: [{ name: '캡처한 인자 1 (val log → 참조 복사)', value: '', ref: 'L' }, { name: '캡처한 인자 2 (var name → 상자)', value: '', ref: 'N' }] };
  const jLog = (items: string[], hi = false): Obj => ({ ...logObj(items, hi), label: 'java.util.ArrayList' });
  return {
    id: 'later-changes', label: '② 나중에 바뀐 값을 봐요', code: [b],
    steps: [
      { caption: 'name은 "코틀린"으로 시작해요.', highlights: [hl(b, 'var name')], view: mem([frame(false)], [logObj([]), nameVar('코틀린', true)]), views: { jvm: mem([frame(false)], [jLog([]), jName('코틀린', true)]) }, captions: { jvm: 'name은 var이고 인라인이 아닌 람다가 캡처하므로 Ref$ObjectRef 상자에 담겨요(람다가 바꾸는지와 관계없이). 그래서 바깥에서 바꾼 값을 람다가 봐요.' } },
      { caption: '람다 greet가 log와 name을 캡처해요.', highlights: [hl(b, 'val greet')], view: mem([frame()], [logObj([]), nameVar('코틀린'), { ...lam, highlight: true }]), views: { jvm: mem([frame()], [jLog([]), jName('코틀린'), { ...jLam, highlight: true }]) }, captions: { jvm: 'val log는 목록 참조가 그대로, var name은 상자 N이 invokedynamic의 인자로 넘어가요.' } },
      { caption: 'greet()가 지금의 name으로 "안녕, 코틀린"을 기록해요.', highlights: [hl(b, 'greet()', 'active', 1)], view: mem([frame()], [logObj(['안녕, 코틀린'], true), nameVar('코틀린'), lam]), views: { jvm: mem([frame()], [jLog(['안녕, 코틀린'], true), jName('코틀린'), jLam]) } },
      { caption: '바깥에서 name을 "자바"로 바꿔요. 람다를 만든 뒤의 변경이에요.', highlights: [hl(b, 'name = "자바"')], view: mem([frame()], [logObj(['안녕, 코틀린']), nameVar('자바', true), lam]), views: { jvm: mem([frame()], [jLog(['안녕, 코틀린']), jName('자바', true), jLam]) } },
      {
        caption: 'greet()를 다시 부르면 "안녕, 자바"를 기록해요. 람다는 변수를 캡처했기 때문이에요.',
        highlights: [hl(b, 'greet()', 'active', 2)],
        view: mem([frame()], [logObj(['안녕, 코틀린', '안녕, 자바'], true), nameVar('자바'), lam]),
        views: { jvm: mem([frame()], [jLog(['안녕, 코틀린', '안녕, 자바'], true), jName('자바'), jLam]) },
        predict: { question: 'name을 "자바"로 바꾼 뒤 greet()를 다시 부르면?', options: ['안녕, 코틀린', '안녕, 자바'], answer: 1, explain: '람다는 만들 때의 값이 아니라 변수 name 자체를 캡처했어요.' },
      },
    ],
  };
}

export function build(): SceneData {
  const y = readSceneYml('core-closure-capture');
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'mixed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어 (개념 모델)' }, { id: 'jvm', label: 'JVM 구현' }],
    verifiedWith: y.verified_with, sources: y.sources,
    scenarios: [counterScenario(), laterChangesScenario()],
  };
}
