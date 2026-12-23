// V22 Flow 수집 — 값 하나가 flow 블록, map, collect를 지나는 순서와, 수집할 때마다 처음부터 다시 실행되는 모습을 보인다.
import type { SceneData } from '../../engine/types.ts';
import { codeBlock, logScenario, readJson, readSceneYml, type Lane, type LogEntry } from '../lib.ts';

interface Trace { source: string; runs: Record<string, LogEntry[]> }

const LABEL = { source: 'flow { } 블록', map: 'map', screen: '화면(수집하는 쪽)' };
const lane = (id: keyof typeof LABEL, state: Lane['state'], stateText: string, note?: string): Lane => ({ id, label: LABEL[id], state, stateText, note });

const loading = (screen: string): Lane[] => [lane('source', 'running', '내려받는 중'), lane('map', 'idle', '값을 기다림'), lane('screen', 'waiting', screen)];
const decorating = (screen: string): Lane[] => [lane('source', 'waiting', 'emit이 돌아오길 기다림'), lane('map', 'running', '다듬는 중'), lane('screen', 'waiting', screen)];
const showing = (): Lane[] => [lane('source', 'waiting', 'emit이 돌아오길 기다림'), lane('map', 'waiting', 'emit이 돌아오길 기다림'), lane('screen', 'running', '값을 받음')];

export function build(): SceneData {
  const y = readSceneYml('conc-cold-flow');
  const trace = readJson<Trace>('.tools/viz/scenes/conc-cold-flow/trace.json');
  const pages = codeBlock(trace.source, 'pages');
  const once = codeBlock(trace.source, 'read-once');
  const twice = codeBlock(trace.source, 'read-twice');

  const scenarios = [
    logScenario({
      id: 'once', label: '① 한 번 수집해요', note: '두 쪽을 내려받아 제목을 다듬고 화면에 보여 줘요.', code: once, more: [pages], entries: trace.runs.once,
      plans: [
        { text: '화면: 흐름을 만듦', caption: 'titles()를 불렀지만 내려받기는 시작하지 않았어요. 받은 것은 "이렇게 만들어라"라는 계획뿐이에요.', lanes: [lane('source', 'idle', '시작 안 함'), lane('map', 'idle', '시작 안 함'), lane('screen', 'running', '실행 중')] },
        {
          text: '내려받기: 1쪽', held: 'titles.collect', caption: 'collect를 부르자 그제야 flow 블록이 돌기 시작해요. 화면의 코루틴이 직접 이 블록을 실행해요.', lanes: loading('collect 안에 있음'),
          predict: { question: 'collect를 불렀어요. 다음에 찍히는 줄은?', options: ['화면: 《1쪽》 보여 줌', '내려받기: 1쪽', '화면: 다음 줄'], answer: 1, explain: '만들 때 실행하지 않았으니, 수집하는 지금 처음부터 실행해요.' },
        },
        {
          text: '다듬기: 1쪽', held: 'titles.collect', caption: 'emit이 값을 map에 건네요. flow 블록은 emit 줄에 서서 이 값이 끝까지 가기를 기다려요.', lanes: decorating('collect 안에 있음'),
          predict: { question: '1쪽을 내려받았어요. 다음은?', options: ['내려받기: 2쪽', '다듬기: 1쪽'], answer: 1, explain: '두 쪽을 다 받아 두고 다듬는 것이 아니에요. 하나가 끝까지 지나가요.' },
        },
        { text: '화면: 《1쪽》 보여 줌', caption: '다듬은 값이 collect의 람다에 도착했어요. 이 람다가 끝나야 emit이 돌아가요.', lanes: showing() },
        { text: '내려받기: 2쪽', held: 'titles.collect', caption: 'emit이 돌아왔으니 for가 한 바퀴 더 돌아요.', lanes: loading('collect 안에 있음') },
        { text: '다듬기: 2쪽', held: 'titles.collect', caption: '둘째 값도 같은 길을 가요.', lanes: decorating('collect 안에 있음') },
        { text: '화면: 《2쪽》 보여 줌', caption: '둘째 값이 도착했어요.', lanes: showing() },
        { text: '내려받기: 끝', held: 'titles.collect', caption: '보낼 것이 더 없어서 블록이 끝까지 갔어요. 블록이 끝나면 흐름도 끝나요.', lanes: [lane('source', 'running', '마지막 줄'), lane('map', 'idle', '값을 기다림'), lane('screen', 'waiting', 'collect 안에 있음')] },
        {
          text: '화면: 다음 줄', caption: '흐름이 끝나야 collect가 돌아와요. 그래서 이 줄이 맨 마지막이에요.', lanes: [lane('source', 'done', '끝남'), lane('map', 'done', '끝남'), lane('screen', 'running', '실행 중')],
          predict: { question: '"화면: 다음 줄"은 언제 찍히나요?', options: ['collect를 부른 직후', '흐름이 다 끝난 뒤'], answer: 1, explain: 'collect는 중단 함수예요. 값을 다 받을 때까지 돌아오지 않아요.' },
        },
      ],
    }),
    logScenario({
      id: 'twice', label: '② 두 번 수집해요', note: '같은 흐름에서 첫 쪽만 꺼낸 다음, 쪽수를 세요.', code: twice, more: [pages], entries: trace.runs.twice,
      plans: [
        { text: '내려받기: 1쪽', held: 'titles.first()', caption: 'first()도 수집이에요. 블록이 처음부터 실행돼요.', lanes: loading('first() 안에 있음') },
        { text: '다듬기: 1쪽', held: 'titles.first()', caption: '첫 값을 다듬어요.', lanes: decorating('first() 안에 있음') },
        {
          text: '화면: 첫 쪽은 《1쪽》', caption: 'first()는 하나를 받자마자 흐름을 멈췄어요. "내려받기: 2쪽"도 "내려받기: 끝"도 없어요.',
          lanes: [lane('source', 'done', '중간에 멈춤'), lane('map', 'done', '중간에 멈춤'), lane('screen', 'running', '값을 받음')],
          predict: { question: '첫 값이 도착했어요. 다음에 찍히는 줄은?', options: ['내려받기: 2쪽', '화면: 첫 쪽은 《1쪽》'], answer: 1, explain: 'first()는 필요한 만큼만 받고 위쪽을 취소해요.' },
        },
        {
          text: '내려받기: 1쪽', held: 'titles.count()', caption: 'count()가 새로 수집해요. 이미 받았던 1쪽을 다시 내려받아요.', lanes: loading('count() 안에 있음'),
          predict: { question: '같은 titles를 두 번째로 수집해요. 다음은?', options: ['내려받기: 1쪽', '내려받기: 2쪽', '저장된 1쪽을 바로 받음'], answer: 0, explain: '흐름은 받은 값을 기억하지 않아요. 수집할 때마다 블록을 처음부터 실행해요.' },
        },
        { text: '다듬기: 1쪽', held: 'titles.count()', caption: 'map도 다시 실행돼요. 세기만 하는데도 다듬는 일을 해요.', lanes: decorating('count() 안에 있음') },
        { text: '내려받기: 2쪽', held: 'titles.count()', caption: '이번에는 끝까지 가요.', lanes: loading('count() 안에 있음') },
        { text: '다듬기: 2쪽', held: 'titles.count()', caption: '둘째 값이에요.', lanes: decorating('count() 안에 있음') },
        { text: '내려받기: 끝', held: 'titles.count()', caption: '블록이 끝까지 갔어요.', lanes: [lane('source', 'running', '마지막 줄'), lane('map', 'idle', '값을 기다림'), lane('screen', 'waiting', 'count() 안에 있음')] },
        { text: '화면: 모두 2쪽', caption: '1쪽을 두 번 내려받았어요. 네트워크 요청이라면 돈과 시간이 두 번 들어요.', lanes: [lane('source', 'done', '끝남'), lane('map', 'done', '끝남'), lane('screen', 'running', '실행 중')] },
      ],
    }),
  ];
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'observed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '실행 기록' }], verifiedWith: y.verified_with, sources: y.sources, scenarios,
  };
}
