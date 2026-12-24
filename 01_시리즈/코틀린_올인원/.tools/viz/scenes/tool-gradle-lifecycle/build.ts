// V31 Gradle 생명주기 — 연습 프로젝트의 println이 찍힌 차례로 초기화·구성·실행을 한 줄씩 따라간다.
// 기록은 _examples/lifecycle-lab/record.sh가 만든 golden/gradle-lifecycle.txt다.
import type { GraphView, Highlight, LanesView, Scenario, SceneData, Step } from '../../engine/types.ts';
import { codeBlock, hl, read, readSceneYml, type Lane } from '../lib.ts';

const LAB = '_examples/lifecycle-lab';
const settings = codeBlock(`${LAB}/settings.gradle.kts`, 'settings');
const app = codeBlock(`${LAB}/app/build.gradle.kts`, 'app');
const calendar = codeBlock(`${LAB}/calendar/build.gradle.kts`, 'calendar');
const CODE = [settings, app, calendar];

const PHASES = ['초기화', '구성', '실행'] as const;
type Phase = (typeof PHASES)[number];
const PHASE_NOTE: Record<Phase, string> = {
  초기화: '모듈이 몇 개인지 알아내요',
  구성: '빌드 파일을 읽고 할 일의 목록을 만들어요',
  실행: '목록에 든 태스크를 차례로 해요',
};

interface Plan { text: string; caption: string; highlight: Highlight; predict?: Step['predict'] }

function recordedLines(section: string): string[] {
  const body = read('_examples/golden/gradle-lifecycle.txt').split('## ').find((part) => part.startsWith(`${section}\n`));
  if (!body) throw new Error(`기록이 없습니다: ${section}`);
  return body.trim().split('\n').slice(1);
}

const phaseOf = (line: string): Phase => PHASES['①②③'.indexOf(line[0])];

function phaseLanes(current: Phase, skipped: Phase[] = []): Lane[] {
  const now = PHASES.indexOf(current);
  return PHASES.map((phase, i) => {
    if (skipped.includes(phase)) return { id: phase, label: phase, state: 'idle', stateText: '건너뜀', note: '저장해 둔 결과를 불러왔어요' };
    if (i < now) return { id: phase, label: phase, state: 'done', stateText: '✓ 끝' };
    if (i > now) return { id: phase, label: phase, state: 'idle', stateText: '아직' };
    return { id: phase, label: phase, state: 'running', stateText: '▶ 지금', note: PHASE_NOTE[phase] };
  });
}

function lineSteps(lines: string[], plans: Plan[], skipped: Phase[] = []): Step[] {
  if (lines.join('\n') !== plans.map((plan) => plan.text).join('\n')) throw new Error(`기록과 설명이 다릅니다:\n${lines.join('\n')}`);
  return plans.map((plan, i): Step => ({
    caption: plan.caption,
    highlights: [plan.highlight],
    view: {
      type: 'lanes',
      lanes: phaseLanes(phaseOf(plan.text), skipped),
      log: lines.slice(0, i + 1).map((text, k) => ({ actor: phaseOf(text), text, fresh: k === i })),
    } satisfies LanesView,
    predict: plan.predict,
  }));
}

const taskGraph: GraphView = {
  type: 'graph',
  title: ':app:pack을 시켰을 때의 태스크 그래프',
  rows: [
    [{ id: 'pack', label: ':app:pack', state: 'target' }, { id: 'report', label: ':app:report', state: 'blocked' }],
    [{ id: 'app', label: ':app:compile', x: 0.25, state: 'path' }],
    [{ id: 'calendar', label: ':calendar:compile', x: 0.25, state: 'path' }],
  ],
  edges: [
    { from: 'app', to: 'pack', state: 'path' },
    { from: 'calendar', to: 'app', state: 'path' },
  ],
  note: '화살표의 뿌리가 먼저 끝나요. report는 아무도 부르지 않아 목록에 없어요.',
};

const executionPlans: Plan[] = [
  {
    text: '③ 실행: 달력을 컴파일',
    caption: '그래프의 맨 아래부터 실행해요. calendar의 doLast 블록이 이제야 움직여요.',
    highlight: hl(calendar, 'doLast'),
  },
  {
    text: '③ 실행: 앱을 컴파일',
    caption: 'calendar가 끝났으니 app의 compile 차례예요. dependsOn이 이 차례를 정했어요.',
    highlight: hl(app, '앱을 컴파일'),
  },
  {
    text: '③ 실행: 앱을 묶기',
    caption: '시킨 태스크 pack이 마지막이에요. report의 블록은 준비도 실행도 되지 않았어요.',
    highlight: hl(app, '앱을 묶기'),
  },
];

function firstRun(): Scenario {
  const lines = recordedLines('first');
  const configuration: Plan[] = [
    {
      text: '① 초기화: settings.gradle.kts',
      caption: 'gradlew :app:pack을 실행했어요. 맨 먼저 settings.gradle.kts를 읽어 모듈이 calendar와 app 둘이라는 것을 알아내요.',
      highlight: hl(settings, 'println'),
    },
    {
      text: '② 구성: app',
      caption: 'app의 빌드 파일을 위에서 아래로 실행해요. register로 적은 태스크는 이름만 적어 두고 블록은 열지 않아요.',
      highlight: hl(app, 'println("② 구성: app")'),
    },
    {
      text: '② 구성: calendar',
      caption: 'app의 태스크만 시켰는데 calendar의 빌드 파일도 읽었어요. 누가 누구에게 기대는지 알려면 다 읽어 봐야 해요.',
      highlight: hl(calendar, 'println("② 구성: calendar")'),
      predict: {
        question: 'app의 태스크만 시켰어요. calendar의 빌드 파일도 읽을까요?',
        options: ['네, 읽어요', '아니요, app만 읽어요'],
        answer: 0,
        explain: '어떤 태스크가 필요한지는 빌드 파일을 다 읽어야 알 수 있어요. 그래서 모듈이 늘면 구성 시간도 늘어요.',
      },
    },
    {
      text: '② 구성: app의 compile을 준비',
      caption: 'pack이 compile에 기대고 있어서 compile의 블록을 열었어요. 블록 안의 println은 실행 단계가 아니라 지금 찍혀요.',
      highlight: hl(app, 'compile을 준비'),
      predict: {
        question: 'compile, pack, report 가운데 블록이 열리는 태스크는 무엇일까요?',
        options: ['셋 다', '이번에 필요한 compile과 pack만', '시킨 pack만'],
        answer: 1,
        explain: 'register로 적은 블록은 필요할 때만 열려요. report는 이번 실행에 필요 없어요.',
      },
    },
    {
      text: '② 구성: calendar의 compile을 준비',
      caption: 'app의 compile이 calendar의 compile에 기대서 그 블록도 열었어요.',
      highlight: hl(calendar, 'compile을 준비'),
    },
  ];
  const steps = lineSteps(lines, [...configuration, ...executionPlans]);
  const graphStep: Step = {
    caption: '필요한 태스크를 다 이었더니 이런 그래프가 됐어요. 여기까지가 구성이에요. 아직 아무 일도 하지 않았어요.',
    highlights: [hl(app, 'dependsOn(compile)'), hl(app, 'dependsOn(":calendar:compile")')],
    view: taskGraph,
  };
  steps.splice(configuration.length, 0, graphStep);
  return { id: 'first', label: '① 처음 실행', code: CODE, steps };
}

function cachedRun(): Scenario {
  const storedLines = recordedLines('cache-stored');
  const stored: Step = {
    caption: '--configuration-cache를 붙여 한 번 실행했어요. 찍힌 글자는 처음과 같아요. 다만 구성이 끝났을 때 태스크 그래프를 디스크에 저장했어요.',
    highlights: [],
    view: {
      type: 'lanes',
      lanes: PHASES.map((phase): Lane => ({ id: phase, label: phase, state: 'done', stateText: '✓ 끝', note: phase === '구성' ? '결과를 저장했어요' : undefined })),
      log: storedLines.map((text) => ({ actor: phaseOf(text), text })),
    },
  };
  const steps = lineSteps(recordedLines('cache-reused'), executionPlans, ['초기화', '구성']);
  steps[0] = {
    ...steps[0],
    caption: '같은 명령을 다시 실행했어요. 초기화와 구성의 println이 하나도 찍히지 않고 곧바로 실행이에요. 저장해 둔 그래프를 불러왔어요.',
    predict: {
      question: '같은 명령을 다시 실행하면 맨 먼저 무엇이 찍힐까요?',
      options: ['① 초기화: settings.gradle.kts', '② 구성: app', '③ 실행: 달력을 컴파일'],
      answer: 2,
      explain: '빌드 파일이 그대로라 저장해 둔 그래프를 다시 써요. 빌드 파일의 코드는 한 줄도 실행하지 않아요.',
    },
  };
  return { id: 'cached', label: '② 구성 캐시로 다시 실행', code: CODE, steps: [stored, ...steps] };
}

export function build(): SceneData {
  const y = readSceneYml('tool-gradle-lifecycle');
  return {
    id: y.id,
    code: y.code,
    title: y.title,
    kind: y.kind,
    learningGoal: y.learning_goal.trim(),
    model: y.model,
    modelNote: y.model_note.trim(),
    layers: [{ id: 'platform', label: '플랫폼 (Gradle)' }],
    scenarios: [firstRun(), cachedRun()],
    verifiedWith: y.verified_with,
    sources: y.sources,
  };
}
