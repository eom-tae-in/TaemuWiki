// V28 플랫폼별 컴파일·실행 과정 — 같은 소스가 네 갈래로 나뉘어 실행되는 모습(개념 모델)과 플랫폼별 실제 결과
import type { LanesView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, hl, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/intro/PlatformLayers.kt';

type Lane = LanesView['lanes'][number];
type LaneState = Lane['state'];
type LogLine = NonNullable<LanesView['log']>[number];

const PLATFORMS = ['jvm', 'js', 'wasm', 'native'] as const;
type Platform = (typeof PLATFORMS)[number];
const LABEL: Record<Platform, string> = { jvm: 'JVM', js: 'JavaScript', wasm: 'Wasm', native: '네이티브' };

const COMPILED: Record<Platform, string> = {
  jvm: 'PlatformLayersKt.class — JVM 바이트코드',
  js: 'kai-examples-core.js — JavaScript 코드',
  wasm: 'kai-examples-core-test.wasm + .mjs — Wasm과 그것을 불러오는 JavaScript',
  native: '실행 파일이나 라이브러리 — 그 운영체제·CPU의 기계어',
};
const RUNTIME: Record<Platform, string> = {
  jvm: 'JVM이 바이트코드를 실행해요 (서버, 데스크톱)',
  js: '브라우저나 Node.js가 실행해요',
  wasm: '브라우저나 Node.js 안의 Wasm 가상 머신이 실행해요',
  native: '가상 머신 없이 운영체제가 바로 실행해요 (iOS, 명령줄 도구)',
};

function pipelineScenario(): Scenario {
  const language = codeBlock(SRC, 'language');
  const states: Record<'front' | Platform, { state: LaneState; stateText?: string; note?: string }> = {
    front: { state: 'idle' }, jvm: { state: 'idle' }, js: { state: 'idle' }, wasm: { state: 'idle' }, native: { state: 'idle' },
  };
  const files: LogLine[] = [];
  const view = (): LanesView => ({
    type: 'lanes',
    lanes: [
      { id: 'front', label: '공통 앞부분', ...states.front },
      ...PLATFORMS.map((p) => ({ id: p, label: LABEL[p], ...states[p] })),
    ],
    log: files.map((f) => ({ ...f })),
  });
  const steps: Step[] = [];

  states.front = { state: 'running', stateText: '컴파일 중', note: '소스를 읽고 이름과 타입을 확인하고 있어요' };
  steps.push({
    caption: '소스는 하나예요. 컴파일러의 앞부분이 코드를 읽고, 이름이 무엇을 가리키는지와 타입이 맞는지 확인해요. 문법 오류와 타입 오류는 여기서 나와서, 어느 플랫폼으로 만들든 같은 오류를 봐요.',
    highlights: [hl(language, 'fun ticketPrice(age: Int): Int')], view: view(),
  });

  states.front = { state: 'done', stateText: '✓ 끝', note: '중간 표현(IR)을 만들었어요' };
  steps.push({
    caption: '확인이 끝나면 중간 표현(IR)을 만들어요. 아직 어느 플랫폼의 것도 아닌, 프로그램의 뜻만 담은 자료예요. 여기까지는 플랫폼이 달라도 같은 부분을 함께 써요.',
    highlights: [], view: view(),
  });

  const compile: Record<Platform, string> = {
    jvm: 'JVM용 뒷부분이 중간 표현을 바이트코드로 바꿔요. 파일 이름 뒤에 Kt가 붙은 클래스 파일이 나와요.',
    js: 'JavaScript용 뒷부분은 같은 중간 표현을 JavaScript 코드로 바꿔요. 사람이 읽을 수 있는 글자 파일이에요.',
    wasm: 'Wasm용 뒷부분은 .wasm 파일을 만들어요. 브라우저에서 불러올 수 있게 작은 JavaScript 파일도 함께 나와요.',
    native: '네이티브용 뒷부분은 LLVM이라는 도구를 거쳐 기계어를 만들어요. 그래서 운영체제와 CPU마다 따로 만들어요.',
  };
  for (const p of PLATFORMS) {
    states[p] = { state: 'running', stateText: '컴파일 중', note: '중간 표현을 이 플랫폼의 형태로 바꾸고 있어요' };
    files.forEach((f) => { f.fresh = false; });
    files.push({ actor: p, text: `${LABEL[p]}: ${COMPILED[p]}`, fresh: true });
    steps.push({
      caption: compile[p], highlights: [], view: view(),
      predict: p === 'js' ? {
        question: 'JVM용으로 만든 .class 파일을 브라우저에 주면 실행될까요?',
        options: ['코틀린으로 만들었으니 실행돼요', '브라우저는 바이트코드를 몰라서 따로 만들어야 해요'], answer: 1,
        explain: '브라우저는 JavaScript와 Wasm을 실행해요. 소스는 같아도 결과물은 플랫폼마다 따로 만들어야 해요.',
      } : undefined,
    });
    states[p] = { state: 'done', stateText: '✓ 컴파일 끝', note: '결과물이 나왔어요' };
  }

  files.forEach((f) => { f.fresh = false; });
  for (const p of PLATFORMS) states[p] = { state: 'running', note: RUNTIME[p] };
  steps.push({
    caption: '결과물은 저마다 다른 곳에서 실행돼요. when이 갈래를 고르는 순서처럼 언어가 약속한 것은 같지만, 쓸 수 있는 기능(파일, 화면, 스레드)과 속도의 성격은 실행 환경을 따라가요.',
    highlights: [], view: view(),
  });
  return {
    id: 'pipeline', label: '① 소스 하나, 결과물 넷',
    note: '한 번에 하나씩 보여 주려고 차례로 그렸어요. 실제 빌드에서는 플랫폼마다 컴파일을 따로 돌리고, 필요한 플랫폼만 만들 수 있어요.',
    code: [language], steps,
  };
}

function resultsScenario(): Scenario {
  const language = codeBlock(SRC, 'language');
  const platform = codeBlock(SRC, 'platform');
  const overflow = codeBlock(SRC, 'overflow');
  const log: LogLine[] = [];
  const view = (call: string, common: string, jsResult = common): LanesView => {
    const differs = jsResult !== common;
    log.forEach((line) => { line.fresh = false; });
    log.push({ actor: 'result', text: differs ? `${call} → JavaScript만 ${jsResult}, 나머지는 ${common}` : `${call} → 어디서나 ${common}`, fresh: true });
    return {
      type: 'lanes',
      lanes: PLATFORMS.map((p) => (p === 'js' && differs
        ? { id: p, label: LABEL[p], state: 'running' as const, stateText: '≠ 결과가 달라요', note: jsResult }
        : { id: p, label: LABEL[p], state: 'idle' as const, stateText: '결과', note: common })),
      log: log.map((line) => ({ ...line })),
    };
  };
  const steps: Step[] = [
    {
      caption: 'ticketPrice(18)을 네 플랫폼에서 실행해요. when은 위에서부터 처음 맞는 갈래를 고른다고 언어가 정해 뒀어요. 그래서 어디서나 7000이에요.',
      highlights: [hl(language, 'age < 19')], view: view('ticketPrice(18)', '7000'),
    },
    {
      caption: 'scoreText(5.0)은 JavaScript에서만 "점수: 5"예요. JavaScript의 숫자에는 5와 5.0의 구분이 없어서, 글자로 바꾸면 소수점이 사라져요.',
      highlights: [hl(platform, 'fun scoreText')], view: view('scoreText(5.0)', '"점수: 5.0"', '"점수: 5"'),
      predict: {
        question: 'scoreText(5.0)의 결과는 네 플랫폼에서 같을까요?',
        options: ['같아요', 'JavaScript만 달라요', '넷이 다 달라요'], answer: 1,
        explain: 'Double을 글자로 바꾼 모양은 플랫폼의 숫자 표현을 따라가요. 화면에 보일 모양이 중요하면 자릿수를 직접 정해서 만들어요.',
      },
    },
    {
      caption: 'share(10, 0)은 JVM·Wasm·네이티브에서 예외를 던지지만, Kotlin 2.5.0의 JavaScript에서는 0이 나와요. 나누는 수가 0인지 먼저 확인하면 어느 플랫폼에서나 같은 동작이 돼요.',
      highlights: [hl(platform, 'fun share')], view: view('share(10, 0)', 'ArithmeticException', '0'),
      predict: {
        question: '정수를 0으로 나누면 네 플랫폼에서 다 예외가 날까요?',
        options: ['다 예외가 나요', 'JavaScript에서는 예외 없이 값이 나와요'], answer: 1,
        explain: 'JavaScript의 나눗셈은 0으로 나눠도 멈추지 않아요. 기본 설정으로 만든 코드는 total / people | 0이라서 0이 돼요. 2.5.0에는 JavaScript에서도 예외를 던지게 하는 검사가 실험 기능으로 들어왔어요.',
      },
    },
    {
      caption: 'nextOf(2147483647)은 네 곳에서 모두 −2147483648이에요. 그런데 언어 명세는 넘쳤을 때의 결과를 정하지 않고 플랫폼에 맡겨요. 결과가 같다는 것과 언어가 약속했다는 것은 다른 이야기예요.',
      highlights: [hl(overflow, 'fun nextOf')], view: view('nextOf(2147483647)', '-2147483648'),
    },
  ];
  return {
    id: 'results', label: '② 같은 코드, 다른 결과',
    note: '강조된 칸이 다른 플랫폼과 결과가 다른 곳이에요.',
    code: [language, platform, overflow], steps,
  };
}

export function build(): SceneData {
  const y = readSceneYml('plat-compilation-pipeline');
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'mixed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '컴파일과 실행' }],
    verifiedWith: y.verified_with, sources: y.sources,
    scenarios: [pipelineScenario(), resultsScenario()],
  };
}
