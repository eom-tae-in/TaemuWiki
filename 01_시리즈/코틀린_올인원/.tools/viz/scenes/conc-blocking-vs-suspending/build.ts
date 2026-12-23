// V16 블로킹 vs 중단 — trace.json의 로그 순서를 따라가며 스레드와 두 코루틴의 상태를 보인다.
import type { LanesView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, readJson, readSceneYml } from '../lib.ts';

interface Entry { text: string; line: number; thread: string }
interface Trace { source: string; runs: { blocking: Entry[]; suspending: Entry[] } }
type Lane = LanesView['lanes'][number];

const lane = (id: string, state: Lane['state'], stateText: string, note?: string): Lane => ({ id, label: id === 'main' ? '스레드 main' : `${id} 코루틴`, state, stateText, note });

interface Plan { text: string; caption: string; lanes: Lane[]; held?: string; predict?: Step['predict'] }

export function build(): SceneData {
  const y = readSceneYml('conc-blocking-vs-suspending');
  const trace = readJson<Trace>('.tools/viz/scenes/conc-blocking-vs-suspending/trace.json');

  const scenario = (id: 'blocking' | 'suspending', label: string, note: string, plans: Plan[]): Scenario => {
    const code = codeBlock(trace.source, id);
    const entries = trace.runs[id];
    if (entries.length !== plans.length) throw new Error(`${id}: 기록 ${entries.length}개와 설명 ${plans.length}개의 수가 다릅니다`);
    const steps = plans.map((plan, i): Step => {
      if (entries[i].text !== plan.text) throw new Error(`${id} ${i + 1}번째 기록이 "${entries[i].text}"인데 설명은 "${plan.text}"입니다`);
      const heldLine = plan.held ? code.startLine + code.lines.findIndex((l) => l.includes(plan.held!)) : undefined;
      return {
        caption: plan.caption,
        highlights: [{ file: code.file, line: entries[i].line, kind: 'active' }, ...(heldLine ? [{ file: code.file, line: heldLine, kind: 'suspended' as const }] : [])],
        view: { type: 'lanes', lanes: plan.lanes, logTitle: 'log', log: entries.slice(0, i + 1).map((e, k) => ({ actor: e.text.slice(0, 2), text: e.text, fresh: k === i })) },
        predict: plan.predict,
      };
    });
    return { id, label, note, code: [code], steps };
  };

  const scenarios = [
    scenario('blocking', '① Thread.sleep: 스레드째 멈춰요', '끝나기까지 200 + 100 = 300ms예요. 두 일이 한 줄로 섰어요.', [
      { text: '커피: 물 붓기', caption: '0ms. 커피 코루틴이 먼저 스레드에 올라탔어요. 토스트는 줄에 서 있어요.', lanes: [lane('main', 'running', '커피를 실행'), lane('커피', 'running', '실행 중'), lane('토스트', 'idle', '줄에 섬')] },
      {
        text: '커피: 컵에 따르기', caption: '200ms. 커피가 자는 200ms 동안 스레드도 함께 잤어요. 그래서 토스트가 아니라 커피가 이어서 찍혔어요.',
        lanes: [lane('main', 'running', '커피를 실행', '0~200ms에는 막혀 있었어요'), lane('커피', 'running', '실행 중'), lane('토스트', 'idle', '아직도 줄에 섬', '시작도 못 했어요')],
        predict: { question: '커피가 Thread.sleep(200)을 부르면 다음에 찍히는 줄은?', options: ['토스트: 빵 넣기', '커피: 컵에 따르기'], answer: 1, explain: 'Thread.sleep은 스레드를 재워요. 하나뿐인 스레드가 자니 토스트를 태울 스레드가 없어요.' },
      },
      { text: '토스트: 빵 넣기', caption: '200ms. 커피가 끝나고 나서야 토스트가 시작돼요.', lanes: [lane('main', 'running', '토스트를 실행'), lane('커피', 'done', '끝남'), lane('토스트', 'running', '실행 중')] },
      { text: '토스트: 잼 바르기', caption: '300ms. 토스트가 자는 100ms도 스레드가 함께 기다렸어요. 코루틴을 둘 만든 보람이 없어요.', lanes: [lane('main', 'running', '토스트를 실행', '200~300ms에도 막혀 있었어요'), lane('커피', 'done', '끝남'), lane('토스트', 'running', '실행 중')] },
    ]),
    scenario('suspending', '② delay: 스레드를 놓아줘요', '끝나기까지 200ms예요. 짧은 기다림이 긴 기다림 안에 겹쳤어요.', [
      { text: '커피: 물 붓기', caption: '0ms. 시작은 똑같아요. 커피가 스레드에 올라탔어요.', lanes: [lane('main', 'running', '커피를 실행'), lane('커피', 'running', '실행 중'), lane('토스트', 'idle', '줄에 섬')] },
      {
        text: '토스트: 빵 넣기', held: 'delay(200)', caption: '여전히 0ms예요. 커피가 delay(200)에서 내려오자 빈 스레드에 토스트가 바로 올라탔어요.',
        lanes: [lane('main', 'running', '토스트를 실행'), lane('커피', 'suspended', '멈춤', '200ms에 이어 가요'), lane('토스트', 'running', '실행 중')],
        predict: { question: '커피가 delay(200)을 부르면 다음에 찍히는 줄은?', options: ['토스트: 빵 넣기', '커피: 컵에 따르기'], answer: 0, explain: 'delay는 코루틴만 멈추고 스레드는 놓아줘요. 줄에 서 있던 토스트가 바로 시작해요.' },
      },
      {
        text: '토스트: 잼 바르기', held: 'delay(200)', caption: '100ms. 토스트가 먼저 준비돼서 이어 가고 끝나요. 0~100ms 사이 스레드는 막힌 것이 아니라 비어 있었어요.',
        lanes: [lane('main', 'running', '토스트를 실행'), lane('커피', 'suspended', '멈춤', '100ms 남음'), lane('토스트', 'running', '실행 중')],
        predict: { question: '둘 다 멈춰 있어요. 먼저 다시 실행되는 쪽은?', options: ['커피. 먼저 시작했으니까요', '토스트. 먼저 준비되니까요'], answer: 1, explain: '이어 가는 순서는 기다림이 끝나는 순서예요. 토스트는 100ms, 커피는 200ms예요.' },
      },
      { text: '커피: 컵에 따르기', caption: '200ms. 커피도 이어 가고 끝나요. 바꾼 것은 sleep을 delay로, 한 단어뿐이에요.', lanes: [lane('main', 'running', '커피를 실행'), lane('커피', 'running', '실행 중'), lane('토스트', 'done', '끝남')] },
    ]),
  ];
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'observed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '실행 기록' }], verifiedWith: y.verified_with, sources: y.sources, scenarios,
  };
}
