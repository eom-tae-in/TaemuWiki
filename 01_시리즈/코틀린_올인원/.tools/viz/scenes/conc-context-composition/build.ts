// V36 컨텍스트 합치기 — 손으로 만든 장면. 이름과 Job의 결과는 ContextTest가 확인한다.
import type { SceneData } from '../../engine/types.ts';
import { codeBlock, hl, readSceneYml, type Lane } from '../lib.ts';

const SOURCE = '_examples/concurrency/src/commonMain/kotlin/conc/context/Elements.kt';

/** 칸 하나. fresh는 이 단계에서 새로 채워진 칸 */
const slot = (label: string, value: string | null, fresh = false, note?: string): Lane => ({
  id: label, label, state: fresh ? 'running' : 'idle', stateText: value ?? '비어 있음', note,
});

export function build(): SceneData {
  const y = readSceneYml('conc-context-composition');
  const override = codeBlock(SOURCE, 'override');
  const inherit = codeBlock(SOURCE, 'inherit');
  const view = (...lanes: Lane[]) => ({ type: 'lanes' as const, lanes });

  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'concept', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '컨텍스트' }], verifiedWith: y.verified_with, sources: y.sources,
    scenarios: [
      {
        id: 'plus', label: '① 더하면 같은 칸만 바뀌어요', code: [override],
        steps: [
          { caption: '이름과 디스패처를 더했어요. 두 칸이 찬 컨텍스트 하나가 돼요.', highlights: [hl(override, 'val base')], view: view(slot('이름', '기본', true), slot('디스패처', 'Dispatchers.Default', true), slot('Job', null)) },
          {
            caption: '이름을 또 더했어요. 이름 칸은 하나뿐이라 뒤에 더한 것이 남고, 디스패처는 그대로예요. base는 바뀌지 않고 새 컨텍스트가 나와요.', highlights: [hl(override, 'val changed')],
            view: view(slot('이름', '바꿈', true, '"기본"을 밀어냄'), slot('디스패처', 'Dispatchers.Default'), slot('Job', null)),
            predict: { question: 'base + CoroutineName("바꿈")의 디스패처는?', options: ['비어 있어요', '그대로 Default예요'], answer: 1, explain: '더하기는 같은 종류의 칸만 바꿔요. 다른 칸은 왼쪽 것이 그대로 와요.' },
          },
          { caption: 'minusKey는 칸을 비워요. 직접 쓸 일은 드물어요.', highlights: [hl(override, 'val removed')], view: view(slot('이름', null, true), slot('디스패처', 'Dispatchers.Default'), slot('Job', null)) },
        ],
      },
      {
        id: 'inherit', label: '② launch는 물려받고 Job만 새로 채워요', code: [inherit],
        steps: [
          { caption: 'withContext(CoroutineName("부모"))의 본문이에요. 이름만 바꾸고 디스패처는 부른 곳의 것을 써요. Job은 이 블록의 것이 새로 생겨요.', highlights: [hl(inherit, 'withContext(')], view: view(slot('이름', '부모', true), slot('디스패처', '부른 곳과 같음'), slot('Job', 'Job ①', true)) },
          {
            caption: 'launch { }에 아무것도 안 넘겼어요. 이름과 디스패처는 물려받고 Job은 새로 만들어요. 물려받은 Job ①은 새 Job의 부모가 돼요.', highlights: [hl(inherit, '물려받은 자식')],
            view: view(slot('이름', '부모', false, '물려받음'), slot('디스패처', '부른 곳과 같음', false, '물려받음'), slot('Job', 'Job ②', true, '부모는 Job ①')),
            predict: { question: '이 자식의 Job은?', options: ['부모와 같은 Job이에요', '새 Job이고, 부모의 Job과 이어져요'], answer: 1, explain: '코루틴마다 자기 Job이 있어요. 물려받은 Job은 "부모"로 쓰여요.' },
          },
          { caption: 'launch(CoroutineName("따로 지은 이름"))이에요. 넘긴 칸만 바뀌었어요.', highlights: [hl(inherit, '바꿔 적은 자식')], view: view(slot('이름', '따로 지은 이름', true, '넘긴 것이 이김'), slot('디스패처', '부른 곳과 같음', false, '물려받음'), slot('Job', 'Job ③', true, '부모는 Job ①')) },
        ],
      },
    ],
  };
}
