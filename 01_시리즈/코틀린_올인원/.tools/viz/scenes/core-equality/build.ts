// V03 ==와 === — 객체 비교를 변수·객체 그림으로 보여주고, JVM 층에서 박싱이 ===의 답을 바꾸는 모습을 보여준다.
import type { MemoryView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, hl, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/types/Equality.kt';

type Obj = MemoryView['heap'][number];
const mem = (name: string, vars: [string, string?, string?][], heap: Obj[]): MemoryView => ({
  type: 'memory',
  frames: [{ name, vars: vars.map(([v, ref, value]) => ({ name: v, value: value ?? (ref ? '' : '(아직 없음)'), ref })) }],
  heap,
});
const coupon = (id: string, hi = false, note?: string): Obj => ({ id, label: 'Coupon 객체', fields: [{ name: 'code', value: '"WINTER"' }], highlight: hi, note });
const point = (id: string, hi = false, note?: string): Obj => ({ id, label: 'Point 객체', fields: [{ name: 'x', value: '1' }, { name: 'y', value: '2' }], highlight: hi, note });

function couponScenario(): Scenario {
  const b = codeBlock(SRC, 'two-questions');
  const f = 'twoQuestions()';
  const all: [string, string][] = [['first', 'A'], ['sameObject', 'A'], ['sameCode', 'B']];
  const steps: Step[] = [
    { caption: '쿠폰 객체 A를 만들고 first가 가리켜요.', highlights: [hl(b, 'val first')], view: mem(f, [['first', 'A'], ['sameObject'], ['sameCode']], [coupon('A', true)]) },
    { caption: 'sameObject는 같은 객체 A를 가리켜요. 이름이 둘, 객체는 하나예요.', highlights: [hl(b, 'val sameObject')], view: mem(f, [['first', 'A'], ['sameObject', 'A'], ['sameCode']], [coupon('A', true)]) },
    { caption: 'sameCode는 글자가 같은 새 객체 B를 가리켜요.', highlights: [hl(b, 'val sameCode')], view: mem(f, all, [coupon('A'), coupon('B', true)]) },
    { caption: 'first === sameObject는 "같은 객체인가?"를 물어요. 화살표 둘이 모두 A로 가니 참이에요. first == sameObject도 참이에요.', highlights: [hl(b, 'return listOf')], view: mem(f, all, [coupon('A', true, 'first와 sameObject가 함께 가리켜요'), coupon('B')]) },
    {
      caption: 'first == sameCode는 거짓이에요. Coupon은 equals를 따로 정하지 않아서, Any에게서 물려받은 equals가 "같은 객체인가?"로 답해요.',
      highlights: [hl(b, 'class Coupon'), hl(b, 'return listOf')],
      view: mem(f, all, [coupon('A', true), coupon('B', true, '내용은 같지만 다른 객체')]),
      predict: { question: '코드가 똑같은 두 쿠폰을 ==로 비교하면?', options: ['참. 내용이 같으니까요', '거짓. equals를 정하지 않았으니까요'], answer: 1, explain: '==는 equals를 불러요. 무엇을 같다고 볼지는 클래스가 정하고, 정하지 않으면 같은 객체일 때만 참이에요.' },
    },
  ];
  return { id: 'coupon', label: '① equals를 정하지 않은 클래스', code: [b], steps };
}

function pointScenario(): Scenario {
  const b = codeBlock(SRC, 'with-equals');
  const f = 'Point(1, 2) == Point(1, 2)';
  const vars: [string, string][] = [['this', 'A'], ['other', 'B']];
  const steps: Step[] = [
    { caption: '좌표가 같은 Point 객체 두 개를 ==로 비교해요. a == b는 a.equals(b)를 부르는 것과 같아요(a가 null이 아닐 때).', highlights: [hl(b, 'override fun equals')], view: mem(f, vars, [point('A'), point('B')]) },
    { caption: '먼저 같은 객체인지 봐요. 같은 객체라면 내용을 볼 필요가 없어요. 여기서는 A와 B가 달라서 다음 줄로 가요.', highlights: [hl(b, 'if (this === other)')], view: mem(f, vars, [point('A', true), point('B', true, 'A와 다른 객체')]) },
    { caption: 'other가 Point인지 확인해요. 다른 종류라면 거짓이에요. 확인한 뒤에는 other의 x와 y를 볼 수 있어요.', highlights: [hl(b, 'if (other !is Point)')], view: mem(f, vars, [point('A'), point('B', true, 'Point가 맞아요')]) },
    {
      caption: 'x끼리, y끼리 비교해서 모두 같으니 참이에요. 객체는 둘이지만 이 클래스는 "좌표가 같으면 같다"고 정했어요.',
      highlights: [hl(b, 'return x == other.x')],
      view: mem(f, vars, [point('A', true), point('B', true)]),
      predict: { question: 'Point(1, 2) == Point(1, 2)와 Point(1, 2) === Point(1, 2)의 답은?', options: ['둘 다 참', '참, 거짓', '둘 다 거짓'], answer: 1, explain: '==는 우리가 정한 equals를 따르고, ===는 정할 수 없어요. 객체가 둘이면 거짓이에요.' },
    },
  ];
  return { id: 'point', label: '② equals를 정한 클래스', code: [b], steps };
}

function boxedScenario(): Scenario {
  const b = codeBlock(SRC, 'boxed');
  const boxed = (id: string, n: number, note?: string): Obj => ({ id, label: 'java.lang.Integer 객체', fields: [{ name: 'value', value: String(n) }], highlight: true, note });
  const name = (n: number) => `boxedIdentity(${n})`;
  const plain = (n: number): MemoryView => mem(name(n), [['number', undefined, String(n)], ['first', undefined, String(n)], ['second', undefined, String(n)]], []);
  const steps: Step[] = [
    {
      caption: '언어의 눈으로 보면 first와 second는 둘 다 정수 100이에요. ==의 답은 참이에요.',
      captions: { jvm: 'JVM에서 Any 자리에 들어가는 숫자는 Integer 객체로 감싸져요. 100처럼 작은 수(-128~127)는 미리 만들어 둔 객체를 함께 써요. 그래서 화살표 둘이 같은 객체로 가요.' },
      highlights: [hl(b, 'val first: Any'), hl(b, 'val second: Any')],
      view: plain(100),
      views: { jvm: mem(name(100), [['number', undefined, '100'], ['first', 'C'], ['second', 'C']], [boxed('C', 100, '미리 만들어 둔 객체')]) },
    },
    {
      caption: '10,000도 마찬가지로 둘 다 정수 10,000이고, ==의 답은 참이에요. 그런데 숫자를 ===로 비교한 답은 언어가 약속하지 않아요. 층을 JVM으로 바꿔 보세요.',
      captions: { jvm: '10,000은 미리 만들어 둔 범위 밖이라 감쌀 때마다 새 객체가 생겨요. ==는 값을 비교해서 참, ===는 다른 객체라 거짓이에요.' },
      highlights: [hl(b, 'return (first == second)')],
      view: plain(10_000),
      views: { jvm: mem(name(10_000), [['number', undefined, '10000'], ['first', 'D'], ['second', 'E']], [boxed('D', 10_000), boxed('E', 10_000, 'D와 다른 객체')]) },
      predict: { question: 'JVM에서 boxedIdentity(10_000)의 결과는?', options: ['(true, true)', '(true, false)', '(false, false)'], answer: 1, explain: '값은 같으니 ==는 참이고, 상자가 둘이라 ===는 거짓이에요. 100에서는 (true, true)였어요. 숫자는 ==로 비교해요.' },
    },
  ];
  return { id: 'boxed', label: '③ 상자에 담긴 숫자', note: '위의 "층"에서 JVM을 고르면 실제로 만들어지는 객체를 볼 수 있어요.', code: [b], steps };
}

export function build(): SceneData {
  const y = readSceneYml('core-equality');
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'mixed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어 (개념 모델)' }, { id: 'jvm', label: 'JVM (실제 구현)' }],
    verifiedWith: y.verified_with, sources: y.sources,
    scenarios: [couponScenario(), pointScenario(), boxedScenario()],
  };
}
