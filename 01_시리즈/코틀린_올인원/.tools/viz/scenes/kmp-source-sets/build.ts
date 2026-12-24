// V29 소스셋 계층 — 타깃 하나를 컴파일할 때 함께 들어가는 소스셋을 나무에서 짚는다.
// 나무와 컴파일 목록은 _examples/kmp-lab/tree/record.sh가 만든 golden/kmp-source-sets.txt에서 읽는다.
import type { GraphView, Scenario, SceneData, Step } from '../../engine/types.ts';
import { codeBlock, hl, read, readSceneYml } from '../lib.ts';

const targets = codeBlock('_examples/kmp-lab/tree/build.gradle.kts', 'targets');
const [edgeText, partText] = read('_examples/golden/kmp-source-sets.txt').split('## compilations\n');

const EDGES = edgeText.split('\n').filter((line) => /^\w+Main <- \w/.test(line)).map((line) => {
  const [from, to] = line.split(' <- ');
  return { from, to };
});

/** 타깃 이름과 빌드 파일에서 그 타깃을 적은 줄 */
const TARGET_LINE: Record<string, string> = {
  jvm: 'jvm()', js: 'js {', wasmJs: 'wasmJs {',
  iosArm64: 'iosArm64()', iosSimulatorArm64: 'iosSimulatorArm64()', macosArm64: 'macosArm64()', linuxX64: 'linuxX64()',
};

function setsOf(part: string): string[] {
  const line = partText.split('\n').find((text) => text.startsWith(`${part}: `));
  if (!line) throw new Error(`기록에 없는 컴파일: ${part}`);
  return line.slice(part.length + 2).split(', ');
}

const ROWS: [string, number][][] = [
  [['commonMain', 0.42]],
  [['jvmMain', 0.08], ['webMain', 0.32], ['nativeMain', 0.68]],
  [['jsMain', 0.2], ['wasmJsMain', 0.42], ['appleMain', 0.66], ['linuxMain', 0.9]],
  [['iosMain', 0.38], ['macosMain', 0.66], ['linuxX64Main', 0.9]],
  [['iosArm64Main', 0.15], ['iosSimulatorArm64Main', 0.48], ['macosArm64Main', 0.84]],
];

function tree(chosen: string[], blocked: string[] = [], note?: string): GraphView {
  const drawn = new Set(ROWS.flat().map(([name]) => name));
  for (const { from, to } of EDGES) if (!drawn.has(from) || !drawn.has(to)) throw new Error(`그리지 않은 소스셋: ${from}, ${to}`);
  const leaf = chosen[0];
  return {
    type: 'graph',
    title: '타깃 일곱 개가 만든 소스셋 (이름 뒤의 Main은 뺐어요)',
    rows: ROWS.map((row) => row.map(([id, x]) => ({
      id, label: id.replace('Main', ''), x,
      state: blocked.includes(id) ? 'blocked' : id === leaf ? 'target' : chosen.includes(id) ? 'path' : undefined,
    }))),
    edges: EDGES.map(({ from, to }) => ({ from, to, state: chosen.includes(from) && chosen.includes(to) ? 'path' : undefined })),
    note,
  };
}

function targetScenario(): Scenario {
  const steps: Step[] = [
    {
      caption: '타깃 일곱 개만 적었어요. 그런데 소스셋은 테스트용을 빼고도 열넷이 생겼어요. 타깃마다 하나씩, 그리고 비슷한 타깃끼리 나눠 쓰는 자리가 더 생겼어요.',
      highlights: [hl(targets, 'kotlin {')],
      view: tree([]),
    },
    {
      caption: 'JVM으로 컴파일해요. jvmMain과 commonMain, 이렇게 둘이 함께 들어가요. 따로 만들어 합치는 게 아니라 한 번에 컴파일해요.',
      highlights: [hl(targets, 'jvm()')],
      view: tree(setsOf('jvm/main')),
    },
    {
      caption: '자바스크립트로 컴파일해요. 이번에는 webMain도 들어가요. js와 wasmJs가 나눠 쓰는 자리예요.',
      highlights: [hl(targets, 'js {')],
      view: tree(setsOf('js/main')),
      predict: {
        question: 'js 타깃을 컴파일할 때 들어가는 소스셋은?',
        options: ['jsMain과 commonMain', 'jsMain, webMain, commonMain', 'jsMain, wasmJsMain, commonMain'],
        answer: 1,
        explain: '화살표를 따라 위로 만나는 것이 모두 들어가요. 옆에 있는 wasmJsMain은 길 위에 없어요.',
      },
    },
    {
      caption: '아이폰 기기용이에요. 다섯 층이 한꺼번에 들어가요. 보통 맨 아래는 비워 두고 iosMain에 적어요.',
      highlights: [hl(targets, 'iosArm64()')],
      view: tree(setsOf('iosArm64/main')),
    },
    {
      caption: '시뮬레이터용이에요. 맨 아래만 다르고 위의 넷은 기기용과 같아요. 그래서 iosMain에 한 번만 적으면 둘 다 써요.',
      highlights: [hl(targets, 'iosSimulatorArm64()')],
      view: tree(setsOf('iosSimulatorArm64/main')),
    },
  ];
  return { id: 'targets', label: '① 타깃을 고르면', code: [targets], steps };
}

function placeScenario(): Scenario {
  const users = (set: string) => Object.keys(TARGET_LINE).filter((name) => setsOf(`${name}/main`).includes(set));
  const place = (set: string, below: string[], blocked: string[], caption: string, note: string, predict?: Step['predict']): Step => ({
    caption, highlights: users(set).map((name) => hl(targets, TARGET_LINE[name])), view: tree([set, ...below], blocked, note), predict,
  });
  const steps: Step[] = [
    place('commonMain', [], [], '값 계산처럼 어디서나 같은 코드는 commonMain에 둬요. 일곱 타깃이 다 써요. 대신 java.io.File 같은 플랫폼 기능은 못 써요.', '여기 적은 코드는 화살표를 거슬러 내려가 일곱 타깃에 다 들어가요.'),
    place('webMain', ['jsMain', 'wasmJsMain'], ['jvmMain', 'nativeMain'], '브라우저 함수를 부르는 코드예요. webMain에 두면 js와 wasmJs가 함께 써요.', 'JVM과 네이티브 컴파일에는 들어가지 않아요.'),
    place('appleMain', ['iosMain', 'macosMain', 'iosArm64Main', 'iosSimulatorArm64Main', 'macosArm64Main'], ['linuxMain'], '애플의 Foundation을 부르는 코드예요. appleMain에 두면 아이폰, 시뮬레이터, 맥이 함께 써요.', '리눅스에는 Foundation이 없어요. nativeMain에 두면 리눅스에서 컴파일되지 않아요.', {
      question: '아이폰과 맥에서만 쓰는 코드예요. 어디에 둘까요?',
      options: ['iosMain', 'appleMain', 'nativeMain'],
      answer: 1,
      explain: 'iosMain은 맥이 못 보고, nativeMain은 리눅스까지 들어가요. 쓰는 타깃을 모두 덮는 것 가운데 가장 아래를 골라요.',
    }),
  ];
  return { id: 'place', label: '② 코드를 둘 자리', code: [targets], steps };
}

export function build(): SceneData {
  const y = readSceneYml('kmp-source-sets');
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind,
    learningGoal: y.learning_goal.trim(), model: y.model, modelNote: y.model_note.trim(),
    layers: [{ id: 'platform', label: '플랫폼 (Kotlin Multiplatform)' }],
    scenarios: [targetScenario(), placeScenario()],
    verifiedWith: y.verified_with, sources: y.sources,
  };
}
