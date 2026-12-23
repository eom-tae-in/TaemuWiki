// V26 채널로 건네기 — 용량만 바꿔 가며 send가 멈추는 시각을 견준다.
import type { SceneData } from '../../engine/types.ts';
import { codeBlock, readJson, readSceneYml, timedScenario, type Lane, type TimedEntry } from '../lib.ts';

interface Trace { source: string; runs: Record<string, TimedEntry[]> }

const lane = (id: string, label: string, state: Lane['state'], stateText: string, note?: string): Lane => ({ id, label, state, stateText, note });
const baking = (n: number) => lane('baker', '굽는 사람', 'running', `${n}번 굽는 중`);
const stuck = (n: number) => lane('baker', '굽는 사람', 'suspended', `${n}번을 들고 멈춤`, 'send에서 중단');
const baked = lane('baker', '굽는 사람', 'done', '다 구움', 'close()');
const noShelf = lane('shelf', '선반', 'idle', '자리 없음', '손에서 손으로');
const shelf = (text: string, note?: string) => lane('shelf', '선반', text === '비어 있음' ? 'idle' : 'waiting', text, note);
const packing = (n: number, note?: string) => lane('packer', '포장하는 사람', 'running', `${n}번 포장 중`, note);
const closed = (text: string) => lane('packer', '포장하는 사람', 'done', '마감', text);

export function build(): SceneData {
  const y = readSceneYml('conc-channel');
  const trace = readJson<Trace>('.tools/viz/scenes/conc-channel/trace.json');
  const code = codeBlock(trace.source, 'bakery');
  const scenarios = [
    timedScenario({
      id: 'rendezvous', label: '① 자리 없음 (RENDEZVOUS)', note: '굽는 데 100ms, 포장에 250ms예요. 선반에 자리가 없어서 손에서 손으로 건네요.', code, entries: trace.runs.rendezvous,
      plans: [
        { time: 100, caption: '포장하는 사람이 이미 기다리고 있어서, 1번은 바로 손으로 넘어갔어요. send가 곧바로 돌아왔어요.', lanes: [baking(2), noShelf, packing(1)] },
        { time: 200, caption: '2번이 나왔지만 받을 손이 없어요. 굽는 사람은 빵을 든 채 send에서 멈춰요.', lanes: [stuck(2), noShelf, packing(1)], predict: { question: '포장하는 사람은 350ms까지 바빠요. 200ms에 2번을 send하면?', options: ['바로 돌아온다', '받을 때까지 멈춘다', '2번이 사라진다'], answer: 1, explain: '자리가 없으니 받는 쪽이 receive할 때까지 기다려요. 그동안 스레드는 놓아줘요.' } },
        { time: 350, caption: '포장을 마친 사람이 2번을 받아요. 그제야 send가 돌아오고 3번을 굽기 시작해요.', lanes: [baking(3), noShelf, packing(2)] },
        { time: 450, caption: '또 멈춰요. 굽는 사람의 속도가 포장하는 사람에게 맞춰져요.', lanes: [stuck(3), noShelf, packing(2)] },
        { time: 600, caption: '3번을 건넸어요.', lanes: [baking(4), noShelf, packing(3)] },
        { time: 700, caption: '4번도 들고 기다려요.', lanes: [stuck(4), noShelf, packing(3)] },
        { time: 850, caption: '마지막 빵을 건네고 close로 "더는 없어요"를 알려요.', lanes: [baked, noShelf, packing(4)] },
        { time: 1100, caption: '닫힌 채널에 남은 것이 없으니 for가 끝나요. 1100ms예요.', lanes: [baked, noShelf, closed('4개 포장')] },
      ],
    }),
    timedScenario({
      id: 'one', label: '② 한 자리 (capacity = 1)', note: '같은 코드에 자리 하나만 생겼어요.', code, entries: trace.runs.one,
      plans: [
        { time: 100, caption: '1번은 기다리던 손으로 바로 가요. 선반은 비어 있어요.', lanes: [baking(2), shelf('비어 있음'), packing(1)] },
        { time: 200, caption: '이번에는 올려 두고 돌아설 수 있어요. send가 멈추지 않았어요.', lanes: [baking(3), shelf('2번', '가득 참'), packing(1)], predict: { question: '자리가 하나 있어요. 200ms의 send는?', options: ['멈춘다', '올려 두고 바로 돌아온다'], answer: 1, explain: '버퍼에 빈자리가 있으면 받는 사람이 없어도 돌아와요.' } },
        { time: 300, caption: '선반이 가득 찼어요. 3번을 들고 멈춰요.', lanes: [stuck(3), shelf('2번', '가득 참'), packing(1)] },
        { time: 350, caption: '2번이 내려가자 빈자리에 3번이 올라가요. 두 일이 같은 시각에 이어져요.', lanes: [baking(4), shelf('3번', '가득 참'), packing(2)] },
        { time: 450, caption: '4번을 들고 또 멈춰요. 한 자리는 한 번의 차이만 덮어 줘요.', lanes: [stuck(4), shelf('3번', '가득 참'), packing(2)] },
        { time: 600, caption: '4번을 올리고 굽는 사람은 먼저 퇴근해요.', lanes: [baked, shelf('4번'), packing(3)] },
        { time: 850, caption: '닫힌 뒤에도 선반에 남은 빵은 꺼낼 수 있어요.', lanes: [baked, shelf('비어 있음'), packing(4)] },
        { time: 1100, caption: '끝난 시각은 똑같이 1100ms예요. 느린 쪽이 포장이라, 버퍼는 굽는 사람만 일찍 보내 줬어요.', lanes: [baked, shelf('비어 있음'), closed('4개 포장')], predict: { question: '자리 하나를 늘렸더니 마감은 몇 ms일까요?', options: ['850ms', '1000ms', '1100ms'], answer: 2, explain: '빵 네 개에 250ms씩, 첫 빵이 나온 100ms부터예요. 버퍼는 포장을 빠르게 하지 않아요.' } },
      ],
    }),
    timedScenario({
      id: 'conflated', label: '③ 최신 하나 (CONFLATED)', note: '자리는 하나인데, 가득 차면 옛것을 치우고 새것을 올려요.', code, entries: trace.runs.conflated,
      plans: [
        { time: 100, caption: '1번은 기다리던 손으로 가요.', lanes: [baking(2), shelf('비어 있음'), packing(1)] },
        { time: 200, caption: '2번을 올렸어요.', lanes: [baking(3), shelf('2번'), packing(1)] },
        { time: 300, caption: '멈추지 않고 3번을 올렸어요. 있던 2번은 버려졌어요.', lanes: [baking(4), shelf('3번', '2번은 버림'), packing(1)], predict: { question: '선반에 2번이 있는데 3번을 send해요.', options: ['멈춘다', '2번을 버리고 3번을 올린다', '3번을 버린다'], answer: 1, explain: 'CONFLATED는 자리 하나에 DROP_OLDEST를 합친 것이에요.' } },
        { time: 350, caption: '2번을 건너뛰고 3번을 포장해요.', lanes: [baking(4), shelf('비어 있음'), packing(3, '2번은 못 봄')] },
        { time: 400, caption: '4번을 올리고 굽는 사람은 퇴근해요. 한 번도 멈추지 않았어요.', lanes: [baked, shelf('4번'), packing(3)] },
        { time: 600, caption: '마지막 빵은 꼭 남아요.', lanes: [baked, shelf('비어 있음'), packing(4)] },
        { time: 850, caption: '850ms에 끝났지만 포장한 것은 1, 3, 4번이에요. 빨라진 것이 아니라 일을 하나 덜 했어요.', lanes: [baked, shelf('비어 있음'), closed('3개 포장, 1개 버림')] },
      ],
    }),
    timedScenario({
      id: 'unlimited', label: '④ 무제한 (UNLIMITED)', note: '메모리가 허락하는 만큼 쌓아요.', code, entries: trace.runs.unlimited,
      plans: [
        { time: 100, caption: '1번은 기다리던 손으로 가요.', lanes: [baking(2), shelf('비어 있음'), packing(1)] },
        { time: 200, caption: '2번을 올렸어요.', lanes: [baking(3), shelf('2번'), packing(1)] },
        { time: 300, caption: '3번도 올렸어요. 가득 차는 일이 없어요.', lanes: [baking(4), shelf('2번, 3번'), packing(1)] },
        { time: 350, caption: '먼저 올린 2번부터 꺼내요.', lanes: [baking(4), shelf('3번'), packing(2)] },
        { time: 400, caption: '굽는 사람은 400ms에 퇴근했고 빵은 쌓여 있어요. 네 개라 괜찮지만 백만 개라면 메모리가 가득 차요.', lanes: [baked, shelf('3번, 4번'), packing(2)], predict: { question: '굽는 사람이 100만 개를 구우면 무슨 일이 생길까요?', options: ['적당한 때에 멈춘다', '선반이 끝없이 길어진다'], answer: 1, explain: 'send가 멈추지 않으니 아무도 굽는 사람을 늦추지 않아요.' } },
        { time: 600, caption: '차례대로 3번이에요.', lanes: [baked, shelf('4번'), packing(3)] },
        { time: 850, caption: '4번이에요.', lanes: [baked, shelf('비어 있음'), packing(4)] },
        { time: 1100, caption: '잃은 빵은 없고, 끝난 시각은 다시 1100ms예요.', lanes: [baked, shelf('비어 있음'), closed('4개 포장')] },
      ],
    }),
  ];
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'observed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '실행 기록' }], verifiedWith: y.verified_with, sources: y.sources, scenarios,
  };
}
