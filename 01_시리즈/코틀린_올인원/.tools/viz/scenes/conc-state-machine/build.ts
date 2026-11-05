// V17 상태 머신 — 실제 실행 기록(trace.json)의 사건 하나가 한 단계가 된다.
// 기록은 examples/concurrency/src/jvmMain/kotlin/conc/trace/TraceMain.kt가 만든다 (CI: :concurrency:verifyTraces).
import type { CodeBlock, Highlight, LanesView, SceneData, Step } from '../../engine/types.ts';
import { codeBlock, lineOf, readJson, readSceneYml } from '../lib.ts';

interface TraceEvent {
  type: 'log' | 'suspend' | 'resume' | 'complete';
  actor?: 'outside' | 'coroutine';
  text?: string;
  line?: number;
  driverLine?: number;
  callback?: boolean;
  thread?: string;
  point?: number;
  jvm?: { continuationClass: string; fields: Record<string, unknown>; chain: string[] };
}
interface Trace { source: string; verified_with: Record<string, string>; events: TraceEvent[] }

const POINT = ['', '①', '②', '③'];
const short = (cls: string) => cls.split('.').at(-1)!.replace('StateMachineDemoKt$', '');
// continuation 사슬의 각 고리를 학습자가 알아볼 이름으로
const chainLabel = (cls: string) => {
  const s = short(cls);
  if (s === 'SafeContinuation') return 'SafeContinuation (pause가 받은 것)';
  if (s.includes('$$inlined$Continuation')) return '완료 콜백 (runTeaDemo)';
  if (s.startsWith('runTeaDemo$tea')) return `${s} (람다 tea)`;
  return s;
};

export function build(): SceneData {
  const y = readSceneYml('conc-state-machine');
  const trace = readJson<Trace>('.tools/viz/scenes/conc-state-machine/trace.json');
  const tea = codeBlock(trace.source, 'make-tea');
  const driver = codeBlock(trace.source, 'driver');
  const blocks: CodeBlock[] = [tea, driver];
  const fileOf = (line: number) => (line >= tea.startLine && line < tea.startLine + tea.lines.length ? tea.file : driver.file);
  const at = (line: number | undefined, kind: Highlight['kind']): Highlight[] => (line ? [{ file: fileOf(line), line, kind }] : []);

  const startLine = lineOf(driver, 'startCoroutine');
  const driverCallName = (line?: number) => (line === startLine ? 'startCoroutine(…)' : 'resumeOnce()');

  const log: LanesView['log'] = [];
  let coroutineState: LanesView['lanes'][number]['state'] = 'idle';
  let lastFields: Record<string, unknown> | null = null;
  let lastJvm: TraceEvent['jvm'] | null = null;
  let suspendedPoint = 0;
  const steps: Step[] = [];

  const machineViews = (note?: string): { language?: LanesView['machine']; jvm?: LanesView['machine'] } => {
    if (!lastJvm) return {};
    const f = lastJvm.fields;
    const values = Object.values(f).map(String);
    const pauserSaved = values.some((v) => v.includes('Pauser'));
    const language: LanesView['machine'] = {
      title: 'continuation에 저장해 둔 것 (개념)',
      fields: [
        { name: '다음에 이어 갈 곳', value: `중단 지점 ${POINT[suspendedPoint]} 다음 (상태 ${f.label})` },
        { name: 'cups', value: '2' },
        { name: 'water', value: '400' },
        { name: 'log', value: '로그 목록' },
        { name: 'pauser', value: pauserSaved ? 'Pauser 객체' : '저장하지 않음 — 이후 코드에서 쓰지 않음', changed: !pauserSaved },
      ],
      note,
    };
    const prev = lastFields;
    const jvm: LanesView['machine'] = {
      title: `${short(lastJvm.continuationClass)}의 필드 (실제 값)`,
      fields: Object.entries(f).map(([k, v]) => ({ name: k, value: v === null ? 'null' : String(v), changed: prev != null && String(prev[k]) !== String(v) })),
      chain: lastJvm.chain.map(chainLabel),
      note: 'label = 다음에 실행할 상태 번호, I$n·L$n = 저장해 둔 지역 변수 자리',
    };
    return { language, jvm };
  };

  const push = (step: Omit<Step, 'view' | 'views'>, lanes: LanesView['lanes'], machineNote?: string) => {
    const m = machineViews(machineNote);
    const base: LanesView = { type: 'lanes', lanes, log: log.map((x, i) => ({ ...x, fresh: i === log.length - 1 && x.fresh })) };
    steps.push({ ...step, view: { ...base, machine: m.language }, views: { jvm: { ...base, machine: m.jvm } } });
    log.forEach((x) => (x.fresh = false));
  };

  const events = trace.events;
  for (let i = 0; i < events.length; i++) {
    const e = events[i];
    if (e.type === 'log' && e.actor === 'outside') {
      log.push({ actor: 'outside', text: e.text!, fresh: true });
      const inCallback = e.callback;
      const lanes: LanesView['lanes'] = [
        { id: 'outside', label: '바깥 코드', state: 'running', note: inCallback ? `완료 콜백 실행 중 — 아직 ${driverCallName(e.driverLine)} 호출 안` : undefined },
        { id: 'coroutine', label: '코루틴', state: coroutineState, note: coroutineState === 'suspended' ? `중단 지점 ${POINT[suspendedPoint]}에서 멈춤` : undefined },
      ];
      const caption = inCallback
        ? `코루틴이 끝나 바깥에서 넘겨 둔 완료 콜백이 불려요. 이 콜백은 아직 두 번째 ${driverCallName(e.driverLine)} 호출 안에서 실행돼요. (스레드: ${e.thread})`
        : coroutineState === 'suspended'
          ? `코루틴이 멈춰 있는 동안 바깥 코드가 다음 줄을 실행해요: "${e.text}" (스레드: ${e.thread})`
          : `바깥 코드가 "${e.text}"를 기록해요. (스레드: ${e.thread})`;
      push({ caption, highlights: [...at(e.line, 'active'), ...(inCallback ? at(e.driverLine, 'waiting') : [])] }, lanes);
    } else if (e.type === 'log' && e.actor === 'coroutine') {
      log.push({ actor: 'coroutine', text: e.text!, fresh: true });
      coroutineState = 'running';
      const lanes: LanesView['lanes'] = [
        { id: 'outside', label: '바깥 코드', state: 'waiting', note: `${driverCallName(e.driverLine)} 호출 안` },
        { id: 'coroutine', label: '코루틴', state: 'running' },
      ];
      const final = e.text!.includes('완성');
      push(
        {
          caption: `코루틴이 "${e.text}"를 기록해요. 바깥 코드는 ${driverCallName(e.driverLine)} 호출 안에 있고, 같은 스레드(${e.thread})에서 실행돼요.`,
          captions: final ? { jvm: `상태 2: 필드 I$0·I$1에서 cups·water를 다시 꺼내 마지막 로그를 써요.` } : undefined,
          highlights: [...at(e.line, 'active'), ...at(e.driverLine, 'waiting')],
          predict: final ? { question: '두 번 멈췄다 재개된 뒤예요. 마지막 줄에 기록될 물의 양은?', options: ['0ml — 멈추는 동안 지역 변수가 사라진다', '400ml — 저장해 둔 water를 꺼내 쓴다'], answer: 1, explain: '중단 직전에 water를 continuation 객체의 필드에 저장했고, 재개하며 꺼냈어요.' } : undefined,
        },
        lanes,
      );
    } else if (e.type === 'suspend') {
      coroutineState = 'suspended';
      suspendedPoint = e.point!;
      const prevFields = lastJvm?.fields ?? null;
      lastJvm = e.jvm!;
      lastFields = prevFields;
      const next = events.slice(i + 1).find((x) => x.type === 'log');
      const returnLine = next?.line;
      const isFirst = e.point === 1;
      push(
        {
          caption: `중단 지점 ${POINT[e.point!]}: pause()가 continuation을 보관하고 COROUTINE_SUSPENDED를 돌려줘요. makeTea도 그 값을 그대로 반환하고, 제어가 ${isFirst ? 'startCoroutine(…)' : 'resumeOnce()'}를 부른 바깥 코드로 돌아가요.`,
          captions: { jvm: `중단 직전에 label = ${e.jvm!.fields.label}로 바꾸고 필요한 지역 변수를 I$·L$ 필드에 저장했어요(${e.point === 2 ? 'log·cups·water는 같은 자리에 다시 넣고, 더 쓰지 않는 pauser의 자리 L$0은 비움' : 'L$0=pauser, L$1=log, I$0=cups, I$1=water'}).` },
          highlights: [...at(e.line, 'suspended'), ...at(returnLine, 'active')],
          predict: isFirst ? { question: 'pause()가 continuation을 보관만 하고 돌아오면, startCoroutine(…) 호출은?', options: ['코루틴이 끝날 때까지 기다린다', '곧바로 반환해 바깥 코드가 다음 줄을 실행한다'], answer: 1, explain: '중단은 "호출한 쪽으로 돌아가는 것"이에요. 스레드는 기다리지 않아요.' } : undefined,
        },
        [
          { id: 'outside', label: '바깥 코드', state: 'running', note: `${isFirst ? 'startCoroutine(…)' : 'resumeOnce()'}이 반환됨 → 다음 줄로` },
          { id: 'coroutine', label: '코루틴', state: 'suspended', note: `중단 지점 ${POINT[e.point!]}에서 멈춤` },
        ],
        e.point === 2 ? '중단 지점 ② 다음 코드는 pauser를 쓰지 않으므로 저장하지 않고 그 자리를 비웠어요.' : undefined,
      );
    } else if (e.type === 'resume') {
      const next = events.slice(i + 1).find((x) => x.type === 'log');
      push(
        {
          caption: `바깥 코드가 resumeOnce()를 불러요. 보관해 둔 continuation이 재개되면서, 코루틴은 이 호출 안에서 중단 지점 ${POINT[e.point!]} 다음부터 이어 실행돼요.`,
          captions: { jvm: `invokeSuspend가 makeTea를 다시 부르고, makeTea는 label(${lastJvm?.fields.label}) 값으로 tableswitch를 건너뛰어 저장된 상태에서 시작해요.` },
          highlights: [...at(next?.driverLine, 'active')],
        },
        [
          { id: 'outside', label: '바깥 코드', state: 'running', note: 'resumeOnce() 호출' },
          { id: 'coroutine', label: '코루틴', state: 'suspended', note: '재개 직전' },
        ],
      );
    } else if (e.type === 'complete') {
      coroutineState = 'done';
      push(
        { caption: 'makeTea가 끝까지 실행되어 Unit을 반환해요. 코루틴이 끝났어요.', highlights: at(lineOf(tea, '차 ${cups}잔 완성'), 'active') },
        [
          { id: 'outside', label: '바깥 코드', state: 'waiting', note: '두 번째 resumeOnce() 호출 안' },
          { id: 'coroutine', label: '코루틴', state: 'done' },
        ],
      );
    }
  }

  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'observed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어' }, { id: 'jvm', label: 'JVM 구현 (관찰값)' }],
    verifiedWith: trace.verified_with, sources: y.sources,
    scenarios: [{ id: 'tea', label: '차 끓이기', code: blocks, steps }],
  };
}
