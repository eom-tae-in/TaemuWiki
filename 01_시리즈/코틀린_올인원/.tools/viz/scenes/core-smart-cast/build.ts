// V02 스마트 캐스트 — 시나리오별로 "이 줄에서 컴파일러가 아는 타입"을 보여준다.
// 실패 시나리오의 진단은 실제 컴파일 결과에서 가져오고, 오류 줄은 compileErrors 파일의 ❌ 표시와 일치해야 한다(테스트).
import type { SceneData, Scenario, TypesView } from '../../engine/types.ts';
import { codeBlock, diagnosticAt, hl, lineOf, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/nullsafety/SmartCasts.kt';
const ERR = '_examples/core/src/compileErrors/kotlin/core/nullsafety';

const types = (rows: TypesView['rows'], diagnostic?: TypesView['diagnostic']): TypesView => ({ type: 'types', rows, diagnostic });

function nullCheck(): Scenario {
  const b = codeBlock(SRC, 'null-check');
  return {
    id: 'null-check', label: '① null 검사', code: [b],
    steps: [
      { caption: '함수가 시작돼요. text는 선언된 그대로 String?이에요.', highlights: [hl(b, 'fun lengthOrZero')], view: types([{ name: 'text', type: 'String?', note: '매개변수 선언 그대로' }]) },
      { caption: '조건 text != null을 검사해요. 검사하는 이 줄에서는 아직 좁혀지지 않았어요.', highlights: [hl(b, 'if (text != null)')], view: types([{ name: 'text', type: 'String?', note: '검사하는 중' }]) },
      {
        caption: '조건이 참일 때만 이 줄에 와요. 컴파일러는 여기서 text를 String으로 취급하므로 .length를 바로 쓸 수 있어요.',
        highlights: [hl(b, 'return text.length')],
        view: types([{ name: 'text', type: 'String', note: 'text != null이 참인 경로로만 도착', changed: true }]),
        predict: { question: '다음 줄 return text.length에서 컴파일러가 아는 text의 타입은?', options: ['String?', 'String', 'Any'], answer: 1, explain: '조건이 참일 때만 그 줄에 도착하므로 null이 아님이 증명돼요.' },
      },
      { caption: '블록 밖의 return 0에는 조건이 거짓인 경로, 즉 text가 null일 때만 도착해요. 컴파일러는 text를 null 하나만 될 수 있는 타입 Nothing?으로 알아요. String으로 좁혀진 것은 블록 안에서만 유효해요.', highlights: [hl(b, 'return 0')], view: types([{ name: 'text', type: 'Nothing?', note: 'null로 좁혀짐 — 쓸 수 있는 멤버가 늘지는 않음', changed: true }]) },
    ],
  };
}

function whenIs(): Scenario {
  const b = codeBlock(SRC, 'when-is');
  return {
    id: 'when-is', label: '② when과 is 검사', code: [b],
    steps: [
      { caption: 'value의 선언된 타입은 Any?예요.', highlights: [hl(b, 'fun describe')], view: types([{ name: 'value', type: 'Any?', note: '매개변수 선언 그대로' }]) },
      { caption: 'null 분기: value가 null인 경우예요. 이 분기 안에서 value는 Nothing?(null만 가능)이에요.', highlights: [hl(b, 'null ->')], view: types([{ name: 'value', type: 'Nothing?', note: 'value == null인 분기', changed: true }]) },
      {
        caption: 'is String 분기 안에서 value는 String이에요. .length를 바로 써요.',
        highlights: [hl(b, 'is String ->')],
        view: types([{ name: 'value', type: 'String', note: 'is String이 참인 분기', changed: true }]),
        predict: { question: 'is String 분기 안에서 value.length를 쓰려면 as String이 필요할까요?', options: ['필요하다', '필요 없다'], answer: 1, explain: 'when의 is 분기는 그 분기 안에서 value를 String으로 좁혀요.' },
      },
      { caption: 'is Int 분기 안에서는 Int예요. 분기마다 서로 다른 타입으로 좁혀져요.', highlights: [hl(b, 'is Int ->')], view: types([{ name: 'value', type: 'Int', note: 'is Int가 참인 분기', changed: true }]) },
      { caption: 'else 분기: 첫 분기에서 null을 걸렀으므로 value는 null이 아닌 Any예요. "String도 Int도 아니다"라는 사실은 나타낼 타입이 없어 반영되지 않아요.', highlights: [hl(b, 'else ->')], view: types([{ name: 'value', type: 'Any', note: 'null이 아님만 반영 — "String·Int가 아님"은 표현할 타입이 없음', changed: true }]) },
    ],
  };
}

function earlyReturn(): Scenario {
  const b = codeBlock(SRC, 'early-return');
  return {
    id: 'early-return', label: '③ 조기 반환', code: [b],
    steps: [
      { caption: 'text는 String?이에요.', highlights: [hl(b, 'fun shout')], view: types([{ name: 'text', type: 'String?', note: '매개변수 선언 그대로' }]) },
      { caption: 'null이면 이 줄에서 함수가 끝나요.', highlights: [hl(b, 'if (text == null)')], view: types([{ name: 'text', type: 'String?', note: '검사하는 중' }]) },
      { caption: '여기까지 왔다면 null이 아니에요. 이 줄부터 함수 끝까지 String이에요.', highlights: [hl(b, 'return text.uppercase()')], view: types([{ name: 'text', type: 'String', note: 'null인 경로는 위에서 끝났다', changed: true }]) },
    ],
  };
}

function rejected(id: string, label: string, file: string, region: string, setup: { needle: string; caption: string; rows: TypesView['rows'] }[], expr: string, declared: string, why: string): Scenario {
  const b = codeBlock(`${ERR}/${file}`, region);
  const errorLine = lineOf(b, '❌');
  const diag = diagnosticAt(b.file, errorLine);
  return {
    id, label, code: [b], note: '이 시나리오의 코드는 컴파일되지 않아요. 오류는 실제 컴파일 결과예요.',
    steps: [
      ...setup.map((s) => ({ caption: s.caption, highlights: [hl(b, s.needle)], view: types(s.rows) })),
      {
        caption: `컴파일러가 거부해요. ${why}`,
        highlights: [{ file: b.file, line: errorLine, kind: 'error' as const }],
        view: types([{ name: expr, type: `${declared} (좁혀지지 않음)`, note: why }], diag),
        predict: { question: '바로 위에서 null을 검사했어요. 이 줄은 컴파일될까요?', options: ['된다', '안 된다'], answer: 1, explain: '검사한 값과 이 줄에서 읽는 값이 같다는 것을 컴파일러가 증명할 수 없어요.' },
      },
    ],
  };
}

export function build(): SceneData {
  const y = readSceneYml('core-smart-cast');
  const localCopy = codeBlock(SRC, 'local-copy');
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'mixed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어' }],
    verifiedWith: y.verified_with, sources: y.sources,
    scenarios: [
      nullCheck(),
      whenIs(),
      earlyReturn(),
      rejected('mutable-property', '④ var 프로퍼티 (거부)', 'MutablePropertyNoSmartCast.kt', 'mutable-property',
        [
          { needle: 'fun greeting', caption: 'profile.nickname은 var 프로퍼티예요.', rows: [{ name: 'profile.nickname', type: 'String?', note: 'var 프로퍼티' }] },
          { needle: 'if (profile.nickname != null)', caption: 'null인지 검사해요.', rows: [{ name: 'profile.nickname', type: 'String?', note: '검사하는 중' }] },
        ],
        'profile.nickname', 'String?', '검사와 사용 사이에 다른 스레드나 다른 코드가 nickname을 바꿀 수 있으므로 증명이 되지 않아요.'),
      rejected('captured-var', '⑤ 람다가 바꾸는 지역 var (거부)', 'CapturedVarNoSmartCast.kt', 'captured-var',
        [
          { needle: 'var message', caption: '지역 var message는 String?이에요.', rows: [{ name: 'message', type: 'String?', note: '지역 var' }] },
          { needle: 'val clear', caption: '람다 clear가 message를 캡처하고, 실행되면 null로 바꿔요.', rows: [{ name: 'message', type: 'String?', note: '바꾸는 람다에 캡처됨' }] },
          { needle: 'if (message != null)', caption: 'null인지 검사해요.', rows: [{ name: 'message', type: 'String?', note: '검사하는 중' }] },
          { needle: 'clear()', caption: '람다를 불러요. 실행하면 message는 null이 돼요. 하지만 아래의 거부는 이 호출 때문이 아니에요. 이 줄을 지워도 같은 오류가 나요.', rows: [{ name: 'message', type: 'String?', note: '컴파일러가 아는 타입은 그대로' }] },
        ],
        'message', 'String?', 'message를 바꾸는 람다가 만들어진 뒤에는 그 람다가 언제든 실행될 수 있으므로, 컴파일러는 검사 결과를 믿지 않아요.'),
      rejected('custom-getter', '⑥ 커스텀 getter (거부)', 'CustomGetterNoSmartCast.kt', 'custom-getter',
        [
          { needle: 'val face', caption: 'face는 val이지만 읽을 때마다 getter가 새로 계산해요.', rows: [{ name: 'dice.face', type: 'Int?', note: '커스텀 getter' }] },
          { needle: 'if (dice.face != null)', caption: '한 번 읽어 null인지 검사해요.', rows: [{ name: 'dice.face', type: 'Int?', note: '검사하는 중' }] },
        ],
        'dice.face', 'Int?', '다시 읽으면 getter가 다른 값(null 포함)을 돌려줄 수 있으므로 증명이 되지 않아요.'),
      {
        id: 'local-copy', label: '⑦ 해결: 지역 val로 복사', code: [localCopy],
        steps: [
          { caption: 'var 프로퍼티를 지역 val에 한 번 읽어 둬요.', highlights: [hl(localCopy, 'val nickname = profile.nickname')], view: types([{ name: 'nickname', type: 'String?', note: '지역 val — 바뀔 수 없다' }]) },
          { caption: '지역 val을 검사해요.', highlights: [hl(localCopy, 'nickname != null')], view: types([{ name: 'nickname', type: 'String?', note: '검사하는 중' }]) },
          { caption: '지역 val은 검사 뒤에 바뀔 수 없으므로 String으로 좁혀져요. 검사한 값과 쓰는 값이 같다는 것이 코드에 드러나요.', highlights: [hl(localCopy, 'nickname.uppercase()')], view: types([{ name: 'nickname', type: 'String', note: '안정적인 값', changed: true }]) },
        ],
      },
    ],
  };
}
