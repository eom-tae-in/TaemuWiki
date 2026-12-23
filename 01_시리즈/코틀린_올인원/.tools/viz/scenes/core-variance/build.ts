// V10 변성 — Cat과 Animal의 관계가 List, MutableList, Clinic에서 어떻게 달라지는지 맞춰 본다 (개념 모델 + 실제 진단).
import type { GraphView, SceneData, Scenario } from '../../engine/types.ts';
import { codeBlock, diagnosticAt, hl, lineOf, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/generics/Variance.kt';
const ERR = '_examples/core/src/compileErrors/kotlin/core/generics/VarianceRules.kt';

type NodeState = GraphView['rows'][number][number]['state'];
type Direction = 'up' | 'none';

/** 왼쪽에는 Cat과 Animal, 오른쪽에는 그것을 담은 타입 둘을 위아래로 놓는다. */
function pair(top: string, bottom: string, link: Direction, states: Record<string, NodeState>, note?: string): GraphView {
  return {
    type: 'graph',
    title: '아래의 것을 위의 자리에 넣을 수 있나요?',
    rows: [
      [{ id: 'Animal', label: 'Animal', x: 0.22, state: states.Animal }, { id: 'top', label: top, x: 0.7, state: states.top }],
      [{ id: 'Cat', label: 'Cat', x: 0.22, state: states.Cat }, { id: 'bottom', label: bottom, x: 0.7, state: states.bottom }],
    ],
    edges: [{ from: 'Cat', to: 'Animal', state: 'path' }, ...(link === 'up' ? [{ from: 'bottom', to: 'top', state: 'path' as const }] : [])],
    note,
  };
}

function covariant(): Scenario {
  const code = codeBlock(SRC, 'covariant');
  return {
    id: 'covariant',
    label: '① 꺼내기만 하는 List',
    code: [code],
    steps: [
      {
        caption: 'Cat은 Animal의 서브타입이에요. Cat 하나를 Animal 자리에 넣을 수 있어요.',
        highlights: [hl(code, 'val cats: List<Cat>')],
        view: pair('List<Animal>', 'List<Cat>', 'none', { Animal: 'active', Cat: 'active' }),
      },
      {
        caption: 'rollCall은 List<Animal>을 달라고 해요. 목록에서 Animal을 꺼내 이름을 읽기만 해요.',
        highlights: [hl(code, 'fun rollCall(animals')],
        view: pair('List<Animal>', 'List<Cat>', 'none', { top: 'target', bottom: 'active' }, 'List<out E>: E를 꺼내기만 해요.'),
      },
      {
        caption: 'List<Cat>을 넘겨요. 꺼낸 것이 Cat이어도 Animal로 쓰는 데 모자람이 없으니 컴파일돼요.',
        highlights: [hl(code, 'return rollCall(cats)')],
        view: pair('List<Animal>', 'List<Cat>', 'up', { top: 'target', bottom: 'path' }, 'Cat → Animal과 같은 방향이에요. 공변(out)이라고 해요.'),
        predict: {
          question: 'rollCall(cats)는 컴파일될까요?',
          options: ['돼요. 꺼내기만 하니까요', '안 돼요. 타입이 다르니까요'],
          answer: 0,
          explain: 'List는 꺼내기만 하는 타입이라, 고양이 목록을 동물 목록으로 읽어도 틀린 일이 생기지 않아요.',
        },
      },
    ],
  };
}

function invariant(): Scenario {
  const err = codeBlock(ERR, 'variance-rules');
  const hole = codeBlock(SRC, 'hole');
  const diagnostic = diagnosticAt(ERR, lineOf(err, 'val animals: MutableList<Animal>'));
  return {
    id: 'invariant',
    label: '② 넣기도 하는 MutableList',
    code: [err, hole],
    steps: [
      {
        caption: '이번에는 MutableList예요. 꺼내기도 하고 넣기도 해요.',
        highlights: [hl(err, 'val cats: MutableList<Cat>')],
        view: pair('MutableList<Animal>', 'MutableList<Cat>', 'none', { bottom: 'active' }),
      },
      {
        caption: `MutableList<Animal> 자리에 넣으려 하면 컴파일되지 않아요. 실제 오류: ${diagnostic.name} — ${diagnostic.message}`,
        highlights: [hl(err, 'val animals: MutableList<Animal>', 'error')],
        view: pair('MutableList<Animal>', 'MutableList<Cat>', 'none', { top: 'blocked', bottom: 'active' }, '어느 방향으로도 넣을 수 없어요. 무공변이에요.'),
        predict: {
          question: 'Cat은 Animal이에요. MutableList<Cat>을 MutableList<Animal>에 넣을 수 있을까요?',
          options: ['있어요. List와 같아요', '없어요. 넣는 일이 문제가 돼요'],
          answer: 1,
          explain: 'MutableList<Animal>로 보이면 누군가 Dog를 넣을 수 있어요. 진짜 목록은 고양이 목록인데요.',
        },
      },
      {
        caption: '허락했다면 생길 일이에요. addDog는 동물 목록에 강아지를 넣어요. 이 함수만 보면 잘못이 없어요.',
        highlights: [hl(hole, 'animals += Dog("바둑이")')],
        view: pair('MutableList<Animal>', 'MutableList<Cat>', 'none', { top: 'active', bottom: 'blocked' }, '고양이 목록에 강아지가 들어가요.'),
      },
      {
        caption: '강제로 바꿔 실행하면, 고양이 목록에서 꺼낸 강아지에게 purr()를 부르다가 멈춰요. 컴파일러가 앞에서 막은 까닭이에요.',
        highlights: [hl(hole, 'return cats.map { cat -> cat.purr() }', 'error')],
        view: pair('MutableList<Animal>', 'MutableList<Cat>', 'none', { bottom: 'blocked', Cat: 'blocked' }, 'JVM에서 실행하면 ClassCastException이에요.'),
      },
    ],
  };
}

function contravariant(): Scenario {
  const code = codeBlock(SRC, 'consumer');
  const err = codeBlock(ERR, 'variance-rules');
  const diagnostic = diagnosticAt(ERR, lineOf(err, 'fun narrow('));
  return {
    id: 'contravariant',
    label: '③ 받기만 하는 Clinic',
    code: [code, err],
    steps: [
      {
        caption: 'Clinic<in T>는 T를 받기만 해요. AnimalClinic은 어떤 동물이든 진료해요.',
        highlights: [hl(code, 'interface Clinic<in T>'), hl(code, 'class AnimalClinic', 'waiting')],
        view: pair('Clinic<Cat>', 'Clinic<Animal>', 'none', { bottom: 'active' }, '위아래가 Cat, Animal과 반대로 놓여 있어요.'),
      },
      {
        caption: 'visit은 고양이를 볼 병원, Clinic<Cat>을 달라고 해요. 동물 병원을 넘겨도 돼요. 고양이도 동물이니까요.',
        highlights: [hl(code, 'val visited: String = visit(AnimalClinic())'), hl(code, 'fun visit(clinic: Clinic<Cat>)', 'waiting')],
        view: pair('Clinic<Cat>', 'Clinic<Animal>', 'up', { top: 'target', bottom: 'path' }, 'Cat → Animal과 반대 방향이에요. 반공변(in)이라고 해요.'),
        predict: {
          question: '고양이를 볼 병원이 필요해요. 어떤 동물이든 보는 병원을 넘겨도 될까요?',
          options: ['돼요. 고양이도 볼 수 있어요', '안 돼요. Clinic<Cat>이 아니에요'],
          answer: 0,
          explain: '받는 쪽은 더 넓게 받아도 괜찮아요. 그래서 in은 방향이 뒤집혀요.',
        },
      },
      {
        caption: `거꾸로, 고양이 병원을 동물 병원 자리에 넣을 수는 없어요. 강아지가 올 수 있으니까요. 실제 오류: ${diagnostic.name} — ${diagnostic.message}`,
        highlights: [hl(err, 'fun narrow(', 'error')],
        view: pair('Clinic<Cat>', 'Clinic<Animal>', 'none', { top: 'active', bottom: 'blocked' }, 'Clinic<Cat>을 Clinic<Animal> 자리에 넣으려 했어요.'),
      },
    ],
  };
}

export function build(): SceneData {
  const y = readSceneYml('core-variance');
  return {
    id: y.id,
    code: y.code,
    title: y.title,
    kind: y.kind,
    learningGoal: y.learning_goal.trim(),
    model: y.model,
    modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어' }],
    scenarios: [covariant(), invariant(), contravariant()],
    verifiedWith: y.verified_with,
    sources: y.sources,
  };
}
