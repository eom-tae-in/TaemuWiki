// V37 콜드와 핫 — 듣는 사람마다 처음부터 도는 흐름과, 듣든 말든 흘러가는 흐름을 같은 노래로 견준다.
import type { SceneData } from '../../engine/types.ts';
import { codeBlock, readJson, readSceneYml, timedScenario, type Lane, type TimedEntry } from '../lib.ts';

interface Trace { source: string; runs: Record<string, TimedEntry[]> }

const lane = (id: string, label: string, state: Lane['state'], stateText: string, note?: string): Lane => ({ id, label, state, stateText, note });
const minji = (state: Lane['state'], text: string, note?: string) => lane('minji', '민지', state, text, note);
const junho = (state: Lane['state'], text: string, note?: string) => lane('junho', '준호', state, text, note);
const fileA = (state: Lane['state'], text: string) => lane('file-a', '민지가 튼 파일', state, text);
const fileB = (state: Lane['state'], text: string) => lane('file-b', '준호가 튼 파일', state, text);
const station = (state: Lane['state'], text: string, note?: string) => lane('station', '방송국', state, text, note);
const away = '아직 안 옴';

export function build(): SceneData {
  const y = readSceneYml('conc-cold-vs-hot');
  const trace = readJson<Trace>('.tools/viz/scenes/conc-cold-vs-hot/trace.json');
  const block = (region: string) => codeBlock(trace.source, region);
  const scenarios = [
    timedScenario({
      id: 'file', label: '① 노래 파일 (콜드)', note: '민지는 0ms에, 준호는 150ms에 틀어요.', code: block('cold'), more: [block('listen'), block('two-files')], entries: trace.runs.file,
      plans: [
        { time: 0, caption: '민지가 틀자 그제야 파일이 돌아요. 듣는 사람이 없으면 한 곡도 만들지 않아요.', lanes: [fileA('running', '봄'), minji('running', '봄'), fileB('idle', '없음'), junho('idle', away)] },
        { time: 100, caption: '민지의 두 번째 곡이에요.', lanes: [fileA('running', '여름'), minji('running', '여름'), fileB('idle', '없음'), junho('idle', away)] },
        { time: 150, caption: '준호도 틀었어요. 블록이 처음부터 다시 돌아서 준호는 "봄"부터 들어요.', lanes: [fileA('waiting', '여름 뒤 쉬는 중'), minji('waiting', '여름'), fileB('running', '봄'), junho('running', '봄')], predict: { question: '민지가 "여름"을 듣는 중에 준호가 같은 흐름을 수집해요. 준호가 처음 듣는 곡은?', options: ['봄', '여름', '가을'], answer: 0, explain: '콜드 흐름은 수집할 때마다 처음부터 새로 실행돼요. 두 사람은 서로 모르는 파일 두 개를 틀고 있어요.' } },
        { time: 200, caption: '민지는 "가을"이에요. 준호의 파일과는 상관없이 흘러요.', lanes: [fileA('running', '가을'), minji('running', '가을'), fileB('waiting', '봄 뒤 쉬는 중'), junho('waiting', '봄')] },
        { time: 250, caption: '준호는 이제 "여름"이에요.', lanes: [fileA('waiting', '가을 뒤 쉬는 중'), minji('waiting', '가을'), fileB('running', '여름'), junho('running', '여름')] },
        { time: 350, caption: '둘 다 세 곡을 모두 들었어요. 대신 "파일:"이 여섯 번 찍혔어요. 만드는 일도 두 배예요.', lanes: [fileA('done', '끝남'), minji('done', '3곡 들음'), fileB('running', '가을'), junho('running', '가을', '3곡째')] },
      ],
    }),
    timedScenario({
      id: 'radio', label: '② 라디오 (핫)', note: '민지는 50ms에, 준호는 150ms에 켜요.', code: block('hot'), more: [block('listen'), block('radio')], entries: trace.runs.radio,
      plans: [
        { time: 0, caption: '아무도 안 듣는데 방송은 시작했어요. "봄"은 아무도 듣지 못하고 지나가요.', lanes: [station('running', '봄'), minji('idle', away), junho('idle', away)] },
        { time: 100, caption: '50ms에 켠 민지는 "여름"부터 들어요.', lanes: [station('running', '여름'), minji('running', '여름', '봄을 놓침'), junho('idle', away)] },
        { time: 200, caption: '둘이 같은 순간에 같은 곡을 들어요. "방송국: 가을"은 한 번만 찍혔어요. 한 번 만들어 나눠 들어요.', lanes: [station('running', '가을'), minji('running', '가을'), junho('running', '가을', '봄, 여름을 놓침')] },
        { time: 300, caption: '방송국은 할 일을 다 했는데 민지는 여전히 듣는 중이에요. 핫 흐름의 collect는 스스로 끝나지 않아요. 취소해 줘야 해요.', lanes: [station('done', '송출 끝'), minji('waiting', '다음 곡을 기다림'), junho('waiting', '다음 곡을 기다림')], predict: { question: '방송국의 코루틴이 끝났어요. 민지의 collect는?', options: ['함께 끝난다', '계속 기다린다'], answer: 1, explain: 'SharedFlow에는 "끝"이라는 신호가 없어요. 다음 값이 올지 안 올지 듣는 쪽은 몰라요.' } },
      ],
    }),
  ];
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'observed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '실행 기록' }], verifiedWith: y.verified_with, sources: y.sources, scenarios,
  };
}
