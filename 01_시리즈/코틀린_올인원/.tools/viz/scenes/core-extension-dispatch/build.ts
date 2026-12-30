// V07 확장 함수 — 부르는 줄마다 "누가, 언제, 무엇을 보고" 함수를 골랐는지 표로 보여준다.
// 결과 값은 ExtensionsTest.functions가 확인하는 실행 결과와 같다.
import type { SceneData, Scenario, TypesView } from '../../engine/types.ts';
import { codeBlock, hl, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/extensions/ExtensionFunctions.kt';

const table = (declared: string, actual: string, chosen: string, result: string): TypesView => ({
  type: 'types',
  caption: '이 줄에서 고른 함수',
  columns: ['무엇', '값', '언제 아나'],
  changedLabel: '정해짐',
  rows: [
    { name: '선언된 타입', type: declared, note: '컴파일할 때 아는 것' },
    { name: '실제 객체', type: actual, note: '실행할 때 아는 것' },
    { name: '고른 함수', type: chosen, changed: chosen !== '?' },
    { name: '결과', type: result, changed: result !== '?' },
  ],
});

function dispatch(): Scenario {
  const code = codeBlock(SRC, 'static-dispatch');
  return {
    id: 'dispatch',
    label: '① 확장은 선언된 타입으로',
    code: [code],
    steps: [
      {
        caption: 'Square 객체 하나를 두 변수로 가리켜요. square는 Square로, shape는 Shape로 선언했어요. 객체는 하나예요.',
        highlights: [hl(code, 'val square: Square'), hl(code, 'val shape: Shape')],
        view: table('Square / Shape', 'Square', '?', '?'),
      },
      {
        caption: 'square.label()이에요. 선언된 타입이 Square라서 Square.label()을 골라요.',
        highlights: [hl(code, 'square.label()'), hl(code, 'fun Square.label()', 'waiting')],
        view: table('Square', 'Square', '확장 Square.label()', '"정사각형"'),
      },
      {
        caption: 'shape.label()이에요. 객체는 정사각형이지만 변수가 Shape로 선언돼 있어서 Shape.label()을 골라요.',
        highlights: [hl(code, 'shape.label()'), hl(code, 'fun Shape.label()', 'waiting')],
        view: table('Shape', 'Square', '확장 Shape.label()', '"도형"'),
        predict: {
          question: 'shape가 가리키는 것은 Square 객체예요. shape.label()의 결과는?',
          options: ['"정사각형". 실제 객체가 Square니까요', '"도형". 변수가 Shape로 선언됐으니까요'],
          answer: 1,
          explain: '확장 함수는 컴파일할 때 골라요. 그때 아는 것은 선언된 타입뿐이에요.',
        },
      },
      {
        caption: 'shape.area()는 멤버 함수예요. 실행할 때 실제 객체를 보고 Square의 것을 불러요. 결과는 9예요.',
        highlights: [hl(code, '"${shape.area()}"'), hl(code, 'override fun area()', 'waiting')],
        view: table('Shape', 'Square', '멤버 Square.area()', '9'),
        predict: {
          question: '이번에는 멤버 함수 shape.area()예요. 결과는?',
          options: ['0. Shape의 것이 불려요', '9. Square의 것이 불려요'],
          answer: 1,
          explain: '오버라이드한 멤버는 실행할 때 실제 객체를 보고 골라요. 확장 함수와 다른 점이에요.',
        },
      },
    ],
  };
}

function memberWins(): Scenario {
  const code = codeBlock(SRC, 'member-wins');
  return {
    id: 'member-wins',
    label: '② 멤버가 이겨요',
    code: [code],
    steps: [
      {
        caption: 'Ticket에는 멤버 total()이 있고, 같은 모양의 확장 total()과 인자를 받는 확장 total(count)도 있어요.',
        highlights: [hl(code, 'fun total(): Int = price'), hl(code, 'fun Ticket.total(): Int'), hl(code, 'fun Ticket.total(count')],
        view: table('Ticket', 'Ticket', '?', '?'),
      },
      {
        caption: 'total()에 맞는 것이 둘이면 멤버가 이겨요. 확장은 불릴 길이 없어서 컴파일러가 경고해요.',
        highlights: [hl(code, 'fun memberWinsExample()'), hl(code, 'fun total(): Int = price', 'waiting')],
        view: table('Ticket', 'Ticket', '멤버 total()', '10'),
        predict: {
          question: 'Ticket(10).total()의 결과는?',
          options: ['10. 멤버가 불려요', '1000. 나중에 만든 확장이 불려요'],
          answer: 0,
          explain: '이름과 인자가 같으면 멤버가 이겨요. 확장으로는 남의 클래스의 동작을 바꿀 수 없어요.',
        },
      },
      {
        caption: 'total(3)에 맞는 멤버는 없어요. 그래서 확장 total(count)이 불려요. 결과는 30이에요.',
        highlights: [hl(code, 'fun memberWinsExample()'), hl(code, 'fun Ticket.total(count', 'waiting')],
        view: table('Ticket', 'Ticket', '확장 total(count)', '30'),
      },
    ],
  };
}

export function build(): SceneData {
  const y = readSceneYml('core-extension-dispatch');
  return {
    id: y.id,
    code: y.code,
    title: y.title,
    kind: y.kind,
    learningGoal: y.learning_goal.trim(),
    model: y.model,
    modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어' }],
    scenarios: [dispatch(), memberWins()],
    verifiedWith: y.verified_with,
    sources: y.sources,
  };
}
