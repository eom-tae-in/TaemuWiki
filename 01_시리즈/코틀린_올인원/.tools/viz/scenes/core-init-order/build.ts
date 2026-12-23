// V08 초기화 순서 — 객체의 칸이 채워지는 순서를 호출 스택과 함께 보여준다.
// 기록(log)의 순서는 ClassesTest.initializationOrder와 ClassesJvmTest가 확인하는 실행 결과와 같다.
import type { MemoryView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, hl, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/classes/InitializationOrder.kt';

type Frame = MemoryView['frames'][number];
type Obj = MemoryView['heap'][number];
const mem = (frames: Frame[], heap: Obj[]): MemoryView => ({ type: 'memory', frames, heap });

const logBox = (lines: string[], highlight = false): Obj => ({
  id: 'log',
  label: '기록 (log)',
  fields: lines.length ? lines.map((text, i) => ({ name: String(i + 1), value: text })) : [{ name: '-', value: '(아직 없음)' }],
  highlight,
});
const EMPTY = '(아직 안 채움)';

function oneClass(): Scenario {
  const code = codeBlock(SRC, 'one-class');
  const recipe = (title: string, steps: string, highlight = false): Obj => ({
    id: 'R',
    label: 'Recipe',
    fields: [{ name: 'title', value: title }, { name: 'steps', value: steps }],
    highlight,
  });
  const primary: Frame = { name: '주 생성자', vars: [{ name: 'name', value: '"이름 없음"' }, { name: 'this', value: '', ref: 'R' }] };
  const secondary: Frame = { name: '부 생성자', vars: [{ name: 'this', value: '', ref: 'R' }] };
  const waiting = hl(code, 'constructor(log: MutableList<String>)', 'waiting');
  const title = '"[이름 없음]"';
  const steps: Step[] = [
    {
      caption: 'Recipe(log)를 불렀어요. 객체의 자리가 생기고, 칸은 모두 비어 있어요. 부 생성자는 먼저 주 생성자에게 맡겨요.',
      highlights: [hl(code, 'constructor(log: MutableList<String>)')],
      view: mem([secondary], [recipe(EMPTY, EMPTY, true), logBox([])]),
    },
    {
      caption: '주 생성자가 몸통을 위에서 아래로 실행해요. 첫 줄은 title이에요.',
      highlights: [hl(code, 'val title ='), waiting],
      view: mem([primary, secondary], [recipe(title, EMPTY, true), logBox(['title'])]),
    },
    {
      caption: '다음은 프로퍼티가 아니라 init 블록이에요. 적힌 순서대로라서 steps보다 먼저 실행돼요.',
      highlights: [hl(code, 'log += "init 1: $title"'), waiting],
      view: mem([primary, secondary], [recipe(title, EMPTY), logBox(['title', 'init 1: [이름 없음]'], true)]),
      predict: {
        question: 'title 다음에 실행되는 것은 무엇일까요?',
        options: ['프로퍼티 steps. 프로퍼티가 먼저니까요', '첫 번째 init 블록. 바로 아래에 있으니까요'],
        answer: 1,
        explain: '프로퍼티 초기화와 init 블록은 종류로 나뉘지 않아요. 적힌 순서대로 하나씩 실행돼요.',
      },
    },
    {
      caption: '이제 steps가 채워져요. 앞의 init 블록에서는 이 칸을 읽을 수 없었어요. 읽으려 하면 컴파일러가 막아요.',
      highlights: [hl(code, 'val steps ='), waiting],
      view: mem([primary, secondary], [recipe(title, '3', true), logBox(['title', 'init 1: [이름 없음]', 'steps'])]),
    },
    {
      caption: '두 번째 init 블록이 실행돼요. 여기서는 두 칸을 모두 읽을 수 있어요.',
      highlights: [hl(code, 'log += "init 2: $steps"'), waiting],
      view: mem([primary, secondary], [recipe(title, '3'), logBox(['title', 'init 1: [이름 없음]', 'steps', 'init 2: 3'], true)]),
    },
    {
      caption: '주 생성자가 다 끝난 뒤에야 부 생성자의 본문이 실행돼요. 본문은 이미 완성된 객체를 받아요.',
      highlights: [hl(code, 'log += "부 생성자 본문"')],
      view: mem([secondary], [recipe(title, '3'), logBox(['title', 'init 1: [이름 없음]', 'steps', 'init 2: 3', '부 생성자 본문'], true)]),
    },
  ];
  return { id: 'one-class', label: '① 한 클래스 안에서', code: [code], steps };
}

function baseCallsOpen(): Scenario {
  const code = codeBlock(SRC, 'base-calls-open');
  const screen = (heading: string, highlight = false): Obj => ({
    id: 'P',
    label: 'ProfileScreen',
    fields: [{ name: 'heading', value: heading }],
    highlight,
  });
  const child: Frame = { name: 'ProfileScreen 생성자', vars: [{ name: 'name', value: '"다온"' }, { name: 'this', value: '', ref: 'P' }] };
  const parent: Frame = { name: 'Screen 생성자', vars: [{ name: 'this', value: '', ref: 'P' }] };
  const titleCall: Frame = { name: 'ProfileScreen.title()', vars: [{ name: 'this', value: '', ref: 'P' }] };
  const childLine = hl(code, 'class ProfileScreen(', 'waiting');
  const steps: Step[] = [
    {
      caption: 'ProfileScreen("다온", log)를 불렀어요. 자리는 생겼지만 heading은 비어 있어요. JVM에서 빈 칸은 null이에요.',
      highlights: [hl(code, 'class ProfileScreen(')],
      view: mem([child], [screen(EMPTY, true), logBox([])]),
    },
    {
      caption: '자식의 프로퍼티를 채우기 전에 부모의 생성자가 먼저 실행돼요.',
      highlights: [hl(code, 'open class Screen('), childLine],
      view: mem([parent, child], [screen(EMPTY), logBox([])]),
    },
    {
      caption: '부모의 init이 title()을 불러요. this는 ProfileScreen이라서, 자식이 재정의한 title()이 불려요.',
      highlights: [hl(code, 'override fun title()'), hl(code, 'log += "Screen: ${title()}"', 'waiting'), childLine],
      view: mem([titleCall, parent, child], [screen(EMPTY, true), logBox([])]),
      predict: {
        question: '부모의 init에서 부른 title()은 어느 쪽일까요?',
        options: ['Screen의 title(). 부모 안에서 불렀으니까요', 'ProfileScreen의 title(). 객체가 ProfileScreen이니까요'],
        answer: 1,
        explain: '재정의한 함수는 부른 자리가 아니라 객체가 무엇인지에 따라 정해져요.',
      },
    },
    {
      caption: 'title()은 heading을 읽는데, 그 칸은 아직 안 채워졌어요. String 타입인데도 null이 나와 "Screen: null"이 기록돼요.',
      highlights: [hl(code, 'log += "Screen: ${title()}"'), childLine],
      view: mem([parent, child], [screen(EMPTY), logBox(['Screen: null'], true)]),
      predict: {
        question: '기록에는 무엇이 남을까요?',
        options: ['Screen: 다온 님', 'Screen: null'],
        answer: 1,
        explain: 'heading을 채우는 줄은 부모의 생성자가 끝난 뒤에 실행돼요. 타입이 String이어도 이 순간에는 빈 칸이에요.',
      },
    },
    {
      caption: '부모가 다 만들어졌어요. 이제 자식의 heading이 채워져요.',
      highlights: [hl(code, 'private val heading')],
      view: mem([child], [screen('"다온 님"', true), logBox(['Screen: null'])]),
    },
    {
      caption: '자식의 init에서 부른 title()은 제대로 된 값을 봐요. 같은 함수인데 부른 때가 달라 결과가 달라졌어요.',
      highlights: [hl(code, 'log += "ProfileScreen: ${title()}"')],
      view: mem([child], [screen('"다온 님"'), logBox(['Screen: null', 'ProfileScreen: 다온 님'], true)]),
    },
  ];
  return { id: 'base-calls-open', label: '② 부모가 open 함수를 부를 때', code: [code], steps };
}

export function build(): SceneData {
  const y = readSceneYml('core-init-order');
  return {
    id: y.id,
    code: y.code,
    title: y.title,
    kind: y.kind,
    learningGoal: y.learning_goal.trim(),
    model: y.model,
    modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어' }],
    scenarios: [oneClass(), baseCallsOpen()],
    verifiedWith: y.verified_with,
    sources: y.sources,
  };
}
