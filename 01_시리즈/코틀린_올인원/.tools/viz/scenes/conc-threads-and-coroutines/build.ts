// V15 프로세스·스레드·코루틴 — 스레드의 스택과 힙, 코어를 나눠 쓰는 스레드, 스레드를 나눠 쓰는 코루틴 (개념 모델).
import type { LanesView, MemoryView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, hl, readSceneYml } from '../lib.ts';

const THREADS = '_examples/concurrency/src/jvmMain/kotlin/conc/basics/Threads.kt';
const COROUTINES = '_examples/concurrency/src/commonMain/kotlin/conc/why/TwoOnOneThread.kt';

type Frame = MemoryView['frames'][number];
type Lane = LanesView['lanes'][number];

function stacks(): Scenario {
  const b = codeBlock(THREADS, 'stacks');
  const frame = (who: string, steps: number, done: number, leaving = false): Frame => ({
    name: `${who} 스레드 · countSteps(${steps})`, leaving, vars: [{ name: 'done', value: String(done) }],
  });
  const main: Frame = { name: '메인 스레드 · separateStacks()', vars: [{ name: 'results', value: '', ref: 'R' }] };
  const view = (frames: Frame[], a: number, c: number, highlight = false): MemoryView => ({
    type: 'memory', frames: [...frames, main],
    heap: [{ id: 'R', label: 'IntArray (모두 함께 봐요)', fields: [{ name: '[0]', value: String(a) }, { name: '[1]', value: String(c) }], highlight }],
  });
  const steps: Step[] = [
    { caption: '메인 스레드가 결과를 담을 배열을 만들어요. 배열은 힙에 있어서 어느 스레드에서나 볼 수 있어요.', highlights: [hl(b, 'val results')], view: view([], 0, 0) },
    { caption: '첫째 스레드가 자기 스택에서 countSteps(3)을 시작해요. done은 첫째의 것이에요.', highlights: [hl(b, 'val first'), hl(b, 'var done = 0')], view: view([frame('첫째', 3, 0)], 0, 0) },
    { caption: '둘째 스레드도 같은 함수를 불러요. 자기 스택에 done이 또 하나 생겨요.', highlights: [hl(b, 'val second'), hl(b, 'var done = 0')], view: view([frame('둘째', 5, 0), frame('첫째', 3, 0)], 0, 0) },
    {
      caption: '첫째가 두 걸음 갔어요. 둘째의 done은 그대로 0이에요. 이름은 같지만 다른 변수예요.',
      highlights: [hl(b, 'repeat(steps)')], view: view([frame('둘째', 5, 0), frame('첫째', 3, 2)], 0, 0),
      predict: { question: '첫째 스레드가 done을 2까지 올리면 둘째 스레드의 done은 얼마일까요?', options: ['2', '0'], answer: 1, explain: '지역 변수는 스레드마다 따로 있는 스택에 있어요. 서로 볼 수도 없어요.' },
    },
    { caption: '첫째가 끝나며 힙의 배열 첫 칸에 3을 적어요. 첫째의 프레임은 사라져요.', highlights: [hl(b, 'results[0]')], view: view([frame('둘째', 5, 4), frame('첫째', 3, 3, true)], 3, 0, true) },
    { caption: '둘째도 끝나며 다른 칸에 5를 적어요. 서로 다른 칸이라 부딪치지 않아요.', highlights: [hl(b, 'results[1]')], view: view([frame('둘째', 5, 5, true)], 3, 5, true) },
    { caption: '메인 스레드가 둘을 기다린 뒤 배열을 읽어요. [3, 5]예요.', highlights: [hl(b, 'first.join()'), hl(b, 'second.join()'), hl(b, 'return results.toList()')], view: view([], 3, 5) },
  ];
  return { id: 'stacks', label: '① 스택은 따로, 힙은 함께', code: [b], steps };
}

function switching(): Scenario {
  const b = codeBlock(THREADS, 'stacks');
  const core = (stateText: string): Lane => ({ id: 'core', label: '코어 1', state: 'running', stateText });
  const lane = (id: string, state: Lane['state'], stateText: string, note?: string): Lane => ({ id, label: `${id} 스레드`, state, stateText, note });
  const view = (lanes: Lane[], first: string, second: string, changed?: 'first' | 'second'): LanesView => ({
    type: 'lanes', lanes, logTitle: '일어난 순서', log: [],
    machine: { title: '운영체제가 적어 둔 자리', fields: [{ name: '첫째', value: first, changed: changed === 'first' }, { name: '둘째', value: second, changed: changed === 'second' }] },
  });
  const events = ['코어 1이 첫째 스레드를 실행', '첫째를 멈추고 자리를 적음', '둘째를 꺼내 실행', '둘째를 멈추고 자리를 적음', '첫째를 적어 둔 자리부터 실행'];
  const withLog = (v: LanesView, upTo: number): LanesView => ({ ...v, log: events.slice(0, upTo).map((text, i) => ({ actor: 'os', text, fresh: i === upTo - 1 })) });
  const running = hl(b, 'repeat(steps)');
  const steps: Step[] = [
    { caption: '코어가 하나뿐이라고 해 봐요. 첫째 스레드가 코어를 쓰고, 둘째는 차례를 기다려요.', highlights: [running], view: withLog(view([core('첫째를 실행'), lane('첫째', 'running', '실행 중', 'done = 1'), lane('둘째', 'idle', '차례를 기다림', '시작 전')], '없음', '처음부터'), 1) },
    { caption: '시간이 되자 운영체제가 첫째를 멈춰요. done이 1이고 반복문의 어디까지 왔는지를 적어 둬요. 첫째는 자기가 멈춘 줄도 몰라요.', highlights: [hl(b, 'repeat(steps)', 'suspended')], view: withLog(view([core('바꾸는 중'), lane('첫째', 'suspended', '멈춤', 'done = 1'), lane('둘째', 'idle', '차례를 기다림', '시작 전')], '반복문 안, done = 1', '처음부터', 'first'), 2) },
    { caption: '둘째의 자리를 꺼내 둘째를 실행해요. 이렇게 바꾸는 일이 컨텍스트 스위칭이고, 공짜가 아니에요.', highlights: [running], view: withLog(view([core('둘째를 실행'), lane('첫째', 'suspended', '멈춤', 'done = 1'), lane('둘째', 'running', '실행 중', 'done = 2')], '반복문 안, done = 1', '없음'), 3) },
    { caption: '이번에는 둘째를 멈추고 자리를 적어요.', highlights: [hl(b, 'repeat(steps)', 'suspended')], view: withLog(view([core('바꾸는 중'), lane('첫째', 'suspended', '멈춤', 'done = 1'), lane('둘째', 'suspended', '멈춤', 'done = 2')], '반복문 안, done = 1', '반복문 안, done = 2', 'second'), 4) },
    {
      caption: '첫째가 적어 둔 자리부터 이어 가요. done은 1에서 2가 돼요. 한순간에 도는 것은 하나지만, 둘 다 조금씩 나아가요.',
      highlights: [running], view: withLog(view([core('첫째를 실행'), lane('첫째', 'running', '실행 중', 'done = 2'), lane('둘째', 'suspended', '멈춤', 'done = 2')], '없음', '반복문 안, done = 2'), 5),
      predict: { question: '첫째 스레드가 다시 코어를 받으면 어디부터 실행할까요?', options: ['countSteps의 처음부터', '멈췄던 자리부터'], answer: 1, explain: '운영체제가 어디까지 했는지와 값을 적어 뒀다가 그대로 되돌려 줘요.' },
    },
  ];
  return { id: 'switching', label: '② 코어 하나를 스레드 둘이', note: '바뀌는 때는 운영체제가 정해요. 여기서는 설명하기 좋은 자리를 골랐어요.', code: [b], steps };
}

function coroutines(): Scenario {
  const b = codeBlock(COROUTINES, 'two-on-one');
  const thread = (stateText: string, state: Lane['state'] = 'running'): Lane => ({ id: 'thread', label: '스레드 하나', state, stateText });
  const co = (id: string, state: Lane['state'], stateText: string, note?: string): Lane => ({ id, label: `코루틴 ${id}`, state, stateText, note });
  const outputs = ['라면: 물 올리기', '김밥: 밥 펴기', '김밥: 말기', '라면: 면 넣기'];
  const view = (lanes: Lane[], count: number, fresh = false): LanesView => ({
    type: 'lanes', lanes, logTitle: 'log', log: outputs.slice(0, count).map((text, i) => ({ actor: text.slice(0, 2), text, fresh: fresh && i === count - 1 })),
  });
  const steps: Step[] = [
    { caption: '스레드 하나에 코루틴 둘을 시작해요. 둘 다 스레드가 태워 주기를 기다려요.', highlights: [hl(b, 'launch {'), hl(b, 'launch {', 'active', 2)], view: view([thread('할 일을 꺼내는 중'), co('라면', 'idle', '줄에 섬'), co('김밥', 'idle', '줄에 섬')], 0) },
    { caption: '라면이 스레드에 올라타 물을 올려요.', highlights: [hl(b, '라면: 물 올리기')], view: view([thread('라면을 실행'), co('라면', 'running', '스레드 위'), co('김밥', 'idle', '줄에 섬')], 1, true) },
    {
      caption: '라면이 delay(100)에서 멈추며 스레드에서 내려와요. 빈 스레드에 김밥이 바로 올라타요.',
      highlights: [hl(b, 'delay(100)', 'suspended'), hl(b, '김밥: 밥 펴기')],
      view: view([thread('김밥을 실행'), co('라면', 'suspended', '내려와서 쉼', '100ms 뒤에 이어 감'), co('김밥', 'running', '스레드 위')], 2, true),
      predict: { question: '라면이 delay로 100ms를 기다리는 동안 스레드는 무엇을 할까요?', options: ['라면과 함께 기다려요', '김밥을 실행해요'], answer: 1, explain: 'delay는 코루틴만 멈춰요. 스레드를 놓아주기 때문에 다른 코루틴이 쓸 수 있어요. Thread.sleep이었다면 함께 기다렸을 거예요.' },
    },
    { caption: '김밥도 delay(50)에서 내려와요. 아무도 안 타고 있으니 스레드는 쉬어요. 막힌 것이 아니라 다른 일이 오면 바로 할 수 있어요.', highlights: [hl(b, 'delay(100)', 'suspended'), hl(b, 'delay(50)', 'suspended')], view: view([thread('할 일을 기다림', 'idle'), co('라면', 'suspended', '내려와서 쉼'), co('김밥', 'suspended', '내려와서 쉼', '50ms 뒤에 이어 감')], 2) },
    {
      caption: '50ms가 지나 김밥이 먼저 다시 올라타요. 멈췄던 다음 줄부터 이어 가고 끝나요.',
      highlights: [hl(b, '김밥: 말기')], view: view([thread('김밥을 실행'), co('라면', 'suspended', '내려와서 쉼'), co('김밥', 'running', '다시 스레드 위')], 3, true),
      predict: { question: '먼저 시작한 라면과 나중에 시작한 김밥 중 누가 먼저 다시 올라탈까요?', options: ['라면. 먼저 시작했으니까요', '김밥. 기다릴 시간이 더 짧아요'], answer: 1, explain: '시작한 순서가 아니라 다시 할 준비가 된 순서예요.' },
    },
    { caption: '100ms가 되자 라면이 올라타 면을 넣고 끝나요. 스레드 하나로 두 요리를 겹쳐 했어요.', highlights: [hl(b, '라면: 면 넣기')], view: view([thread('라면을 실행'), co('라면', 'running', '다시 스레드 위'), co('김밥', 'done', '끝남')], 4, true) },
  ];
  return { id: 'coroutines', label: '③ 스레드 하나를 코루틴 둘이', note: '코루틴은 24 파트에서 배워요. 지금은 "내려온다"는 말만 기억해요.', code: [b], steps };
}

export function build(): SceneData {
  const y = readSceneYml('conc-threads-and-coroutines');
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'concept', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '개념 모델' }],
    verifiedWith: y.verified_with, sources: y.sources,
    scenarios: [stacks(), switching(), coroutines()],
  };
}
