// 장면 데이터 형식 — 장면 빌더(scenes/<id>/build.ts)가 만들고, 웹 컴포넌트(<kt-viz>)가 그린다.
// 모든 상태는 단계마다 "완성된 스냅숏"으로 들어 있다. 그래서 뒤로 가기·되감기가 인덱스 이동만으로 된다.

/** 코드 패널에 보여줄 원본 조각. 줄 번호는 원본 파일의 실제 줄 번호다. */
export interface CodeBlock {
  file: string;          // 저장소 기준 경로 (examples/…)
  region: string;        // // region 이름
  startLine: number;     // 첫 줄의 파일 줄 번호
  lines: string[];
}

export type HighlightKind = 'active' | 'waiting' | 'error' | 'suspended';

export interface Highlight {
  file: string;
  line: number;
  kind: HighlightKind;
}

/** 타입 지식 보기: "이 줄에서 컴파일러가 아는 타입". 다른 표로 쓸 때는 caption·columns·changedLabel로 글자를 바꾼다. */
export interface TypesView {
  type: 'types';
  caption?: string;
  columns?: [string, string, string];
  changedLabel?: string;   // 달라진 줄에 붙는 표시. 없으면 '좁혀짐'
  rows: { name: string; type: string; note?: string; changed?: boolean }[];
  diagnostic?: { name: string; message: string; compiler: string };
}

/** 메모리 보기: 호출 스택 프레임과 그 밖의 객체(힙). 참조는 ref로 표시한다. */
export interface MemoryView {
  type: 'memory';
  frames: { name: string; vars: { name: string; value: string; ref?: string }[]; leaving?: boolean }[];
  heap: { id: string; label: string; fields: { name: string; value: string; ref?: string }[]; highlight?: boolean; note?: string }[];
}

/** 실행 레인 보기: 누가 실행 중인가 + 출력 + (선택) continuation 객체 */
export interface LanesView {
  type: 'lanes';
  lanes: { id: string; label: string; state: 'running' | 'idle' | 'waiting' | 'suspended' | 'done'; stateText?: string; note?: string }[];   // stateText: 상태 이름 대신 보일 글자
  log?: { actor: string; text: string; fresh?: boolean }[];   // 없으면 기록 칸을 그리지 않는다
  logTitle?: string;       // 기록 칸의 제목. 없으면 '출력'
  machine?: { title: string; fields: { name: string; value: string; changed?: boolean }[]; chain?: string[]; note?: string };
}

/** 관계 그래프 보기: 위아래로 놓인 상자와 "위로 갈 수 있는" 화살표. rows[0]이 맨 위다. */
export interface GraphView {
  type: 'graph';
  title: string;
  rows: { id: string; label: string; x?: number; state?: 'active' | 'path' | 'target' | 'blocked' }[][];   // x: 가로 위치(0~1). 없으면 고르게 나눈다
  edges: { from: string; to: string; state?: 'path' }[];
  note?: string;
}

/** 막대 보기: 같은 단위로 잰 값 비교. 막대는 0에서 시작하고, 값은 글자로도 함께 적는다. */
export interface BarsView {
  type: 'bars';
  title: string;
  unit: string;
  bars: { label: string; value: number; dim?: boolean }[];   // dim: 이 단계에서 견주지 않는 막대
  note?: string;
}

export type View = TypesView | MemoryView | LanesView | GraphView | BarsView;

export interface Predict {
  question: string;
  options: string[];
  answer: number;
  explain: string;
}

export interface Step {
  caption: string;                         // 이 단계에서 일어난 일 (aria-live로 읽힌다)
  captions?: Record<string, string>;       // 층별 설명 (없으면 caption)
  highlights: Highlight[];
  view: View;
  views?: Record<string, View>;            // 층별 보기 (없으면 view)
  predict?: Predict;                       // 이 단계로 넘어가기 전에 묻는 질문
}

export interface Scenario {
  id: string;
  label: string;
  note?: string;
  code: CodeBlock[];
  steps: Step[];
}

export interface SceneData {
  id: string;
  code: string;            // V02 같은 계획 코드
  title: string;
  kind: string;
  learningGoal: string;
  model: 'concept' | 'observed' | 'mixed';
  modelNote: string;
  layers: { id: string; label: string }[];
  scenarios: Scenario[];
  verifiedWith: Record<string, string>;
  sources: string[];
}
