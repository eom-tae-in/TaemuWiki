// V33 GC 도달 가능성 — 루트에서 참조를 따라 표시(mark)하고, 표시되지 않은 객체를 정리(sweep)하는 과정과 리스너 누수 (개념 모델)
import type { MemoryView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, hl, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/foundations/memory/Reachability.kt';

type Frame = MemoryView['frames'][number];
type Obj = MemoryView['heap'][number];
const mem = (frames: Frame[], heap: Obj[]): MemoryView => ({ type: 'memory', frames, heap });

// exampleHeap과 같은 그래프 (ReachabilityTest가 결과를 확인)
const EDGES: Record<string, string[]> = { User: ['Profile'], Profile: ['Avatar'], Avatar: [], Cart: ['Item'], Item: ['Cart'], OldReport: [] };
const ORDER = ['User', 'Profile', 'Avatar', 'Cart', 'Item', 'OldReport'];

function heapObjects(state: Record<string, string | undefined>, focus?: string, counts?: Record<string, number>): Obj[] {
  return ORDER.map((id) => ({
    id,
    label: `${id} 객체`,
    fields: [
      ...EDGES[id].map((t) => ({ name: '가리킴', value: '', ref: t })),
      ...(counts ? [{ name: '가리키는 참조 수', value: String(counts[id]) }] : []),
    ],
    highlight: id === focus,
    note: state[id],
  }));
}

function markScenario(): Scenario {
  const ex = codeBlock(SRC, 'example-heap');
  const mk = codeBlock(SRC, 'mark');
  const roots: Frame = { name: '루트 (실행 중인 함수)', vars: [{ name: 'user', value: '', ref: 'User' }] };
  const s: Record<string, string | undefined> = {};
  const steps: Step[] = [
    { caption: '힙에 객체 여섯 개가 있어요. 루트는 실행 중인 함수의 지역 변수 user 하나이고, User를 가리켜요. Cart와 Item은 서로만 가리켜요.', highlights: [hl(ex, 'val exampleRoots')], view: mem([roots], heapObjects({ ...s })) },
  ];
  for (const id of ['User', 'Profile', 'Avatar']) {
    s[id] = '표시됨';
    steps.push({
      caption: id === 'User' ? '표시 단계: 루트가 가리키는 User를 표시해요.' : `표시된 객체가 가리키는 ${id}를 따라가 표시해요.`,
      highlights: [hl(mk, id === 'User' ? 'val toVisit = ArrayDeque(roots)' : 'toVisit.addAll(heap.refsOf(name))')],
      view: mem([roots], heapObjects({ ...s }, id)),
      predict: id === 'Avatar' ? { question: 'Avatar를 표시한 뒤, Cart와 Item도 표시될까요?', options: ['서로를 가리키니까 표시돼요', '루트에서 따라갈 길이 없어 표시되지 않아요'], answer: 1, explain: '표시는 루트에서 출발해 참조를 따라갈 때만 일어나요. Cart와 Item은 서로를 가리키지만, 루트에서 그 둘로 가는 참조가 없어요.' } : undefined,
    });
  }
  for (const id of ['Cart', 'Item', 'OldReport']) s[id] = '정리 대상';
  steps.push({ caption: '정리 단계: 표시되지 않은 Cart, Item, OldReport가 정리 대상이에요. 서로를 가리키는 순환(Cart ↔ Item)이라도 루트에서 닿지 않으면 정리돼요.', highlights: [hl(mk, 'heap.objects - markReachable')], view: mem([roots], heapObjects({ ...s })) });
  return { id: 'mark', label: '① 표시하고 정리하기', code: [ex, mk], steps };
}

function refCountScenario(): Scenario {
  const rc = codeBlock(SRC, 'ref-count');
  const roots: Frame = { name: '루트 (실행 중인 함수)', vars: [{ name: 'user', value: '', ref: 'User' }] };
  const counts = { User: 1, Profile: 1, Avatar: 1, Cart: 1, Item: 1, OldReport: 0 };
  const steps: Step[] = [
    { caption: '참조 계산 방식은 객체마다 "자기를 가리키는 참조 수"를 세요. 루트의 user도 하나로 세요.', highlights: [hl(rc, 'for (o in heap.objects) for (t in heap.refsOf(o))')], view: mem([roots], heapObjects({}, undefined, counts)) },
    { caption: '수가 0인 OldReport를 정리해요.', highlights: [hl(rc, 'freed += o')], view: mem([roots], heapObjects({ OldReport: '정리 대상' }, 'OldReport', counts)) },
    {
      caption: 'Cart와 Item은 서로가 서로를 가리켜 수가 1로 남아요. 루트에서 닿지 않는데도 이 방식만으로는 정리되지 않아요.',
      highlights: [hl(rc, 'return freed')],
      view: mem([roots], heapObjects({ OldReport: '정리 대상', Cart: '수가 1이라 남음', Item: '수가 1이라 남음' }, 'Cart', counts)),
      predict: { question: '참조 계산 방식에서 Cart와 Item은 정리될까요?', options: ['정리돼요', '서로를 가리켜 수가 0이 되지 않아 남아요'], answer: 1, explain: '참조 계산은 "가리키는 참조가 0개"인 객체만 정리해요. 순환은 루트에서 닿지 않아도 서로의 수를 1로 유지해요. 그래서 참조 계산을 쓰는 시스템은 순환을 따로 처리해야 해요.' },
    },
  ];
  return { id: 'refcount', label: '② 순환과 참조 계산', code: [rc], steps };
}

function leakScenario(): Scenario {
  const lk = codeBlock(SRC, 'listener-leak');
  const demo = codeBlock(SRC, 'leak-demo');
  const busObj = (listener: boolean, hi = false): Obj => ({ id: 'Bus', label: 'EventBus (오래 사는 객체)', fields: [{ name: 'listeners', value: listener ? '' : '(비어 있음)', ref: listener ? 'L' : undefined }], highlight: hi });
  const lam = (hi = false): Obj => ({ id: 'L', label: '람다 { lastEvent = it }', fields: [{ name: '캡처한 this', value: '', ref: 'S' }], highlight: hi });
  const screen = (note?: string, hi = false): Obj => ({ id: 'S', label: 'Screen 객체', fields: [{ name: 'cache', value: 'IntArray(100000)' }, { name: 'bus', value: '', ref: 'Bus' }], highlight: hi, note });
  const app: Frame = { name: '루트 (앱 전체에서 쓰는 변수)', vars: [{ name: 'bus', value: '', ref: 'Bus' }] };
  const steps: Step[] = [
    { caption: 'forgetToClose가 Screen을 만들어요. 지역 변수 screen이 Screen을 가리켜요.', highlights: [hl(demo, 'val screen = Screen(bus)')], view: mem([{ name: 'forgetToClose()', vars: [{ name: 'screen', value: '', ref: 'S' }] }, app], [busObj(false), screen(undefined, true)]) },
    { caption: 'open()이 람다를 bus에 등록해요. 람다는 lastEvent를 바꾸려고 Screen(this)을 캡처해요. 이제 bus → 람다 → Screen 길이 생겼어요.', highlights: [hl(lk, 'unsubscribe = bus.subscribe'), hl(demo, 'screen.open()', 'waiting')], view: mem([{ name: 'forgetToClose()', vars: [{ name: 'screen', value: '', ref: 'S' }] }, app], [busObj(true, true), lam(true), screen()]) },
    {
      caption: 'forgetToClose가 끝나고, 부른 쪽도 반환값을 버렸다고 해 봐요. Screen을 가리키는 변수는 없지만 bus → 람다 → Screen으로 여전히 도달할 수 있어요.',
      highlights: [hl(demo, 'return screen')],
      view: mem([{ name: 'forgetToClose()', vars: [{ name: 'screen', value: '', ref: 'S' }], leaving: true }, app], [busObj(true), lam(), screen('쓰지 않지만 도달 가능 — 정리되지 않음(누수)', true)]),
      predict: { question: '화면을 가리키는 변수가 하나도 없어요. Screen은 정리될까요?', options: ['변수가 없으니 정리돼요', 'bus에서 람다를 거쳐 도달할 수 있어 남아요'], answer: 1, explain: 'GC는 "변수가 있는가"가 아니라 "루트에서 참조를 따라 닿는가"를 봐요. 오래 사는 bus가 람다를, 람다가 Screen을 가리켜요.' },
    },
    { caption: 'close()로 구독을 끊으면 bus의 목록에서 람다가 빠져요. 이제 루트에서 람다와 Screen으로 가는 길이 없으므로 둘 다 정리 대상이에요.', highlights: [hl(lk, 'unsubscribe?.invoke()')], view: mem([app], [busObj(false, true), { ...lam(), note: '정리 대상' }, screen('정리 대상')]) },
  ];
  return { id: 'leak', label: '③ 리스너 때문에 남는 객체', note: '③의 마지막 단계는 close()를 불렀을 때의 모습이에요(closingRemovesTheLink 테스트).', code: [lk, demo], steps };
}

export function build(): SceneData {
  const y = readSceneYml('found-gc-reachability');
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'concept', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어 (개념 모델)' }],
    verifiedWith: y.verified_with, sources: y.sources,
    scenarios: [markScenario(), refCountScenario(), leakScenario()],
  };
}
