// V27 경쟁 조건 — 두 스레드가 value++의 세 단계를 어떤 순서로 겹치는지 시나리오로 고른다 (개념 모델).
import type { LanesView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, hl, readSceneYml } from '../lib.ts';

const SRC = '_examples/concurrency/src/jvmMain/kotlin/conc/basics/Races.kt';

type Lane = LanesView['lanes'][number];
const idle = (id: string, note = '아직 시작 안 함'): Lane => ({ id, label: `스레드 ${id}`, state: 'idle', stateText: '차례를 기다림', note });
const on = (id: string, stateText: string, note?: string): Lane => ({ id, label: `스레드 ${id}`, state: 'running', stateText, note });
const paused = (id: string, note: string): Lane => ({ id, label: `스레드 ${id}`, state: 'suspended', stateText: '운영체제가 멈춤', note });
const blocked = (id: string): Lane => ({ id, label: `스레드 ${id}`, state: 'waiting', stateText: '락을 기다림', note: '아직 읽지 못함' });
const done = (id: string): Lane => ({ id, label: `스레드 ${id}`, state: 'done', note: '더하기 한 번을 마침' });

function recorder(title: string, withLock = false) {
  const log: LanesView['log'] = [];
  return (lanes: Lane[], value: number, line?: [string, string], changed = false, lock = '비어 있음'): LanesView => {
    log.forEach((x) => (x.fresh = false));
    if (line) log.push({ actor: line[0], text: `${line[0]}: ${line[1]}`, fresh: true });
    return {
      type: 'lanes', lanes, logTitle: '일어난 순서', log: log.map((x) => ({ ...x })),
      machine: { title, fields: [{ name: 'value', value: String(value), changed }, ...(withLock ? [{ name: 'lock', value: lock }] : [])] },
    };
  };
}

function inOrder(): Scenario {
  const b = codeBlock(SRC, 'unsafe');
  const at = [hl(b, 'value++')];
  const view = recorder('힙 · 함께 쓰는 VisitorCounter');
  const steps: Step[] = [
    { caption: '방문자 수는 10이에요. 스레드 A와 B가 한 번씩 increment()를 부르려고 해요.', highlights: [hl(b, 'fun increment')], view: view([idle('A'), idle('B')], 10) },
    { caption: 'A가 value를 읽어 10을 가져와요.', highlights: at, view: view([on('A', '읽기', '가져온 값 10'), idle('B')], 10, ['A', '10을 읽음']) },
    { caption: 'A가 1을 더해 11을 적어요. 여기까지 아무도 끼어들지 않았어요.', highlights: at, view: view([on('A', '더하고 쓰기', '10 + 1 = 11'), idle('B')], 11, ['A', '11을 씀'], true) },
    { caption: '이제 B 차례예요. B는 11을 읽어요.', highlights: at, view: view([done('A'), on('B', '읽기', '가져온 값 11')], 11, ['B', '11을 읽음']) },
    { caption: 'B가 12를 적어요. 두 번 더해서 12, 맞는 답이에요. 순서가 겹치지 않았을 뿐, 코드가 안전해서가 아니에요.', highlights: at, view: view([done('A'), on('B', '더하고 쓰기', '11 + 1 = 12')], 12, ['B', '12를 씀'], true) },
  ];
  return { id: 'in-order', label: '① A가 다 끝내고 B가 해요', note: '운이 좋은 순서예요. 테스트에서 대개 이렇게 돌아가서 사고를 못 봐요.', code: [b], steps };
}

function interleaved(): Scenario {
  const b = codeBlock(SRC, 'unsafe');
  const at = [hl(b, 'value++')];
  const view = recorder('힙 · 함께 쓰는 VisitorCounter');
  const steps: Step[] = [
    { caption: '같은 코드, 같은 시작이에요. value는 10이에요.', highlights: [hl(b, 'fun increment')], view: view([idle('A'), idle('B')], 10) },
    { caption: 'A가 10을 읽었어요. 아직 적지는 않았어요.', highlights: at, view: view([on('A', '읽기', '가져온 값 10'), idle('B')], 10, ['A', '10을 읽음']) },
    {
      caption: '여기서 운영체제가 A를 멈추고 B를 돌려요. B도 10을 읽어요. A가 더한 11은 아직 힙에 없으니까요.',
      highlights: at,
      view: view([paused('A', '가져온 값 10을 쥔 채'), on('B', '읽기', '가져온 값 10')], 10, ['B', '10을 읽음']),
      predict: { question: 'A가 10을 읽은 직후에 B로 바뀌었어요. B가 읽는 값은 얼마일까요?', options: ['11', '10'], answer: 1, explain: 'A는 읽기만 했고 아직 쓰지 않았어요. 힙의 value는 그대로 10이에요.' },
    },
    { caption: 'B가 11을 적고 끝나요.', highlights: at, view: view([paused('A', '가져온 값 10을 쥔 채'), on('B', '더하고 쓰기', '10 + 1 = 11')], 11, ['B', '11을 씀'], true) },
    {
      caption: 'A가 깨어나 멈췄던 자리부터 이어 가요. 예전에 읽은 10에 1을 더해 11을 적어요. B가 더한 것이 사라졌어요.',
      highlights: at,
      view: view([on('A', '더하고 쓰기', '10 + 1 = 11'), done('B')], 11, ['A', '11을 씀'], true),
      predict: { question: '깨어난 A는 무엇을 적을까요?', options: ['12. 힙의 11에 1을 더해요', '11. 아까 읽은 10에 1을 더해요'], answer: 1, explain: 'A는 value를 다시 읽지 않아요. 멈추기 전에 읽어 둔 10으로 계산해요.' },
    },
  ];
  return { id: 'interleaved', label: '② A가 읽은 직후에 B가 끼어들어요', note: '두 번 더했는데 11이에요. 이것을 갱신 손실이라고 해요.', code: [b], steps };
}

function locked(): Scenario {
  const b = codeBlock(SRC, 'safe');
  const at = [hl(b, 'fun increment() = synchronized')];
  const view = recorder('힙 · 함께 쓰는 LockedCounter', true);
  const steps: Step[] = [
    { caption: '이번에는 세 단계를 synchronized로 묶었어요. 열쇠는 하나이고 지금 비어 있어요.', highlights: at, view: view([idle('A'), idle('B')], 10) },
    { caption: 'A가 열쇠를 쥐고 들어가 10을 읽어요.', highlights: at, view: view([on('A', '락 안에서 읽기', '가져온 값 10'), idle('B')], 10, ['A', '락을 잡고 10을 읽음'], false, 'A가 쥠') },
    {
      caption: '운영체제가 B로 바꿔도 B는 문 앞에서 막혀요. 읽지도 못해요.',
      highlights: [hl(b, 'fun increment() = synchronized', 'waiting')],
      view: view([paused('A', '가져온 값 10, 락은 그대로 쥠'), blocked('B')], 10, ['B', '락이 없어 기다림'], false, 'A가 쥠'),
      predict: { question: 'A가 락 안에서 멈춘 사이 B로 바뀌었어요. B는 어떻게 될까요?', options: ['10을 읽어요', '락이 빌 때까지 기다려요'], answer: 1, explain: '락은 스레드를 멈추지 않게 하는 것이 아니라, 락을 쥔 쪽이 끝날 때까지 다른 쪽이 못 들어오게 해요.' },
    },
    { caption: 'A가 이어서 11을 적고 열쇠를 돌려놓아요.', highlights: at, view: view([on('A', '쓰고 락 풀기', '10 + 1 = 11'), blocked('B')], 11, ['A', '11을 쓰고 락을 풂'], true) },
    { caption: 'B가 열쇠를 쥐고 들어가 11을 읽어요. 최신 값이에요.', highlights: at, view: view([done('A'), on('B', '락 안에서 읽기', '가져온 값 11')], 11, ['B', '락을 잡고 11을 읽음'], false, 'B가 쥠') },
    { caption: 'B가 12를 적어요. 언제 끼어들어도 답이 같아요.', highlights: at, view: view([done('A'), on('B', '쓰고 락 풀기', '11 + 1 = 12')], 12, ['B', '12를 쓰고 락을 풂'], true) },
  ];
  return { id: 'locked', label: '③ 락을 걸고 같은 자리에서 끼어들어요', code: [b], steps };
}

export function build(): SceneData {
  const y = readSceneYml('conc-race-and-mutex');
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'concept', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '개념 모델' }],
    verifiedWith: y.verified_with, sources: y.sources,
    scenarios: [inOrder(), interleaved(), locked()],
  };
}
