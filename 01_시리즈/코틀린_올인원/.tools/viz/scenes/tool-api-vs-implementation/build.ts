// V32 api vs implementation — calendar를 고칠 때 세 모듈 가운데 어느 것이 다시 컴파일되는지 보여준다.
// 상태는 _examples/gradle-lab에서 :app:run을 실행해 compileKotlin 태스크의 결과를 본 것이다.
import type { SceneData, Scenario, LanesView } from '../../engine/types.ts';
import { codeBlock, hl, readSceneYml, type Lane } from '../lib.ts';

const LAB = '_examples/gradle-lab';
type ModuleName = 'app' | 'planner' | 'calendar';
const MODULES: ModuleName[] = ['app', 'planner', 'calendar'];

const moduleLane = (name: ModuleName, compiled: ModuleName[] | null, notes: Partial<Record<ModuleName, string>>): Lane => ({
  id: name,
  label: name,
  state: compiled?.includes(name) ? 'running' : 'idle',
  stateText: compiled === null ? '쉬는 중' : compiled.includes(name) ? '▶ 다시 컴파일' : '✓ 그대로 씀 (UP-TO-DATE)',
  note: notes[name],
});
const modules = (compiled: ModuleName[] | null, notes: Partial<Record<ModuleName, string>> = {}): LanesView => ({
  type: 'lanes',
  lanes: MODULES.map((name) => moduleLane(name, compiled, notes)),
});

function hidden(): Scenario {
  const planner = codeBlock(`${LAB}/planner/build.gradle.kts`, 'dependencies');
  const holidays = codeBlock(`${LAB}/calendar/src/main/kotlin/lab/calendar/Holidays.kt`, 'holidays');
  return {
    id: 'implementation',
    label: '① implementation으로 감추기',
    code: [planner, holidays],
    steps: [
      {
        caption: 'app은 planner를, planner는 calendar를 써요. planner가 implementation으로 이어서 app은 calendar의 이름을 몰라요.',
        highlights: [hl(planner, 'implementation(project(":calendar"))')],
        view: modules(null, { app: 'planner만 보여요', planner: 'calendar가 보여요' }),
      },
      {
        caption: 'nextHoliday의 본문에서 기록하는 글자만 고쳤어요. 밖에서 보이는 모양이 그대로라 calendar만 다시 컴파일돼요.',
        highlights: [hl(holidays, 'log.debug'), hl(holidays, 'public fun nextHoliday', 'waiting')],
        view: modules(['calendar'], { calendar: '본문만 바뀜' }),
        predict: {
          question: 'calendar의 함수 안쪽만 고치고 앱을 다시 실행하면 어느 모듈이 컴파일될까요?',
          options: ['셋 다', 'calendar와 planner', 'calendar만'],
          answer: 2,
          explain: 'planner가 보는 것은 calendar의 공개된 모양이에요. 그것이 그대로라 다시 컴파일할 까닭이 없어요.',
        },
      },
      {
        caption: '이번에는 calendar에 공개 함수를 하나 더했어요. planner는 그 모양을 보니 다시 컴파일되고, app은 calendar를 모르니 그대로예요.',
        highlights: [hl(holidays, 'public fun nextHoliday'), hl(planner, 'implementation(project(":calendar"))', 'waiting')],
        view: modules(['planner', 'calendar'], { calendar: '공개된 모양이 바뀜', app: 'calendar가 안 보여요' }),
        predict: {
          question: 'calendar에 공개 함수를 더하면 app은 다시 컴파일될까요?',
          options: ['네, 아래에 있는 것이 바뀌었으니까요', '아니요, app은 calendar를 못 봐요'],
          answer: 1,
          explain: 'planner의 공개된 모양은 그대로예요. implementation이 변화를 막아 줘요.',
        },
      },
    ],
  };
}

function exposed(): Scenario {
  const planner = codeBlock(`${LAB}/planner/build.gradle.kts`, 'dependencies');
  const holidays = codeBlock(`${LAB}/calendar/src/main/kotlin/lab/calendar/Holidays.kt`, 'holidays');
  return {
    id: 'api',
    label: '② api로 내놓기',
    code: [planner, holidays],
    steps: [
      {
        caption: '주석에 적힌 대로 implementation을 api로 바꿨어요. 이제 app도 calendar를 봐요. 보이는 것이 늘어서 app이 다시 컴파일돼요.',
        highlights: [hl(planner, 'implementation(project(":calendar"))')],
        view: modules(['app'], { app: 'planner와 calendar가 보여요' }),
      },
      {
        caption: 'calendar의 본문만 고쳤어요. api로 이어도 공개된 모양이 그대로면 calendar만 컴파일돼요.',
        highlights: [hl(holidays, 'log.debug')],
        view: modules(['calendar'], { calendar: '본문만 바뀜' }),
        predict: {
          question: 'api로 이은 상태에서 calendar의 본문만 고치면 어느 모듈이 컴파일될까요?',
          options: ['calendar만', '셋 다'],
          answer: 0,
          explain: 'api가 넓히는 것은 보이는 범위예요. 보이는 모양이 그대로면 아무도 다시 컴파일하지 않아요.',
        },
      },
      {
        caption: 'calendar에 공개 함수를 더했어요. 이번에는 app까지 셋 다 다시 컴파일돼요. 위로 모듈이 더 있다면 거기까지 이어져요.',
        highlights: [hl(holidays, 'public fun nextHoliday')],
        view: modules(['app', 'planner', 'calendar'], { calendar: '공개된 모양이 바뀜', app: 'calendar가 보여요' }),
      },
    ],
  };
}

export function build(): SceneData {
  const y = readSceneYml('tool-api-vs-implementation');
  return {
    id: y.id,
    code: y.code,
    title: y.title,
    kind: y.kind,
    learningGoal: y.learning_goal.trim(),
    model: y.model,
    modelNote: y.model_note.trim(),
    layers: [{ id: 'platform', label: '플랫폼 (Gradle)' }],
    scenarios: [hidden(), exposed()],
    verifiedWith: y.verified_with,
    sources: y.sources,
  };
}
