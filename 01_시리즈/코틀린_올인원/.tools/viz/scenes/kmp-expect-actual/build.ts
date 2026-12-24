// V30 expect/actual 연결 — 공통 선언과 플랫폼 구현이 컴파일할 때 짝지어지는 모습을 타깃마다 짚는다.
// 오류 문장은 _examples/kmp-lab/broken/record.sh가 만든 golden/kmp-errors.txt에서 읽는다.
import type { GraphView, Scenario, SceneData, Step, TypesView } from '../../engine/types.ts';
import { codeBlock, hl, read, readSceneYml } from '../lib.ts';

const PRINTER = '_examples/kmp-lab/printer/src';
const BROKEN = '_examples/kmp-lab/broken';

function errorOf(task: string): string {
  const part = read('_examples/golden/kmp-errors.txt').split('## ').find((text) => text.startsWith(`${task}\n`));
  const message = part?.match(/^e: \S+ (.+)$/m)?.[1];
  if (!message) throw new Error(`오류 기록이 없습니다: ${task}`);
  return message;
}

type Target = 'JVM' | 'JS' | 'Wasm';

function links(target: Target | undefined, note: string): GraphView {
  const web = target === 'JS' || target === 'Wasm';
  const state = (on: boolean) => (on ? 'target' as const : undefined);
  return {
    type: 'graph',
    title: target ? `${target}로 컴파일할 때의 짝` : '적어 둔 선언',
    rows: [
      [{ id: 'call', label: '부르는 곳: won(price)', state: target ? 'active' : undefined }],
      [{ id: 'expect', label: 'expect fun won', state: target ? 'path' : undefined }],
      [{ id: 'jvm', label: 'jvmMain의 actual', x: 0.25, state: state(target === 'JVM') }, { id: 'web', label: 'webMain의 actual', x: 0.75, state: state(web) }],
    ],
    edges: [
      { from: 'expect', to: 'call', state: target ? 'path' : undefined },
      { from: 'jvm', to: 'expect', state: target === 'JVM' ? 'path' : undefined },
      { from: 'web', to: 'expect', state: web ? 'path' : undefined },
    ],
    note,
  };
}

function matched(): Scenario {
  const expected = codeBlock(`${PRINTER}/commonMain/kotlin/Platform.kt`, 'expect');
  const till = codeBlock(`${PRINTER}/commonMain/kotlin/ReceiptBox.kt`, 'till');
  const jvm = codeBlock(`${PRINTER}/jvmMain/kotlin/Platform.jvm.kt`, 'actual');
  const web = codeBlock(`${PRINTER}/webMain/kotlin/Platform.web.kt`, 'actual');
  const call = hl(till, 'won(price)');
  const steps: Step[] = [
    {
      caption: '공통 코드에는 "이런 함수가 있을 것"이라는 약속만 있어요. 몸이 없어요. 실제 몸은 jvmMain과 webMain에 하나씩 있어요.',
      highlights: [hl(expected, 'expect fun won')],
      view: links(undefined, '아직 어느 타깃도 컴파일하지 않았어요.'),
    },
    {
      caption: '계산대 코드는 약속만 보고 won(price)를 불러요. 어느 몸이 올지 모르고, 알 필요도 없어요.',
      highlights: [call, hl(expected, 'expect fun won', 'waiting')],
      view: links(undefined, '부르는 쪽 코드는 한 벌이에요.'),
    },
    {
      caption: 'JVM으로 컴파일해요. commonMain과 jvmMain이 함께 들어와서 expect와 actual이 짝이 돼요. 자바의 NumberFormat을 쓰는 몸이 불려요.',
      highlights: [call, hl(jvm, 'actual fun won')],
      view: links('JVM', '만들어진 클래스 파일에는 won이 하나만 있어요. 고르는 코드는 없어요.'),
      predict: {
        question: '어느 actual을 부를지는 언제 정해질까요?',
        options: ['컴파일할 때', '프로그램을 켤 때', 'won을 부를 때마다'],
        answer: 0,
        explain: '타깃마다 따로 컴파일하고, 그때 그 타깃의 actual만 들어와요. 실행할 때 고를 것이 남지 않아요.',
      },
    },
    {
      caption: 'JS로 컴파일해요. 이번에는 webMain의 몸과 짝이 돼요. 부르는 쪽은 한 글자도 바뀌지 않았어요.',
      highlights: [call, hl(web, 'actual fun won')],
      view: links('JS', 'toLocaleString은 브라우저와 Node.js에 있는 함수예요.'),
    },
    {
      caption: 'Wasm으로 컴파일해도 같은 webMain의 몸이에요. 타깃이 셋인데 actual은 둘로 충분했어요.',
      highlights: [call, hl(web, 'actual fun won')],
      view: links('Wasm', '세 타깃에서 모두 "4,500원"이 나왔어요.'),
      predict: {
        question: '타깃이 JVM, JS, Wasm 셋이에요. won의 actual은 몇 개 필요할까요?',
        options: ['꼭 셋', '둘이어도 돼요', '하나면 돼요'],
        answer: 1,
        explain: 'js와 wasmJs는 webMain을 나눠 써요. 거기 하나 적으면 두 타깃의 짝이 채워져요.',
      },
    },
  ];
  return { id: 'matched', label: '① 짝이 맞을 때', code: [expected, till, jvm, web], steps };
}

function brokenLinks(target: Target, found: boolean, note: string): GraphView {
  return {
    type: 'graph',
    title: `${target}로 컴파일할 때의 짝`,
    rows: [
      [{ id: 'expect', label: 'expect fun won(Int)', state: 'active' }],
      [{ id: 'actual', label: found ? 'jvmMain의 actual fun won(Int)' : `${target}의 actual이 없어요`, state: found ? 'target' : 'blocked' }],
    ],
    edges: [{ from: 'actual', to: 'expect', state: found ? 'path' : undefined }],
    note,
  };
}

function missing(): Scenario {
  const expected = codeBlock(`${BROKEN}/no-actual/src/commonMain/kotlin/Won.kt`, 'expect');
  const jvm = codeBlock(`${BROKEN}/no-actual/src/jvmMain/kotlin/Won.jvm.kt`, 'jvm');
  const steps: Step[] = [
    {
      caption: '타깃은 jvm과 js인데 actual은 jvmMain에만 적었어요. JVM으로는 아무 문제 없이 컴파일돼요.',
      highlights: [hl(expected, 'expect fun won'), hl(jvm, 'actual fun won')],
      view: brokenLinks('JVM', true, '내 컴퓨터에서 JVM만 돌려 보면 모르고 지나가요.'),
    },
    {
      caption: `JS로 컴파일하면 멈춰요. 오류: ${errorOf(':no-actual:compileKotlinJs')}`,
      highlights: [hl(expected, 'expect fun won', 'error')],
      view: brokenLinks('JS', false, '오류는 expect가 있는 줄에 나와요. 고칠 곳은 jsMain이에요.'),
      predict: {
        question: '같은 코드를 JS로 컴파일하면?',
        options: ['컴파일되고 실행할 때 멈춰요', '컴파일되지 않아요'],
        answer: 1,
        explain: '짝은 컴파일할 때 찾아요. 없으면 그 타깃의 파일이 아예 만들어지지 않아요.',
      },
    },
  ];
  return { id: 'missing', label: '② 짝이 없을 때', code: [expected, jvm], steps };
}

function wrongShape(): Scenario {
  const expected = codeBlock(`${BROKEN}/wrong-shape/src/commonMain/kotlin/Won.kt`, 'expect');
  const jvm = codeBlock(`${BROKEN}/wrong-shape/src/jvmMain/kotlin/Won.jvm.kt`, 'jvm');
  const comparison = (compared: boolean): TypesView => ({
    type: 'types',
    caption: '짝이 되려면 같아야 하는 것',
    columns: ['살펴보는 것', 'expect', 'actual'],
    changedLabel: '달라요',
    rows: [
      { name: '패키지', type: '없음', note: '없음' },
      { name: '이름', type: 'won', note: 'won' },
      { name: '인자 타입', type: 'Int', note: 'Long', changed: compared },
      { name: '반환 타입', type: 'String', note: 'String' },
    ],
  });
  const steps: Step[] = [
    {
      caption: '이번에는 actual이 있어요. 이름도 반환 타입도 같아요. 컴파일러는 선언의 모양을 하나씩 견줘요.',
      highlights: [hl(expected, 'expect fun won'), hl(jvm, 'actual fun won')],
      view: comparison(false),
    },
    {
      caption: `인자 타입이 달라서 짝으로 보지 않아요. 오류: ${errorOf(':wrong-shape:compileKotlinJvm')}`,
      highlights: [hl(expected, 'expect fun won', 'waiting'), hl(jvm, 'actual fun won', 'error')],
      view: comparison(true),
      predict: {
        question: 'Long은 Int보다 넓어요. 이 actual은 짝이 될까요?',
        options: ['돼요. Int를 넣어도 들어가니까요', '안 돼요. 글자 그대로 같아야 해요'],
        answer: 1,
        explain: '넣을 수 있느냐가 아니라 같은 선언이냐를 봐요. 같은 까닭으로 패키지가 달라도 짝이 되지 않아요.',
      },
    },
  ];
  return { id: 'wrong-shape', label: '③ 모양이 다를 때', code: [expected, jvm], steps };
}

export function build(): SceneData {
  const y = readSceneYml('kmp-expect-actual');
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind,
    learningGoal: y.learning_goal.trim(), model: y.model, modelNote: y.model_note.trim(),
    layers: [{ id: 'platform', label: '플랫폼 (Kotlin Multiplatform)' }],
    scenarios: [matched(), missing(), wrongShape()],
    verifiedWith: y.verified_with, sources: y.sources,
  };
}
