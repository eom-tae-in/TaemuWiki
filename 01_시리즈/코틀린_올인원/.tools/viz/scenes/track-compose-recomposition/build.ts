// V34 Compose 재구성 범위 — 테스트가 남긴 기록에서 누가 다시 실행됐고 화면의 무엇이 바뀌었는지 읽는다.
// 기록은 android-lab의 RecomposeTest가 UPDATE_GOLDEN=1일 때 만드는 golden/compose-recomposition.txt다.
import type { Highlight, LanesView, Scenario, SceneData, Step } from '../../engine/types.ts';
import { codeBlock, hl, read, readSceneYml, type Lane } from '../lib.ts';

const TEST = '_examples/android-lab/compose/src/test/kotlin/paper/RecomposeTest.kt';
const order = codeBlock(TEST, 'order');
const parts = codeBlock(TEST, 'parts');
const lazy = codeBlock(TEST, 'lazy');

interface Moment { action: string; ran: string[]; edits: string[] }

function recorded(section: string): Moment[] {
  const body = read('_examples/golden/compose-recomposition.txt').split('## ').find((part) => part.startsWith(`${section}\n`));
  if (!body) throw new Error(`기록이 없습니다: ${section}`);
  return body.trim().split('\n').slice(1).map((line) => {
    const [action, ran, edits] = line.split(' | ');
    return { action, ran: ran.split(' '), edits: edits.split(', ') };
  });
}

/** 화면의 나무. 첫째가 부모이고 나머지가 자식이다. */
interface Tree { names: string[]; reads: Record<string, string> }

const label = (tree: Tree, name: string) => (name === tree.names[0] ? name : `　└ ${name}`);
const visibleEdits = (moment: Moment) => moment.edits.filter((edit) => !edit.endsWith('column'));

function markedLanes(tree: Tree, readers: string[]): Lane[] {
  return tree.names.map((name) => ({
    id: name,
    label: label(tree, name),
    state: readers.includes(name) ? 'waiting' : 'idle',
    stateText: readers.includes(name) ? '표시됨' : '그대로',
    note: tree.reads[name],
  }));
}

function ranLanes(tree: Tree, moment: Moment, why: Record<string, string>): Lane[] {
  return tree.names.map((name) => {
    const again = moment.ran.includes(name);
    return { id: name, label: label(tree, name), state: again ? 'running' : 'idle', stateText: again ? '▶ 실행' : '건너뜀', note: why[name] };
  });
}

function view(lanes: Lane[], edits: string[], fresh: boolean): LanesView {
  return { type: 'lanes', lanes, logTitle: '화면에 한 일', log: edits.map((text) => ({ actor: '화면', text, fresh })) };
}

interface Plan {
  action: string;
  mark?: { caption: string; readers: string[]; highlights: Highlight[]; predict?: Step['predict'] };
  run: { caption: string; ran: string[]; why: Record<string, string>; highlights: Highlight[]; predict?: Step['predict'] };
}

function stepsOf(tree: Tree, moments: Moment[], plans: Plan[]): Step[] {
  if (moments.length !== plans.length) throw new Error(`기록 ${moments.length}개와 설명 ${plans.length}개의 수가 다릅니다`);
  return plans.flatMap((plan, i) => {
    const moment = moments[i];
    if (moment.action !== plan.action) throw new Error(`기록은 "${moment.action}"인데 설명은 "${plan.action}"입니다`);
    if (moment.ran.join() !== plan.run.ran.join()) throw new Error(`"${plan.action}"에서 실행된 것은 ${moment.ran}인데 설명은 ${plan.run.ran}입니다`);
    const before = i ? visibleEdits(moments[i - 1]) : [];
    const steps: Step[] = [];
    if (plan.mark) {
      steps.push({ caption: plan.mark.caption, highlights: plan.mark.highlights, view: view(markedLanes(tree, plan.mark.readers), before, false), predict: plan.mark.predict });
    }
    steps.push({ caption: plan.run.caption, highlights: plan.run.highlights, view: view(ranLanes(tree, moment, plan.run.why), visibleEdits(moment), true), predict: plan.run.predict });
    return steps;
  });
}

function byValue(): Scenario {
  const tree: Tree = {
    names: ['OrderScreen', 'Title', 'Cups', 'Ice'],
    reads: { OrderScreen: 'cups와 ice를 읽어요', Title: '이름을 받아요', Cups: '숫자를 받아요', Ice: '참이나 거짓을 받아요' },
  };
  const plans: Plan[] = [
    {
      action: '처음',
      run: {
        caption: '처음 그리는 때예요. 네 컴포저블이 모두 한 번씩 실행되고 화면에 글자를 넣었어요.',
        ran: ['OrderScreen', 'Title', 'Cups', 'Ice'],
        why: {},
        highlights: [hl(order, 'fun OrderScreen')],
      },
    },
    {
      action: '한 잔 더',
      mark: {
        caption: '“한 잔 더”를 눌러 cups가 0에서 1이 됐어요. Compose는 cups를 읽은 함수에만 표시해요. 읽는 줄은 OrderScreen 안에 있어요.',
        readers: ['OrderScreen'],
        highlights: [hl(order, 'cups++'), hl(order, 'Cups(cups)', 'waiting')],
        predict: {
          question: 'cups가 바뀌면 어느 함수에 “다시 실행할 것”이라고 표시될까요?',
          options: ['cups를 읽은 OrderScreen', '글자를 그리는 Cups', '네 함수 모두'],
          answer: 0,
          explain: 'Cups(cups)라고 적은 줄이 cups를 읽어요. 그 줄은 OrderScreen의 것이에요. Cups는 숫자만 받아요.',
        },
      },
      run: {
        caption: '다음 프레임에 OrderScreen이 다시 실행됐어요. 자식을 부르다가 받는 값이 같은 Title과 Ice는 건너뛰었어요. 화면에서는 글자 하나만 고쳤어요.',
        ran: ['OrderScreen', 'Cups'],
        why: { OrderScreen: 'cups를 읽었어요', Title: '“태무 카페” 그대로', Cups: '0에서 1로', Ice: '그대로' },
        highlights: [hl(order, 'Cups(cups)'), hl(parts, 'fun Cups')],
        predict: {
          question: 'OrderScreen이 다시 실행되면 Title도 다시 실행될까요?',
          options: ['네, 부모가 부르니까요', '아니요, 받는 값이 같으니까요'],
          answer: 1,
          explain: '부르는 줄은 지나가지만, 값이 같으면 함수 안으로 들어가지 않고 건너뛰어요.',
        },
      },
    },
    {
      action: '얼음',
      run: {
        caption: '이번에는 “얼음”을 눌렀어요. ice를 읽은 곳도 OrderScreen이라 다시 실행되고, 값이 바뀐 Ice만 함께 실행됐어요.',
        ran: ['OrderScreen', 'Ice'],
        why: { OrderScreen: 'ice를 읽었어요', Title: '그대로', Cups: '1 그대로', Ice: '참에서 거짓으로' },
        highlights: [hl(order, 'ice = !ice'), hl(order, 'Ice(ice)'), hl(parts, 'fun Ice')],
      },
    },
  ];
  return { id: 'value', label: '① 값을 건네요', code: [order, parts], steps: stepsOf(tree, recorded('value'), plans) };
}

function byLambda(): Scenario {
  const tree: Tree = {
    names: ['LazyOrderScreen', 'Title', 'LazyCups'],
    reads: { LazyOrderScreen: 'cups를 읽지 않아요', Title: '이름을 받아요', LazyCups: 'count()가 cups를 읽어요' },
  };
  const plans: Plan[] = [
    {
      action: '처음',
      run: {
        caption: '화면은 앞과 같아요. 다른 것은 하나예요. 숫자 대신 { cups }라는 람다를 건넸어요. 읽는 일은 LazyCups 안에서 일어나요.',
        ran: ['LazyOrderScreen', 'Title', 'LazyCups'],
        why: {},
        highlights: [hl(lazy, 'LazyCups { cups }'), hl(lazy, 'count()')],
      },
    },
    {
      action: '한 잔 더',
      mark: {
        caption: '“한 잔 더”를 눌렀어요. 이번에 cups를 읽은 함수는 LazyCups예요. 표시도 거기에만 붙어요.',
        readers: ['LazyCups'],
        highlights: [hl(lazy, 'cups++'), hl(lazy, 'count()', 'waiting')],
        predict: {
          question: '이번에는 어느 함수에 표시될까요?',
          options: ['LazyOrderScreen', 'LazyCups', '둘 다'],
          answer: 1,
          explain: '람다를 만드는 줄은 cups를 읽지 않아요. count()를 부르는 LazyCups가 읽어요.',
        },
      },
      run: {
        caption: 'LazyCups 하나만 다시 실행됐어요. 부모는 부르지도 않았어요. 화면에 한 일은 앞의 방법과 똑같아요.',
        ran: ['LazyCups'],
        why: { LazyOrderScreen: '읽지 않았어요', Title: '부르지 않았어요', LazyCups: 'cups를 읽었어요' },
        highlights: [hl(lazy, 'count()')],
      },
    },
  ];
  return { id: 'lambda', label: '② 읽는 방법을 건네요', code: [lazy], steps: stepsOf(tree, recorded('lambda'), plans) };
}

export function build(): SceneData {
  const y = readSceneYml('track-compose-recomposition');
  return {
    id: y.id,
    code: y.code,
    title: y.title,
    kind: y.kind,
    learningGoal: y.learning_goal.trim(),
    model: y.model,
    modelNote: y.model_note.trim(),
    layers: [{ id: 'platform', label: '플랫폼 (Compose)' }],
    scenarios: [byValue(), byLambda()],
    verifiedWith: y.verified_with,
    sources: y.sources,
  };
}
