// V38 select — 두 줄을 함께 기다리다 먼저 된 하나를 고른다.
import type { SceneData } from '../../engine/types.ts';
import { codeBlock, hl, readJson, readSceneYml, timedScenario, type Lane, type TimedEntry } from '../lib.ts';

interface Trace { source: string; runs: Record<string, TimedEntry[]> }

const lane = (id: string, label: string, state: Lane['state'], stateText: string, note?: string): Lane => ({ id, label, state, stateText, note });
const queue = (id: string, label: string) => (who = '') => lane(id, label, who ? 'waiting' : 'idle', who || '아무도 없음');
const phone = queue('phone', '전화 줄 (첫째 절)');
const visit = queue('visit', '방문 줄 (둘째 절)');
const serving = (who: string, note?: string) => lane('desk', '안내 직원', 'running', `${who} 응대`, note);
const server = (id: string, name: string, state: Lane['state'], text: string, note?: string) => lane(id, `${name} 서버`, state, text, note);
const asking = (state: Lane['state'], text: string, note?: string) => lane('select', 'select', state, text, note);

export function build(): SceneData {
  const y = readSceneYml('conc-select');
  const trace = readJson<Trace>('.tools/viz/scenes/conc-select/trace.json');
  const block = (region: string) => codeBlock(trace.source, region);
  const answer = block('first-answer');
  const ask = [block('ask')];
  const scenarios = [
    timedScenario({
      id: 'desk', label: '① 두 줄, 직원 한 명', note: '한 사람을 응대하는 데 200ms가 걸려요. 끝날 때마다 select로 다음 손님을 골라요.', code: block('desk'), more: [block('busy-day')], entries: trace.runs.desk,
      plans: [
        { time: 100, caption: '아무도 없어서 select가 기다리다가, 민지의 전화가 오자 바로 골랐어요.', lanes: [phone(), visit(), serving('민지')] },
        { time: 200, caption: '직원이 바쁜 사이에 준호가 찾아왔어요.', lanes: [phone(), visit('준호'), serving('민지')] },
        { time: 250, caption: '서연의 전화도 왔어요. 준호보다 늦었어요.', lanes: [phone('서연'), visit('준호'), serving('민지')] },
        { time: 300, caption: '둘 다 준비돼 있으면 먼저 적은 절이 이겨요. 늦게 온 서연이 먼저예요.', lanes: [phone(), visit('준호'), serving('서연', '첫째 절이 우선')], predict: { question: '준호(방문)가 서연(전화)보다 먼저 왔어요. 직원은 누구를 고를까요?', options: ['먼저 온 준호', '전화인 서연', '둘 다'], answer: 1, explain: 'select는 온 시각을 모르고, 적힌 차례로 살펴요. 고르는 것은 하나뿐이에요.' } },
        { time: 350, caption: '방문 줄에 지우가 섰어요.', lanes: [phone(), visit('준호, 지우'), serving('서연')] },
        { time: 450, caption: '또 전화예요.', lanes: [phone('하준'), visit('준호, 지우'), serving('서연')] },
        { time: 500, caption: '준호는 300ms째 기다리는데 또 전화가 먼저예요. 전화가 끊이지 않으면 방문 손님은 계속 밀려요.', lanes: [phone(), visit('준호, 지우'), serving('하준')], predict: { question: '500ms에 직원이 고를 사람은?', options: ['오래 기다린 준호', '방금 전화한 하준'], answer: 1, explain: '이번에도 첫째 절이 준비돼 있어요.' } },
        { time: 700, caption: '전화가 비고서야 준호 차례예요. 200ms에 와서 700ms에 응대받았어요.', lanes: [phone(), visit('지우'), serving('준호')] },
        { time: 900, caption: '같은 줄 안에서는 온 차례대로예요.', lanes: [phone(), visit(), serving('지우')] },
      ],
    }),
    timedScenario({
      id: 'answer', label: '② 먼저 온 답 쓰기', note: '서울은 200ms, 부산은 120ms가 걸려요. 300ms까지 기다려요.', code: answer, more: ask, entries: trace.runs.answer,
      plans: [
        { time: 0, caption: '두 서버에 함께 묻고, 세 절을 걸어 두고 기다려요. 서울의 답, 부산의 답, 300ms예요.', lanes: [server('seoul', '서울', 'running', '답하는 중'), server('busan', '부산', 'running', '답하는 중'), asking('suspended', '기다림', '절 3개')] },
        { time: 120, caption: '부산이 먼저 답해서 골랐어요. 서울은 아직 일하는 중이라 cancel로 직접 멈춰야 해요.', highlights: [hl(answer, 'servers.forEach', 'waiting')], lanes: [server('seoul', '서울', 'done', '취소함', '직접 cancel'), server('busan', '부산', 'done', '골라짐'), asking('done', '부산 서버의 답')], predict: { question: '부산이 골라졌어요. 서울에 물어본 일은?', options: ['select가 취소해 준다', '내가 취소할 때까지 계속한다'], answer: 1, explain: 'select는 기다림만 거둬요. async로 시작한 일은 내 책임이에요.' } },
      ],
    }),
    timedScenario({
      id: 'timeout', label: '③ 둘 다 늦으면', note: '이번에는 서울 500ms, 부산 400ms예요.', code: answer, more: ask, entries: trace.runs.timeout,
      plans: [
        { time: 0, caption: '똑같이 묻고 기다려요.', lanes: [server('seoul', '서울', 'running', '답하는 중'), server('busan', '부산', 'running', '답하는 중'), asking('suspended', '기다림', '절 3개')] },
        { time: 300, caption: '아무도 답하지 않아 onTimeout이 골라졌어요. 예외가 아니라 값을 돌려줘요.', highlights: [hl(answer, 'onTimeout', 'waiting')], lanes: [server('seoul', '서울', 'done', '취소함', '직접 cancel'), server('busan', '부산', 'done', '취소함', '직접 cancel'), asking('done', '답 없음')], predict: { question: '300ms가 됐어요. firstAnswer는?', options: ['예외를 던진다', '"답 없음"을 고른다', '400ms까지 기다린다'], answer: 1, explain: 'onTimeout도 절 하나예요. 먼저 된 것이 시간이었어요.' } },
      ],
    }),
  ];
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'observed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '실행 기록' }], verifiedWith: y.verified_with, sources: y.sources, scenarios,
  };
}
