// V06 inline — 부른 줄과 펼쳐진 줄을 나란히 짚고, return이 어느 함수를 끝내는지 보여준다.
// 기록(log)의 순서는 InliningTest가 확인하는 실행 결과와 같다.
import type { MemoryView, SceneData, Scenario } from '../../engine/types.ts';
import { codeBlock, hl, readSceneYml } from '../lib.ts';

const INLINE = '_examples/core/src/commonMain/kotlin/core/inlining/InlineFunctions.kt';
const RETURNS = '_examples/core/src/commonMain/kotlin/core/inlining/NonLocalReturn.kt';

type Frame = MemoryView['frames'][number];
const memory = (frames: Frame[], lines: string[], fresh = true): MemoryView => ({
  type: 'memory',
  frames,
  heap: [{
    id: 'log',
    label: '기록 (log)',
    fields: lines.length ? lines.map((text, i) => ({ name: String(i + 1), value: text })) : [{ name: '-', value: '(아직 없음)' }],
    highlight: fresh && lines.length > 0,
  }],
});

function expansion(): Scenario {
  const source = codeBlock(INLINE, 'smallest');
  const expanded = codeBlock(INLINE, 'expanded');
  const frame = (...vars: Frame['vars']): Frame => ({ name: 'makeTea()', vars: [{ name: 'log', value: '', ref: 'log' }, ...vars] });
  return {
    id: 'expansion',
    label: '① 펼쳐진 모습',
    code: [source, expanded],
    steps: [
      {
        caption: '위는 우리가 쓴 코드, 아래는 컴파일러가 만드는 모양을 손으로 옮긴 코드예요. makeTea가 시작됐어요.',
        highlights: [hl(source, 'fun makeTea('), hl(expanded, 'fun makeTeaExpanded(')],
        view: memory([frame()], []),
      },
      {
        caption: 'logged를 부르는 줄이에요. 부르는 대신 logged의 첫 줄이 여기 펼쳐져 있어요. 새 프레임은 쌓이지 않아요.',
        highlights: [hl(source, 'val cups = logged('), hl(source, 'log += "$name 시작"', 'waiting'), hl(expanded, 'log += "차 시작"')],
        view: memory([frame()], ['차 시작']),
        predict: {
          question: 'logged를 만나면 호출 스택은 어떻게 될까요?',
          options: ['logged()의 프레임이 makeTea() 위에 쌓여요', '그대로예요. logged의 코드가 makeTea 안에 있어요'],
          answer: 1,
          explain: 'inline 함수는 부른 자리에 몸이 복사돼요. JVM에서 스택 추적을 찍어 보면 logged라는 이름이 나오지 않아요.',
        },
      },
      {
        caption: 'block()이 있던 자리에는 람다의 몸이 들어가요. 람다 객체도 만들지 않아요. 마지막 식 2가 result예요.',
        highlights: [hl(source, 'log += "물 붓기"'), hl(source, 'val result = block()', 'waiting'), hl(expanded, 'log += "물 붓기"'), hl(expanded, 'val result = 2')],
        view: memory([frame({ name: 'result', value: '2' })], ['차 시작', '물 붓기']),
      },
      {
        caption: 'logged의 나머지 줄이 이어져요. $name은 "차"로 채워졌어요.',
        highlights: [hl(source, 'log += "$name 끝"'), hl(expanded, 'log += "차 끝"')],
        view: memory([frame({ name: 'result', value: '2' })], ['차 시작', '물 붓기', '차 끝']),
      },
      {
        caption: 'logged의 결과가 cups에 담기고, makeTea는 3을 돌려줘요. 처음부터 끝까지 프레임은 하나였어요.',
        highlights: [hl(source, 'return cups + 1'), hl(expanded, 'val cups = result'), hl(expanded, 'return cups + 1')],
        view: memory([frame({ name: 'cups', value: '2' })], ['차 시작', '물 붓기', '차 끝'], false),
      },
    ],
  };
}

function leaving(): Scenario {
  const plain = codeBlock(INLINE, 'smallest');
  const code = codeBlock(RETURNS, 'skips-the-rest');
  const frame = (exiting = false): Frame => ({ name: 'leaveLogged()', vars: [{ name: 'log', value: '', ref: 'log' }], leaving: exiting });
  return {
    id: 'return',
    label: '② 람다 안의 return',
    code: [plain, code],
    steps: [
      {
        caption: '같은 logged에 return이 든 람다를 넘겼어요. 첫 줄 "일 시작"이 기록돼요.',
        highlights: [hl(code, 'logged(log, "일")'), hl(plain, 'log += "$name 시작"')],
        view: memory([frame()], ['일 시작']),
      },
      {
        caption: '람다의 return은 펼쳐진 뒤에 leaveLogged의 return이 돼요. 그래서 leaveLogged가 끝나요.',
        highlights: [hl(code, 'return "중간에 나감"'), hl(plain, 'val result = block()', 'waiting')],
        view: memory([frame(true)], ['일 시작'], false),
        predict: {
          question: '이 return은 무엇을 끝낼까요?',
          options: ['람다만 끝내고 logged가 이어져요', 'leaveLogged 전체를 끝내요'],
          answer: 1,
          explain: '람다의 몸이 leaveLogged 안에 펼쳐져 있으니, 그 자리의 return은 leaveLogged의 return이에요.',
        },
      },
      {
        caption: '"일 끝"은 기록되지 않았어요. logged의 나머지 줄까지 건너뛴 거예요.',
        highlights: [hl(plain, 'log += "$name 끝"', 'waiting')],
        view: memory([], ['일 시작'], false),
      },
    ],
  };
}

function withFinally(): Scenario {
  const code = codeBlock(RETURNS, 'with-finally');
  const frame = (exiting = false): Frame => ({ name: 'leaveSafely()', vars: [{ name: 'log', value: '', ref: 'log' }], leaving: exiting });
  return {
    id: 'finally',
    label: '③ finally는 지나가요',
    code: [code],
    steps: [
      {
        caption: '이번에는 몸을 try와 finally로 감싼 loggedSafely예요. "일 시작"이 기록돼요.',
        highlights: [hl(code, 'loggedSafely(log, "일")'), hl(code, 'log += "$name 시작"')],
        view: memory([frame()], ['일 시작']),
      },
      {
        caption: 'return으로 나가려고 해요. 나가기 전에 감싸고 있는 finally를 먼저 지나가요. "일 끝"이 기록돼요.',
        highlights: [hl(code, 'return "중간에 나감"', 'waiting'), hl(code, 'log += "$name 끝"')],
        view: memory([frame(true)], ['일 시작', '일 끝']),
        predict: {
          question: '이번에는 "일 끝"이 기록될까요?',
          options: ['네. finally는 나가는 길에 실행돼요', '아니요. return이 곧바로 나가요'],
          answer: 0,
          explain: 'return이든 예외든, try를 벗어날 때 finally를 거쳐요.',
        },
      },
      {
        caption: 'leaveSafely가 "중간에 나감"을 돌려주고 끝났어요. 뒷정리도 빠지지 않았어요.',
        highlights: [hl(code, 'return "중간에 나감"')],
        view: memory([], ['일 시작', '일 끝'], false),
      },
    ],
  };
}

export function build(): SceneData {
  const y = readSceneYml('core-inline-expansion');
  return {
    id: y.id,
    code: y.code,
    title: y.title,
    kind: y.kind,
    learningGoal: y.learning_goal.trim(),
    model: y.model,
    modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어' }],
    scenarios: [expansion(), leaving(), withFinally()],
    verifiedWith: y.verified_with,
    sources: y.sources,
  };
}
