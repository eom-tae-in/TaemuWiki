// V40 sealed와 when — 컴파일러가 아는 종류의 목록과 when의 가지를 맞춰 본다 (개념 모델 + 실제 진단).
import type { GraphView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, diagnosticAt, hl, lineOf, readSceneYml } from '../lib.ts';

const SRC = '_examples/core/src/commonMain/kotlin/core/classes/SealedHierarchies.kt';
const ERR = '_examples/core/src/compileErrors/kotlin/core/classes/SealedRules.kt';

type NodeState = GraphView['rows'][number][number]['state'];

function tree(kinds: string[], states: Record<string, NodeState>, note?: string): GraphView {
  return {
    type: 'graph',
    title: '컴파일러가 아는 Payment의 종류',
    rows: [
      [{ id: 'Payment', label: 'Payment (sealed)', x: 0.5, state: states.Payment }],
      kinds.map((id, i) => ({ id, label: id, x: (i + 0.5) / kinds.length, state: states[id] })),
    ],
    edges: kinds.map((id) => ({ from: id, to: 'Payment', state: states[id] === 'path' || states[id] === 'active' ? 'path' : undefined })),
    note,
  };
}

function scenario(): Scenario {
  const sealed = codeBlock(SRC, 'sealed');
  const receipt = codeBlock(SRC, 'exhaustive');
  const err = codeBlock(ERR, 'sealed-rules');
  const missing = diagnosticAt(ERR, lineOf(err, 'fun receipt('));
  const known = ['Card', 'Transfer', 'Cash'];
  const grown = ['Card', 'Cash', 'Point'];
  const steps: Step[] = [
    {
      caption: 'sealed interface Payment의 직계 종류는 셋이에요. 다른 모듈이나 다른 패키지에서 더할 수 없으니, 컴파일러는 이것이 전부라는 것을 알아요.',
      highlights: [hl(sealed, 'sealed interface Payment')],
      view: tree(known, { Payment: 'active' }),
    },
    {
      caption: 'when의 첫 가지가 Card를 맡아요. 남은 종류는 Transfer와 Cash예요.',
      highlights: [hl(receipt, 'is Payment.Card')],
      view: tree(known, { Payment: 'active', Card: 'path' }, '맡은 종류: 1 / 3'),
    },
    {
      caption: '둘째 가지가 Transfer를 맡아요. 하나 남았어요.',
      highlights: [hl(receipt, 'is Payment.Transfer')],
      view: tree(known, { Payment: 'active', Card: 'path', Transfer: 'path' }, '맡은 종류: 2 / 3'),
    },
    {
      caption: '셋째 가지까지 있으면 빠진 종류가 없어요. else 없이도 when이 완전해요.',
      highlights: [hl(receipt, 'Payment.Cash ->')],
      view: tree(known, { Payment: 'active', Card: 'path', Transfer: 'path', Cash: 'path' }, '맡은 종류: 3 / 3'),
      predict: {
        question: '세 가지를 다 적었어요. else도 적어야 할까요?',
        options: ['네. when에는 늘 else가 필요해요', '아니요. 더 올 수 있는 종류가 없어요'],
        answer: 1,
        explain: '계층이 닫혀 있으니 컴파일러가 세어 보고 빠짐없다고 판단해요. else를 적으면 오히려 이 검사를 잃어요.',
      },
    },
    {
      caption: `다른 예에서 Point를 새로 더했어요. when은 그대로라 Point를 맡은 가지가 없어요. 실제 오류: ${missing.name} — ${missing.message}`,
      highlights: [hl(err, 'data class Point'), hl(err, 'fun receipt(', 'error')],
      view: tree(grown, { Payment: 'active', Card: 'path', Cash: 'path', Point: 'blocked' }, '맡은 종류: 2 / 3. 고쳐야 할 곳을 컴파일러가 짚어 줘요.'),
      predict: {
        question: '종류를 하나 더하고 when을 고치지 않으면 어떻게 될까요?',
        options: ['실행하다가 그 종류를 만나면 멈춰요', '컴파일되지 않아요'],
        answer: 1,
        explain: '빠진 가지가 있는 when 식은 컴파일되지 않아요. 고칠 곳을 실행 전에 모두 찾을 수 있어요.',
      },
    },
  ];
  return { id: 'exhaustive', label: '닫힌 계층과 빠짐없는 when', code: [sealed, receipt, err], steps };
}

export function build(): SceneData {
  const y = readSceneYml('core-sealed-when');
  return {
    id: y.id,
    code: y.code,
    title: y.title,
    kind: y.kind,
    learningGoal: y.learning_goal.trim(),
    model: y.model,
    modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '언어' }],
    scenarios: [scenario()],
    verifiedWith: y.verified_with,
    sources: y.sources,
  };
}
