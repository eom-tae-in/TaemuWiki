// V23 Flow 버퍼링 — 느린 수집자 앞에서 네 가지 방법이 값을 기다리게 하고, 쌓고, 버리고, 취소하는 시각을 비교한다.
import type { SceneData } from '../../engine/types.ts';
import { codeBlock, hl, readJson, readSceneYml, timedScenario, type Lane, type TimedEntry } from '../lib.ts';

interface Trace { source: string; runs: Record<string, TimedEntry[]> }

const LABEL = { camera: '카메라(보내는 쪽)', queue: '대기열', save: '저장(받는 쪽)' };
const lane = (id: keyof typeof LABEL, state: Lane['state'], stateText: string, note?: string): Lane => ({ id, label: LABEL[id], state, stateText, note });
const none = lane('queue', 'idle', '없음');
const empty = lane('queue', 'idle', '비어 있음');
const preparing = (n: number) => lane('camera', 'running', `${n}번 준비 중`);
const stuck = (n: number) => lane('camera', 'waiting', `${n}번을 넘기고 기다림`);
const finished = lane('camera', 'done', '다 찍음');
const saving = (n: number, note?: string) => lane('save', 'running', `${n}번 저장 중`, note);
const free = lane('save', 'idle', '다음 사진을 기다림');
const saved = (note: string) => lane('save', 'done', '끝남', note);

export function build(): SceneData {
  const y = readSceneYml('conc-flow-buffering');
  const trace = readJson<Trace>('.tools/viz/scenes/conc-flow-buffering/trace.json');
  const code = codeBlock(trace.source, 'camera');
  const ways = codeBlock(trace.source, 'four-ways');
  const way = (name: string) => [hl(ways, `suspend fun ${name}(`, 'waiting')];

  const scenarios = [
    timedScenario({
      id: 'plain', label: '① 그냥 수집해요', note: '찍는 데 100ms, 저장에 250ms예요.', code, more: [ways], entries: trace.runs.plain,
      plans: [
        { time: 100, highlights: way('plain'), caption: '첫 사진을 넘겼어요. 같은 코루틴이 저장까지 하니 카메라는 emit 줄에서 기다려요.', lanes: [stuck(1), none, saving(1)] },
        { time: 350, highlights: way('plain'), caption: '저장이 끝나서야 emit이 돌아왔어요. 이제 둘째 사진을 준비해요.', lanes: [preparing(2), none, free], predict: { question: '저장에 250ms가 걸려요. 카메라는 200ms에 둘째 사진을 찍을까요?', options: ['찍는다', '저장이 끝날 때까지 못 찍는다'], answer: 1, explain: '흐름은 기본적으로 한 코루틴에서 차례로 돌아요. 받는 쪽이 느리면 보내는 쪽도 느려져요.' } },
        { time: 450, highlights: way('plain'), caption: '둘째 사진이에요. 200ms가 아니라 450ms에 찍었어요.', lanes: [stuck(2), none, saving(2)] },
        { time: 700, highlights: way('plain'), caption: '둘째 저장이 끝났어요.', lanes: [preparing(3), none, free] },
        { time: 800, highlights: way('plain'), caption: '셋째 사진이에요.', lanes: [stuck(3), none, saving(3)] },
        { time: 1050, highlights: way('plain'), caption: '1050ms가 걸렸어요. (100 + 250) × 3이에요. 잃은 사진은 없지만 찍는 때를 놓쳤어요.', lanes: [finished, none, saved('3장 저장')] },
      ],
    }),
    timedScenario({
      id: 'buffer', label: '② buffer()로 쌓아 둬요', note: '카메라와 저장이 다른 코루틴이 되고, 사이에 대기열이 생겨요.', code, more: [ways], entries: trace.runs.buffer,
      plans: [
        { time: 100, highlights: way('buffered'), caption: '첫 사진을 대기열에 넣고 카메라는 바로 다음을 준비해요. 저장은 따로 시작해요.', lanes: [preparing(2), empty, saving(1)] },
        { time: 200, highlights: way('buffered'), caption: '제때 찍었어요. 저장이 바쁘니 2번은 대기열에 있어요.', lanes: [preparing(3), lane('queue', 'waiting', '2번'), saving(1)], predict: { question: '둘째 사진은 몇 ms에 찍힐까요?', options: ['200ms', '350ms', '450ms'], answer: 0, explain: '대기열에 넣기만 하면 되니 저장을 기다리지 않아요.' } },
        { time: 300, highlights: way('buffered'), caption: '셋째도 제때예요. 카메라의 일은 끝났고 대기열에 둘이 있어요.', lanes: [finished, lane('queue', 'waiting', '2번, 3번'), saving(1)] },
        { time: 350, highlights: way('buffered'), caption: '1번 저장이 끝나자마자 대기열에서 2번을 꺼내요.', lanes: [finished, lane('queue', 'waiting', '3번'), saving(2)] },
        { time: 600, highlights: way('buffered'), caption: '3번을 꺼내요.', lanes: [finished, empty, saving(3)] },
        { time: 850, highlights: way('buffered'), caption: '850ms예요. 저장 하나하나는 그대로 250ms예요. 줄어든 200ms는 찍는 시간과 저장하는 시간이 겹친 만큼이에요.', lanes: [finished, empty, saved('3장 저장')] },
      ],
    }),
    timedScenario({
      id: 'conflate', label: '③ conflate()로 최신만 남겨요', note: '대기열에는 가장 새로운 하나만 있어요.', code, more: [ways], entries: trace.runs.conflate,
      plans: [
        { time: 100, highlights: way('conflated'), caption: '첫 사진은 바로 저장을 시작해요.', lanes: [preparing(2), empty, saving(1)] },
        { time: 200, highlights: way('conflated'), caption: '2번이 대기열에서 기다려요.', lanes: [preparing(3), lane('queue', 'waiting', '2번'), saving(1)] },
        { time: 300, highlights: way('conflated'), caption: '3번이 오자 2번을 버리고 그 자리에 앉았어요. 하던 1번 저장은 건드리지 않아요.', lanes: [finished, lane('queue', 'waiting', '3번', '2번은 버렸어요'), saving(1)], predict: { question: '셋째 사진이 왔어요. 대기열에 있던 2번은?', options: ['2번 뒤에 3번이 선다', '2번을 버리고 3번만 남는다'], answer: 1, explain: 'conflate는 가장 새로운 값 하나만 남겨요.' } },
        { time: 350, highlights: way('conflated'), caption: '1번을 끝까지 저장하고 3번으로 넘어가요. 2번은 저장되지 않았어요.', lanes: [finished, empty, saving(3)] },
        { time: 600, highlights: way('conflated'), caption: '600ms에 끝났고, 저장한 것은 1번과 3번이에요.', lanes: [finished, empty, saved('2장 저장')] },
      ],
    }),
    timedScenario({
      id: 'latest', label: '④ collectLatest로 갈아타요', note: '새 값이 오면 하던 일을 취소해요.', code, more: [ways], entries: trace.runs.latest,
      plans: [
        { time: 100, highlights: way('latestOnly'), caption: '1번 저장을 시작해요.', lanes: [preparing(2), none, saving(1)] },
        { time: 200, highlights: way('latestOnly'), caption: '2번이 오자 1번 저장을 취소하고 2번을 시작했어요. "1 끝"은 찍히지 않아요.', lanes: [preparing(3), none, saving(2, '1번은 취소됨')], predict: { question: '1번을 저장하는 중에 2번이 왔어요.', options: ['1번을 마저 저장한다', '1번을 취소하고 2번을 시작한다'], answer: 1, explain: 'conflate와 다른 점이에요. 하던 일까지 버려요.' } },
        { time: 300, highlights: way('latestOnly'), caption: '또 취소하고 3번을 시작해요.', lanes: [finished, none, saving(3, '2번도 취소됨')] },
        { time: 550, highlights: way('latestOnly'), caption: '가장 빠른 550ms지만 끝까지 저장한 것은 3번뿐이에요. 값이 계속 빨리 온다면 하나도 못 끝낼 수도 있어요.', lanes: [finished, none, saved('1장 저장')] },
      ],
    }),
  ];
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'observed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '실행 기록' }], verifiedWith: y.verified_with, sources: y.sources, scenarios,
  };
}
