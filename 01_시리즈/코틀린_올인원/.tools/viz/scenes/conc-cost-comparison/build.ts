// V35 생성 비용 — measure.json의 실제 측정값을 막대로 보인다 (CostMain.kt가 만든다).
import type { BarsView, SceneData, Scenario, Step } from '../../engine/types.ts';
import { codeBlock, hl, readJson, readSceneYml } from '../lib.ts';

const SRC = '_examples/concurrency/src/jvmMain/kotlin/conc/trace/CostMain.kt';
type Kind = 'platform' | 'virtual' | 'coroutine';
interface Row { kind: Kind; count: number; startMillis: number; memoryMegabytes: number }
interface Measure { rows: Row[] }

const NAME: Record<Kind, string> = { platform: '스레드', virtual: '가상 스레드', coroutine: '코루틴' };

export function build(): SceneData {
  const y = readSceneYml('conc-cost-comparison');
  const { rows } = readJson<Measure>('.tools/viz/scenes/conc-cost-comparison/measure.json');
  const find = (kind: Kind, count: number) => {
    const row = rows.find((r) => r.kind === kind && r.count === count);
    if (!row) throw new Error(`측정값이 없습니다: ${kind} ${count}`);
    return row;
  };
  const code = codeBlock(SRC, 'measured');
  const threads = hl(code, 'builder.start');
  const coroutines = hl(code, 'launch {');
  const waiting = [hl(code, 'gate.await()', 'suspended'), hl(code, 'gate.await()', 'suspended', 2)];
  const ofCount = (kinds: Kind[], count: number) => kinds.map((k) => find(k, count));
  const label = (r: Row) => `${NAME[r.kind]} ${r.count.toLocaleString('ko-KR')}개`;
  const bars = (title: string, unit: string, list: Row[], value: (r: Row) => number, note?: string): BarsView => ({
    type: 'bars', title, unit, bars: list.map((r) => ({ label: label(r), value: value(r) })), note,
  });
  const memory = (r: Row) => r.memoryMegabytes;
  const start = (r: Row) => r.startMillis;
  const all: Kind[] = ['platform', 'virtual', 'coroutine'];
  const times = (a: Row, b: Row, value: (r: Row) => number) => Math.round(value(a) / value(b));

  const memorySteps: Step[] = [
    { caption: '운영체제 스레드 천 개와 4천 개가 모두 기다리는 순간의 메모리예요. 하나에 스택이 하나씩 필요해요.', highlights: [threads, waiting[0]], view: bars('늘어난 메모리', 'MB', [find('platform', 1_000), find('platform', 4_000)], memory, '이 컴퓨터는 한 프로세스에 스레드를 4,096개까지만 허락해요. 그래서 4천 개에서 멈췄어요.') },
    {
      caption: `같은 4천 개를 가상 스레드와 코루틴으로 기다리게 했어요. 코루틴 쪽은 스레드의 약 ${times(find('platform', 4_000), find('coroutine', 4_000), memory)}분의 1이에요.`,
      highlights: [threads, coroutines, ...waiting], view: bars('늘어난 메모리', 'MB', ofCount(all, 4_000), memory),
      predict: { question: '4천 개가 모두 기다릴 때 스레드와 코루틴의 메모리 차이는?', options: ['두 배쯤', '열 배쯤', '마흔 배가 넘어요'], answer: 2, explain: '멈춘 코루틴은 스택 없이 작은 객체 몇 개만 힙에 남겨요.' },
    },
    { caption: '이번에는 십만 개예요. 가상 스레드와 코루틴 모두 거뜬히 기다려요. 가상 스레드는 줄인 스택을 힙에 담아서 코루틴보다 조금 더 써요.', highlights: [coroutines, ...waiting], view: bars('늘어난 메모리', 'MB', [...ofCount(['virtual', 'coroutine'], 100_000), find('platform', 4_000)], memory, '견줄 수 있게 스레드 4천 개를 맨 아래에 뒀어요.') },
  ];
  const startSteps: Step[] = [
    { caption: '4천 개를 만들고 모두 기다리기 시작할 때까지 걸린 시간이에요. 스레드는 만들 때마다 운영체제에 부탁해야 해요.', highlights: [threads, coroutines], view: bars('준비 시간', 'ms', ofCount(all, 4_000), start) },
    {
      caption: '십만 개로 늘려도 가상 스레드와 코루틴은 스레드 4천 개와 비슷하거나 짧아요. 둘의 차이는 이 측정만으로 순위를 매길 만큼 크지 않아요.',
      highlights: [threads, coroutines], view: bars('준비 시간', 'ms', [...ofCount(['virtual', 'coroutine'], 100_000), find('platform', 4_000)], start),
      predict: { question: '코루틴 십만 개를 준비하는 시간은 스레드 4천 개와 견주면?', options: ['스무 배쯤 길어요', '비슷하거나 더 짧아요'], answer: 1, explain: '운영체제에 부탁하지 않고 객체를 만들어 줄에 넣기만 해요.' },
    },
  ];
  const scenarios: Scenario[] = [
    { id: 'memory', label: '① 기다리는 동안의 메모리', code: [code], steps: memorySteps },
    { id: 'start', label: '② 모두 기다리기까지 걸린 시간', note: '계산 속도가 아니라 준비 속도예요.', code: [code], steps: startSteps },
  ];
  return {
    id: y.id, code: y.code, title: y.title, kind: y.kind, learningGoal: y.learning_goal.trim(), model: 'observed', modelNote: y.model_note.trim(),
    layers: [{ id: 'language', label: '측정값' }], verifiedWith: y.verified_with, sources: y.sources, scenarios,
  };
}
