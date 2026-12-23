// V18 디스패처와 스레드 — trace.json의 로그 순서를 따라가며 화면 스레드와 Default 스레드가 무엇을 하는지 보인다.
import type { SceneData } from '../../engine/types.ts';
import { codeBlock, logScenario, readJson, readSceneYml, type Lane, type LogEntry } from '../lib.ts';

interface Trace { source: string; runs: Record<string, LogEntry[]> }

const LABEL = { main: '화면 스레드(main)', worker: 'Default의 스레드', photo: '사진 코루틴', button: '단추 코루틴' };
const lane = (id: keyof typeof LABEL, state: Lane['state'], stateText: string, note?: string): Lane => ({ id, label: LABEL[id], state, stateText, note });

export function build(): SceneData {
  const y = readSceneYml('conc-dispatchers');
  const trace = readJson<Trace>('.tools/viz/scenes/conc-dispatchers/trace.json');
  const shrink = codeBlock(trace.source, 'shrink');

  const scenarios = [
    logScenario({
      id: 'on-screen', label: '① 화면 스레드에서 계산해요', note: '코루틴 안에 넣었는데도 화면이 굳어요.',
      code: codeBlock(trace.source, 'on-screen'), more: [shrink], entries: trace.runs['on-screen'],
      plans: [
        { text: '사진: 줄이기 시작', caption: '사진 코루틴이 화면 스레드에 올라탔어요. 단추 코루틴은 줄에 서 있어요.', lanes: [lane('main', 'running', '사진을 실행'), lane('worker', 'idle', '쉬는 중'), lane('photo', 'running', '실행 중'), lane('button', 'idle', '줄에 섬')] },
        {
          text: '사진: main에서 줄임', caption: '100ms 뒤예요. shrinkPhoto()에는 중단 지점이 없어서, 계산이 끝날 때까지 화면 스레드가 묶여 있었어요. 단추는 아직 반응하지 못했어요.',
          lanes: [lane('main', 'running', '사진을 실행', '100ms 동안 계산에 묶였어요'), lane('worker', 'idle', '쉬는 중'), lane('photo', 'running', '실행 중'), lane('button', 'idle', '줄에 섬', '눌렸는데 반응이 없어요')],
          predict: { question: '사진 코루틴이 shrinkPhoto()를 불렀어요. 다음에 찍히는 줄은?', options: ['단추: 눌림', '사진: main에서 줄임'], answer: 1, explain: 'launch로 시작했어도 같은 스레드예요. 멈추는 곳이 없으니 비켜 주지 않아요.' },
        },
        { text: '단추: 눌림', caption: '사진 일이 다 끝나고서야 단추가 반응했어요. 사용자는 100ms 동안 굳은 화면을 본 셈이에요.', lanes: [lane('main', 'running', '단추를 실행'), lane('worker', 'idle', '쉬는 중'), lane('photo', 'done', '끝남'), lane('button', 'running', '실행 중')] },
      ],
    }),
    logScenario({
      id: 'off-screen', label: '② withContext로 옮겨요', note: '바꾼 것은 계산을 감싼 withContext(Dispatchers.Default) 하나예요.',
      code: codeBlock(trace.source, 'off-screen'), more: [shrink], entries: trace.runs['off-screen'],
      plans: [
        { text: '사진: 줄이기 시작', caption: '시작은 같아요. 사진 코루틴이 화면 스레드에 올라탔어요.', lanes: [lane('main', 'running', '사진을 실행'), lane('worker', 'idle', '쉬는 중'), lane('photo', 'running', '화면 스레드에서 실행 중'), lane('button', 'idle', '줄에 섬')] },
        {
          text: '단추: 눌림', held: 'withContext', caption: 'withContext가 계산을 Default로 보내고 사진 코루틴은 화면 스레드에서 내려왔어요. 빈 화면 스레드가 단추에 바로 반응해요.',
          lanes: [lane('main', 'running', '단추를 실행'), lane('worker', 'running', '사진을 줄이는 중'), lane('photo', 'running', 'Default에서 실행 중'), lane('button', 'running', '실행 중')],
          predict: { question: '사진 코루틴이 withContext(Dispatchers.Default)에 들어갔어요. 다음에 찍히는 줄은?', options: ['단추: 눌림', '사진: DefaultDispatcher에서 줄임'], answer: 0, explain: '화면 스레드가 비었으니 줄에 서 있던 단추가 바로 실행돼요.' },
        },
        {
          text: '사진: DefaultDispatcher에서 줄임', caption: '계산이 끝나자 사진 코루틴이 결과를 들고 화면 스레드로 돌아와 다음 줄을 실행했어요. 이 줄을 찍은 스레드는 main이에요.',
          lanes: [lane('main', 'running', '사진을 실행'), lane('worker', 'idle', '쉬는 중'), lane('photo', 'running', '화면 스레드로 돌아옴'), lane('button', 'done', '끝남')],
          predict: { question: 'withContext 다음 줄은 어느 스레드가 실행할까요?', options: ['Default의 스레드', '화면 스레드'], answer: 1, explain: 'withContext는 블록이 끝나면 원래 디스패처로 돌아와요. 그래서 다음 줄에서 화면을 고쳐도 돼요.' },
        },
      ],
    }),
  ];
  if (trace.runs['off-screen'].some((e) => e.thread !== 'main')) throw new Error('off-screen의 로그가 화면 스레드가 아닌 곳에서 찍혔습니다');
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'observed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '실행 기록' }], verifiedWith: y.verified_with, sources: y.sources, scenarios,
  };
}
