// V14 예외와 호출 스택 풀림 — throw에서 catch까지 함수가 하나씩 끝나고, 길목의 finally가 실행되는 순서를 보여준다.
// 기록은 FailuresTest.unwindingRunsFinallyOnTheWay가 확인하는 실행 결과와 같다.
import type { MemoryView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, hl, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/failures/Exceptions.kt';

type Frame = MemoryView['frames'][number];
type Obj = MemoryView['heap'][number];

const FAILED_LOG = ['가게 열기', '주문 받기', '원두 확인', '주문대 치우기', '잡음: 원두가 없어요', '가게 닫기'];
const SERVED_LOG = ['가게 열기', '주문 받기', '원두 확인', '건네주기', '주문대 치우기', '가게 닫기'];

const frame = (name: string, now: string): Frame => ({ name, vars: [{ name: '지금', value: now }] });
const logBox = (lines: string[], count: number, fresh: boolean): Obj => ({
  id: 'log',
  label: '기록 (log)',
  fields: lines.slice(0, count).map((text, i) => ({ name: String(i + 1), value: text })),
  highlight: fresh,
});
const flying = (where: string, highlight = true): Obj => ({
  id: 'error',
  label: 'IllegalStateException',
  fields: [{ name: 'message', value: '"원두가 없어요"' }, { name: '어디쯤', value: where }],
  highlight,
});
const mem = (frames: Frame[], heap: Obj[]): MemoryView => ({ type: 'memory', frames, heap });

function failing(): Scenario {
  const code = codeBlock(SRC, 'unwinding');
  const outerCall = hl(code, 'takeOrder(beans, log)', 'waiting');
  const innerCall = hl(code, 'val coffee = brew(beans, log)', 'waiting');
  const steps: Step[] = [
    {
      caption: '원두가 0인 가게를 열었어요. openShop이 "가게 열기"를 적고 takeOrder를 부르려 해요.',
      highlights: [hl(code, 'log += "가게 열기"')],
      view: mem([frame('openShop(beans = 0)', '실행 중')], [logBox(FAILED_LOG, 1, true)]),
    },
    {
      caption: 'takeOrder가 "주문 받기"를 적었어요. openShop은 결과를 기다려요.',
      highlights: [hl(code, 'log += "주문 받기"'), outerCall],
      view: mem([frame('takeOrder(beans = 0)', '실행 중'), frame('openShop(beans = 0)', '기다림 (try 안)')], [logBox(FAILED_LOG, 2, true)]),
    },
    {
      caption: 'brew까지 들어왔어요. 원두를 확인하니 0이라서 예외를 던져요. brew에는 try가 없어요.',
      highlights: [hl(code, 'throw IllegalStateException', 'error'), innerCall, outerCall],
      view: mem(
        [frame('brew(beans = 0)', '던짐'), frame('takeOrder(beans = 0)', '기다림 (try 안)'), frame('openShop(beans = 0)', '기다림 (try 안)')],
        [flying('brew에서 던져짐'), logBox(FAILED_LOG, 3, true)],
      ),
    },
    {
      caption: 'brew는 그대로 끝났어요. 예외가 takeOrder로 왔지만 catch가 없어요. finally만 실행하고 "건네주기"는 건너뛰어요.',
      highlights: [hl(code, 'log += "주문대 치우기"'), hl(code, 'val coffee = brew(beans, log)', 'error'), outerCall],
      view: mem([frame('takeOrder(beans = 0)', 'finally 실행'), frame('openShop(beans = 0)', '기다림 (try 안)')], [flying('takeOrder를 지나는 중'), logBox(FAILED_LOG, 4, true)]),
      predict: {
        question: '예외가 takeOrder에 닿았어요. 다음에 기록되는 것은 무엇일까요?',
        options: ['건네주기', '주문대 치우기', '잡음: 원두가 없어요'],
        answer: 1,
        explain: 'takeOrder에는 catch가 없으니 예외는 지나가요. 지나가는 길에도 finally는 실행돼요.',
      },
    },
    {
      caption: 'takeOrder도 끝났어요. openShop에는 타입이 맞는 catch가 있어서 예외가 여기서 멈춰요.',
      highlights: [hl(code, 'catch (e: IllegalStateException)'), hl(code, 'log += "잡음: ${e.message}"')],
      view: mem([frame('openShop(beans = 0)', 'catch 실행')], [flying('openShop이 잡음', false), logBox(FAILED_LOG, 5, true)]),
    },
    {
      caption: '마지막으로 openShop의 finally가 실행돼요. 돌려주는 값은 catch의 마지막 식인 "주문 실패"예요.',
      highlights: [hl(code, 'log += "가게 닫기"'), hl(code, '"주문 실패"', 'waiting')],
      view: mem([frame('openShop(beans = 0)', '"주문 실패"를 돌려줌')], [logBox(FAILED_LOG, 6, true)]),
      predict: {
        question: 'catch가 예외를 처리했어요. 이제 어디로 갈까요?',
        options: ['던진 자리로 돌아가 커피를 마저 만들어요', 'openShop의 finally를 실행하고 끝나요'],
        answer: 1,
        explain: 'brew와 takeOrder는 이미 끝났어요. 던진 자리로 돌아가는 길은 없어요.',
      },
    },
  ];
  return { id: 'failing', label: '① 원두가 없을 때', code: [code], steps };
}

function serving(): Scenario {
  const code = codeBlock(SRC, 'unwinding');
  const outerCall = hl(code, 'takeOrder(beans, log)', 'waiting');
  const steps: Step[] = [
    {
      caption: '이번에는 원두가 있어요. brew가 "커피"를 돌려주려 해요.',
      highlights: [hl(code, 'return "커피"'), hl(code, 'val coffee = brew(beans, log)', 'waiting'), outerCall],
      view: mem(
        [frame('brew(beans = 1)', '"커피"를 돌려줌'), frame('takeOrder(beans = 1)', '기다림 (try 안)'), frame('openShop(beans = 1)', '기다림 (try 안)')],
        [logBox(SERVED_LOG, 3, true)],
      ),
    },
    {
      caption: 'takeOrder가 이어서 "건네주기"를 적고 return coffee에 닿았어요.',
      highlights: [hl(code, 'log += "건네주기"'), hl(code, 'return coffee'), outerCall],
      view: mem([frame('takeOrder(beans = 1)', 'return coffee'), frame('openShop(beans = 1)', '기다림 (try 안)')], [logBox(SERVED_LOG, 4, true)]),
    },
    {
      caption: '돌려줄 값은 정해졌지만 나가기 전에 finally를 실행해요. "주문대 치우기"가 기록돼요.',
      highlights: [hl(code, 'log += "주문대 치우기"'), hl(code, 'return coffee', 'waiting'), outerCall],
      view: mem([frame('takeOrder(beans = 1)', 'finally 실행'), frame('openShop(beans = 1)', '기다림 (try 안)')], [logBox(SERVED_LOG, 5, true)]),
      predict: {
        question: 'try 안에서 return했어요. finally는 어떻게 될까요?',
        options: ['return했으니 실행되지 않아요', '실행한 다음에 나가요'],
        answer: 1,
        explain: 'finally는 어떤 길로 나가든 실행돼요. return도 나가는 길 가운데 하나예요.',
      },
    },
    {
      caption: 'openShop으로 돌아왔어요. 예외가 없으니 catch는 건너뛰고, finally를 실행한 뒤 "커피"를 돌려줘요.',
      highlights: [hl(code, 'log += "가게 닫기"')],
      view: mem([frame('openShop(beans = 1)', '"커피"를 돌려줌')], [logBox(SERVED_LOG, 6, true)]),
    },
  ];
  return { id: 'serving', label: '② 원두가 있을 때', code: [code], steps };
}

export function build(): SceneData {
  const y = readSceneYml('core-exception-unwinding');
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: y.model, modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어' }],
    verifiedWith: y.verified_with, sources: y.sources,
    scenarios: [failing(), serving()],
  };
}
