// V05 고차 함수 — 람다를 "넘기는 줄"과 "부르는 줄"이 다르다는 것을 호출 스택으로 보여준다.
// 기록(log)의 순서는 FunctionsTest.higherOrder가 확인하는 실행 결과와 같다.
import type { MemoryView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, hl, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/functions/HigherOrder.kt';

type Frame = MemoryView['frames'][number];
type Obj = MemoryView['heap'][number];
const mem = (frames: Frame[], heap: Obj[]): MemoryView => ({ type: 'memory', frames, heap });

const logBox = (lines: string[], highlight = false): Obj => ({
  id: 'log',
  label: '기록 (log)',
  fields: lines.length ? lines.map((text, i) => ({ name: String(i + 1), value: text })) : [{ name: '-', value: '(아직 없음)' }],
  highlight,
});

function callNow(): Scenario {
  const code = codeBlock(SRC, 'call-now');
  const lambda = (highlight = false): Obj => ({ id: 'λ', label: '람다', fields: [{ name: '할 일', value: '간 맞추기, "매콤한 …" 돌려주기' }], highlight });
  const dinner = (dish = '(아직 없음)'): Frame => ({ name: 'dinner()', vars: [{ name: 'log', value: '', ref: 'log' }, { name: 'dish', value: dish }] });
  const cook = (seasoned?: string, leaving = false): Frame => ({
    name: 'cook()',
    vars: [{ name: 'menu', value: '"볶음밥"' }, { name: 'season', value: '', ref: 'λ' }, ...(seasoned ? [{ name: 'seasoned', value: seasoned }] : [])],
    leaving,
  });
  const body = (leaving = false): Frame => ({ name: '람다 λ 본문', vars: [{ name: 'menu', value: '"볶음밥"' }], leaving });
  const callLine = hl(code, 'val dish = cook(', 'waiting');
  const invokeLine = hl(code, 'val seasoned = season(menu)', 'waiting');

  const steps: Step[] = [
    {
      caption: 'dinner가 시작되고, 기록을 담을 빈 목록을 만들어요.',
      highlights: [hl(code, 'val log = mutableListOf<String>()')],
      view: mem([dinner()], [logBox([])]),
    },
    {
      caption: 'cook에 넘길 람다 값을 만들어요. 중괄호 안의 코드는 아직 한 줄도 실행되지 않았어요.',
      highlights: [hl(code, 'val dish = cook(')],
      view: mem([dinner()], [logBox([]), lambda(true)]),
    },
    {
      caption: 'cook이 불려 새 프레임이 쌓여요. 매개변수 season이 람다를 가리켜요. 여전히 넘겨받기만 했어요.',
      highlights: [hl(code, 'fun cook('), callLine],
      view: mem([cook(), dinner()], [logBox([]), lambda()]),
    },
    {
      caption: 'cook의 첫 줄이 실행돼 "볶음밥 볶기"가 기록돼요. 람다보다 cook의 일이 먼저예요.',
      highlights: [hl(code, 'log += "$menu 볶기"'), callLine],
      view: mem([cook(), dinner()], [logBox(['볶음밥 볶기'], true), lambda()]),
      predict: {
        question: '가장 먼저 기록되는 말은 무엇일까요?',
        options: ['간 맞추기 (람다 안의 첫 줄)', '볶음밥 볶기 (cook의 첫 줄)'],
        answer: 1,
        explain: '람다는 넘겨졌을 뿐이에요. cook이 season(menu)를 부르기 전까지는 실행되지 않아요.',
      },
    },
    {
      caption: 'season(menu)를 만나 비로소 람다의 본문이 실행돼요. 람다의 프레임은 dinner가 아니라 cook 위에 쌓여요.',
      highlights: [hl(code, 'log += "간 맞추기"'), invokeLine, callLine],
      view: mem([body(), cook(), dinner()], [logBox(['볶음밥 볶기', '간 맞추기'], true), lambda(true)]),
    },
    {
      caption: '람다의 마지막 식 "매콤한 볶음밥"이 람다를 부른 자리, 곧 cook으로 돌아가요.',
      highlights: [hl(code, '"매콤한 $menu"'), invokeLine, callLine],
      view: mem([body(true), cook('"매콤한 볶음밥"'), dinner()], [logBox(['볶음밥 볶기', '간 맞추기']), lambda()]),
      predict: {
        question: '람다가 끝나면 어디로 돌아갈까요?',
        options: ['람다를 쓴 dinner', '람다를 부른 cook'],
        answer: 1,
        explain: '함수는 자기를 부른 곳으로 돌아가요. 람다를 쓴 곳과 부른 곳은 다를 수 있어요.',
      },
    },
    {
      caption: 'cook이 나머지 일을 해요. "그릇에 담기"가 기록돼요.',
      highlights: [hl(code, 'log += "그릇에 담기"'), callLine],
      view: mem([cook('"매콤한 볶음밥"'), dinner()], [logBox(['볶음밥 볶기', '간 맞추기', '그릇에 담기'], true), lambda()]),
    },
    {
      caption: 'cook이 끝나 결과가 dish에 담기고, 마지막 기록이 남아요. 람다는 앞뒤가 정해진 자리에서 한 번 실행됐어요.',
      highlights: [hl(code, 'log += "완성: $dish"')],
      view: mem([dinner('"매콤한 볶음밥"')], [logBox(['볶음밥 볶기', '간 맞추기', '그릇에 담기', '완성: 매콤한 볶음밥'], true)]),
    },
  ];
  return { id: 'now', label: '받아서 바로 부르기', code: [code], steps };
}

function callLater(): Scenario {
  const code = codeBlock(SRC, 'call-later');
  const lambda = (highlight = false): Obj => ({ id: 'λ', label: '람다', fields: [{ name: '할 일', value: '"… 맞이하기" 기록하기' }], highlight });
  const bell = (stored: boolean, highlight = false): Obj => ({
    id: 'bell',
    label: 'Doorbell',
    fields: [{ name: 'listeners', value: stored ? '' : '(비어 있음)', ref: stored ? 'λ' : undefined }],
    highlight,
  });
  const afternoon: Frame = { name: 'afternoon()', vars: [{ name: 'log', value: '', ref: 'log' }, { name: 'bell', value: '', ref: 'bell' }] };
  const onRing = (leaving = false): Frame => ({ name: 'onRing()', vars: [{ name: 'listener', value: '', ref: 'λ' }], leaving });
  const ring: Frame = { name: 'ring()', vars: [{ name: 'visitor', value: '"택배 기사"' }, { name: 'listener', value: '', ref: 'λ' }] };
  const body: Frame = { name: '람다 λ 본문', vars: [{ name: 'visitor', value: '"택배 기사"' }] };

  const steps: Step[] = [
    {
      caption: '초인종을 만들어요. 등록된 람다는 아직 없어요.',
      highlights: [hl(code, 'val bell = Doorbell()')],
      view: mem([afternoon], [logBox([]), bell(false)]),
    },
    {
      caption: 'onRing에 람다를 넘겨요. onRing은 람다를 부르지 않고 listeners에 넣기만 해요.',
      highlights: [hl(code, 'listeners += listener'), hl(code, 'bell.onRing {', 'waiting')],
      view: mem([onRing(), afternoon], [logBox([]), bell(true, true), lambda()]),
    },
    {
      caption: 'onRing이 끝났어요. 람다는 한 번도 실행되지 않았지만 초인종이 붙잡고 있어 남아 있어요.',
      highlights: [hl(code, 'bell.onRing {')],
      view: mem([onRing(true), afternoon], [logBox([]), bell(true), lambda(true)]),
      predict: {
        question: 'onRing이 끝난 지금, 기록에는 무엇이 있을까요?',
        options: ['"… 맞이하기"', '아무것도 없어요'],
        answer: 1,
        explain: '람다를 넘긴 함수가 끝났다고 람다가 실행된 것은 아니에요.',
      },
    },
    {
      caption: '다음 줄이 실행돼 "낮잠"이 기록돼요. 코드에서는 람다보다 아래에 있지만 먼저 실행됐어요.',
      highlights: [hl(code, 'log += "낮잠"')],
      view: mem([afternoon], [logBox(['낮잠'], true), bell(true), lambda()]),
    },
    {
      caption: 'ring이 불려 등록된 람다를 하나씩 꺼내요.',
      highlights: [hl(code, 'for (listener in listeners)'), hl(code, 'bell.ring("택배 기사")', 'waiting')],
      view: mem([ring, afternoon], [logBox(['낮잠']), bell(true), lambda(true)]),
    },
    {
      caption: '이제야 람다의 본문이 실행돼요. 프레임은 onRing이 아니라 ring 위에 쌓여요.',
      highlights: [hl(code, 'bell.onRing {'), hl(code, 'for (listener in listeners)', 'waiting'), hl(code, 'bell.ring("택배 기사")', 'waiting')],
      view: mem([body, ring, afternoon], [logBox(['낮잠', '택배 기사 맞이하기'], true), bell(true), lambda()]),
    },
    {
      caption: '모두 끝났어요. 초인종이 살아 있는 한 람다는 다음 ring을 기다려요. 몇 번이든 불릴 수 있고, 한 번도 안 불릴 수도 있어요.',
      highlights: [hl(code, 'return log')],
      view: mem([afternoon], [logBox(['낮잠', '택배 기사 맞이하기']), bell(true), lambda()]),
    },
  ];
  return { id: 'later', label: '넣어 두고 나중에 부르기', code: [code], steps };
}

export function build(): SceneData {
  const y = readSceneYml('core-hof-call-order');
  return {
    id: y.id,
    code: y.code,
    title: y.title,
    kind: y.kind,
    learningGoal: y.learning_goal.trim(),
    model: y.model,
    modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어' }],
    scenarios: [callNow(), callLater()],
    verifiedWith: y.verified_with,
    sources: y.sources,
  };
}
