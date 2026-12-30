// V25 StateFlow와 SharedFlow — 일찍 온 사람, 늦게 온 사람, 느린 사람이 받는 값을 견준다.
import type { SceneData } from '../../engine/types.ts';
import { codeBlock, readJson, readSceneYml, timedScenario, type Lane, type TimedEntry } from '../lib.ts';

interface Trace { source: string; runs: Record<string, TimedEntry[]> }

const lane = (id: string, label: string, state: Lane['state'], stateText: string, note?: string): Lane => ({ id, label, state, stateText, note });
const holds = (value: string, note?: string) => lane('flow', '흐름이 들고 있는 값', 'running', value, note);
const minji = (state: Lane['state'], text: string, note?: string) => lane('minji', '민지', state, text, note);
const junho = (state: Lane['state'], text: string, note?: string) => lane('junho', '준호', state, text, note);
const notYet = junho('idle', '아직 안 옴');

export function build(): SceneData {
  const y = readSceneYml('conc-state-shared-flow');
  const trace = readJson<Trace>('.tools/viz/scenes/conc-state-shared-flow/trace.json');
  const block = (region: string) => codeBlock(trace.source, region);
  const chatPlans = (kept: string[]) => [
    { time: 100, caption: '첫 말이에요. 듣고 있던 민지가 받아요.', lanes: [holds(kept[0]), minji('running', '안녕'), notYet] },
    { time: 200, caption: '같은 말을 또 했는데 이번에도 전해졌어요. SharedFlow는 앞 값과 같은지 보지 않아요.', lanes: [holds(kept[1]), minji('running', '안녕', '두 번째'), notYet], predict: { question: '"안녕"을 한 번 더 보내요. 민지는?', options: ['또 받는다', '같은 값이라 안 받는다'], answer: 0, explain: '대화에서는 같은 말을 두 번 하는 것도 일어난 일이에요. StateFlow와 다른 점이에요.' } },
    { time: 300, caption: '세 번째 말이에요.', lanes: [holds(kept[2]), minji('running', '밥 먹자'), notYet] },
  ];
  const lastTalk = (kept: string) => ({ time: 500, caption: '이제부터는 둘이 똑같이 받아요.', lanes: [holds(kept), minji('running', '갈게'), junho('running', '갈게')] });
  const scenarios = [
    timedScenario({
      id: 'state', label: '① StateFlow: 늦게 온 사람', note: '전광판에 1, 1, 2를 차례로 넣고, 준호는 400ms에 와요.', code: block('state-late'), entries: trace.runs.state,
      plans: [
        { time: 0, caption: '아직 아무도 골을 안 넣었는데 민지가 0을 받았어요. StateFlow에는 처음부터 값이 있어요.', lanes: [holds('0'), minji('running', '0'), notYet] },
        { time: 100, caption: '값이 바뀌자 민지가 받아요.', lanes: [holds('1'), minji('running', '1'), notYet] },
        { time: 200, caption: '1이 들어 있는데 또 1을 넣었어요. 민지에게는 아무 일도 없어요. 상태는 달라지지 않았으니까요.', lanes: [holds('1', '같은 값이라 그대로'), minji('waiting', '1을 보는 중'), notYet], predict: { question: '1이 들어 있는 전광판에 1을 또 넣어요. 민지에게 1이 또 갈까요?', options: ['간다', '안 간다'], answer: 1, explain: 'StateFlow는 equals로 견줘서 같으면 무시해요.' } },
        { time: 300, caption: '2로 바뀌었어요.', lanes: [holds('2'), minji('running', '2'), notYet] },
        { time: 400, caption: '늦게 온 준호는 지금 값인 2를 바로 받아요. 0과 1은 못 받지만, 지금 점수를 아는 데는 충분해요.', lanes: [holds('2'), minji('waiting', '2를 보는 중'), junho('running', '2')], predict: { question: '400ms에 온 준호가 처음 받는 값은?', options: ['0부터 차례로', '2 하나', '다음에 바뀔 때까지 없음'], answer: 1, explain: '새 구독자는 지금 값 하나를 받아요.' } },
      ],
    }),
    timedScenario({
      id: 'slow', label: '② StateFlow: 느린 사람', note: '전광판은 100ms마다 바뀌고, 민지는 하나를 보는 데 250ms가 걸려요.', code: block('state-slow'), entries: trace.runs.slow,
      plans: [
        { time: 0, caption: '민지가 0을 보기 시작해요.', lanes: [holds('0'), minji('running', '0을 보는 중')] },
        { time: 100, caption: '전광판은 민지를 기다리지 않아요.', lanes: [holds('1'), minji('running', '0을 보는 중')] },
        { time: 200, caption: '1은 아무도 못 본 채 2로 바뀌었어요.', lanes: [holds('2'), minji('running', '0을 보는 중')] },
        { time: 250, caption: '고개를 든 민지에게는 2가 보여요. 1은 건너뛰었어요.', lanes: [holds('2'), minji('running', '2를 보는 중', '1을 건너뜀')], predict: { question: '민지가 0을 다 보고 고개를 들었어요. 다음에 받는 값은?', options: ['1', '2', '1과 2를 차례로'], answer: 1, explain: '쌓아 두지 않아요. 지금 값만 있어요.' } },
        { time: 300, caption: '또 바뀌고 있어요.', lanes: [holds('3'), minji('running', '2를 보는 중')] },
        { time: 400, caption: '마지막 값이에요.', lanes: [holds('4'), minji('running', '2를 보는 중')] },
        { time: 500, caption: '3을 건너뛰고 4를 받았어요. 중간은 놓쳐도 마지막 값은 꼭 받아요.', lanes: [holds('4'), minji('running', '4를 보는 중', '3을 건너뜀')] },
      ],
    }),
    timedScenario({
      id: 'chat', label: '③ SharedFlow: replay = 0', note: '대화방에 세 번 말하고, 준호는 400ms에 들어와요.', code: block('chat'), entries: trace.runs.chat,
      plans: [
        ...chatPlans(['없음', '없음', '없음']),
        { ...lastTalk('없음'), caption: '400ms에 들어온 준호는 그동안 조용했어요. 들어온 뒤의 말부터 받아요.', predict: { question: '400ms에 들어온 준호가 처음 받는 말은?', options: ['안녕', '밥 먹자', '갈게'], answer: 2, explain: 'replay가 0이면 지난 말은 어디에도 남아 있지 않아요.' } },
      ],
    }),
    timedScenario({
      id: 'replay', label: '④ SharedFlow: replay = 2', note: '같은 대화방인데 마지막 두 마디를 남겨 둬요.', code: block('chat'), entries: trace.runs.replay,
      plans: [
        ...chatPlans(['안녕', '안녕, 안녕', '안녕, 밥 먹자']),
        { time: 400, caption: '들어오자마자 남아 있던 두 마디를 차례로 받아요. 이미 받은 민지에게는 다시 가지 않아요.', lanes: [holds('안녕, 밥 먹자'), minji('waiting', '다음 말을 기다림'), junho('running', '안녕, 밥 먹자')], predict: { question: 'replay = 2인 방에 준호가 들어와요.', options: ['세 마디를 다 받는다', '마지막 두 마디를 받는다', '민지까지 다시 받는다'], answer: 1, explain: 'replay는 새로 온 사람에게만, 마지막 몇 개를 보여 주는 거예요.' } },
        lastTalk('밥 먹자, 갈게'),
      ],
    }),
  ];
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'observed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '실행 기록' }], verifiedWith: y.verified_with, sources: y.sources, scenarios,
  };
}
