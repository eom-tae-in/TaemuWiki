// V24 Flow 취소와 완료 — take(2)와 코루틴 취소가 끝없는 흐름을 멈추고 정리하는 순서를 보인다.
import type { SceneData } from '../../engine/types.ts';
import { codeBlock, logScenario, readJson, readSceneYml, type Lane, type LogEntry } from '../lib.ts';

interface Trace { source: string; runs: Record<string, LogEntry[]> }

const LABEL = { clock: '시계(flow 블록)', above: 'onCompletion 위', take: 'take(2)', below: 'onCompletion 아래', screen: '화면', outside: '바깥' };
const lane = (id: keyof typeof LABEL, state: Lane['state'], stateText: string, note?: string): Lane => ({ id, label: LABEL[id], state, stateText, note });

export function build(): SceneData {
  const y = readSceneYml('conc-flow-cancellation');
  const trace = readJson<Trace>('.tools/viz/scenes/conc-flow-cancellation/trace.json');
  const clock = codeBlock(trace.source, 'clock');
  const waiting = (id: 'above' | 'below') => lane(id, 'idle', '끝나길 기다림');

  const scenarios = [
    logScenario({
      id: 'take', label: '① take(2)가 멈춰요', note: '시계는 끝없이 도는 흐름이에요.', code: codeBlock(trace.source, 'take-two'), more: [clock], entries: trace.runs.take,
      plans: [
        { text: '시계: 켬', held: '.collect', caption: '수집을 시작하자 시계가 켜졌어요.', lanes: [lane('clock', 'running', '켜는 중'), waiting('above'), lane('take', 'idle', '0개 지나감'), waiting('below'), lane('screen', 'waiting', 'collect 안에 있음')] },
        { text: '화면: 1초', caption: '첫 값이 take를 지나 화면에 왔어요.', lanes: [lane('clock', 'waiting', 'emit 안에서 기다림'), waiting('above'), lane('take', 'waiting', '1개 지나감'), waiting('below'), lane('screen', 'running', '값을 받음')] },
        { text: '화면: 2초', caption: '100ms 뒤 둘째 값이에요. take는 이 값을 건넨 다음 더 받을 생각이 없어요.', lanes: [lane('clock', 'waiting', 'emit 안에서 기다림'), waiting('above'), lane('take', 'waiting', '2개 지나감'), waiting('below'), lane('screen', 'running', '값을 받음')] },
        {
          text: '시계: 끔', held: '.take(2)', caption: 'take가 멈춤을 알리는 예외를 던졌어요. 그 예외가 시계의 emit 줄에서 나와 finally가 실행됐어요.', lanes: [lane('clock', 'suspended', '멈추는 중'), waiting('above'), lane('take', 'running', '위쪽을 취소'), waiting('below'), lane('screen', 'waiting', 'collect 안에 있음')],
          predict: { question: '두 개를 받았어요. while (true)로 도는 시계는?', options: ['셋째 값을 만들고 버린다', '멈추고 finally를 실행한다'], answer: 1, explain: 'take는 필요한 만큼 받으면 위쪽을 취소해요.' },
        },
        {
          text: '완료 위: 중단됨', caption: '시계 바로 아래의 onCompletion이에요. 위쪽이 스스로 끝난 것이 아니라 취소됐으니 cause가 있어요.', lanes: [lane('clock', 'done', '멈춤'), lane('above', 'running', 'cause 있음'), lane('take', 'waiting', '위쪽을 취소'), waiting('below'), lane('screen', 'waiting', 'collect 안에 있음')],
          predict: { question: '두 onCompletion 가운데 먼저 불리는 것은?', options: ['take 위의 것', 'take 아래의 것'], answer: 0, explain: '끝났다는 소식은 위에서 아래로 내려와요.' },
        },
        {
          text: '완료 아래: 정상', caption: 'take는 자기가 던진 예외를 거둬들였어요. 아래에서 보면 두 개를 내고 정상으로 끝난 흐름이라 cause가 null이에요.', lanes: [lane('clock', 'done', '멈춤'), lane('above', 'done', '불림'), lane('take', 'done', '두 개로 끝남'), lane('below', 'running', 'cause 없음'), lane('screen', 'waiting', 'collect 안에 있음')],
          predict: { question: 'take 아래의 onCompletion이 받는 cause는?', options: ['취소 예외', 'null'], answer: 1, explain: '아래쪽에는 "두 개짜리 흐름이 잘 끝났다"로 보여요.' },
        },
        { text: '화면: 다음 줄', caption: 'collect가 보통의 함수처럼 돌아왔어요. 예외는 어디에도 남지 않았어요.', lanes: [lane('clock', 'done', '멈춤'), lane('above', 'done', '불림'), lane('take', 'done', '두 개로 끝남'), lane('below', 'done', '불림'), lane('screen', 'running', '실행 중')] },
      ],
    }),
    logScenario({
      id: 'leave', label: '② 수집하던 코루틴을 취소해요', note: '화면을 닫으면 코루틴이 취소돼요. 흐름을 따로 닫지 않아요.', code: codeBlock(trace.source, 'leave-screen'), more: [clock], entries: trace.runs.leave,
      plans: [
        { text: '시계: 켬', caption: '화면 코루틴이 수집을 시작했어요. 바깥은 250ms를 기다리는 중이에요.', lanes: [lane('clock', 'running', '켜는 중'), lane('screen', 'waiting', 'collect 안에 있음'), lane('outside', 'suspended', 'delay(250)')] },
        { text: '화면: 1초', caption: '값을 받아요.', lanes: [lane('clock', 'waiting', 'emit 안에서 기다림'), lane('screen', 'running', '값을 받음'), lane('outside', 'suspended', 'delay(250)')] },
        { text: '화면: 2초', caption: '100ms예요.', lanes: [lane('clock', 'waiting', 'emit 안에서 기다림'), lane('screen', 'running', '값을 받음'), lane('outside', 'suspended', 'delay(250)')] },
        { text: '화면: 3초', caption: '200ms예요. 다음 값까지 시계는 delay에서 쉬어요.', lanes: [lane('clock', 'waiting', 'emit 안에서 기다림'), lane('screen', 'running', '값을 받음'), lane('outside', 'suspended', 'delay(250)')] },
        { text: '바깥: 화면을 닫음', caption: '250ms예요. 시계는 delay(100)에서 멈춰 있어요. 곧 화면 코루틴을 취소해요.', lanes: [lane('clock', 'suspended', 'delay(100)'), lane('screen', 'waiting', 'collect 안에 있음'), lane('outside', 'running', '실행 중')] },
        {
          text: '시계: 끔', held: 'cancelAndJoin', caption: '시계 코드는 화면 코루틴 안에서 돌고 있었어요. 그래서 코루틴을 취소하자 시계의 delay에서 취소 예외가 나오고 finally가 실행됐어요.', lanes: [lane('clock', 'suspended', '멈추는 중'), lane('screen', 'suspended', '취소되는 중'), lane('outside', 'waiting', 'join')],
          predict: { question: '화면 코루틴만 취소했어요. 시계는?', options: ['계속 돈다', '함께 멈춘다'], answer: 1, explain: '콜드 플로는 수집하는 코루틴이 직접 실행해요. 그 코루틴이 멈추면 흐름도 멈춰요.' },
        },
        { text: '바깥: 다 정리됨', caption: 'cancelAndJoin은 finally까지 끝나기를 기다렸다가 돌아와요.', lanes: [lane('clock', 'done', '멈춤'), lane('screen', 'done', '취소됨'), lane('outside', 'running', '실행 중')] },
      ],
    }),
  ];
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'observed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '실행 기록' }], verifiedWith: y.verified_with, sources: y.sources, scenarios,
  };
}
