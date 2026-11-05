// 재생기 — 장면의 시나리오·단계·층·재생 상태를 다룬다. DOM과 무관한 순수 로직이라 Node에서 테스트한다.
import type { SceneData, Step, View } from './types.ts';

export interface Clock {
  setTimeout(fn: () => void, ms: number): unknown;
  clearTimeout(handle: unknown): void;
}

export const realClock: Clock = {
  setTimeout: (fn, ms) => globalThis.setTimeout(fn, ms),
  clearTimeout: (h) => globalThis.clearTimeout(h as number),
};

export const SPEEDS = [0.5, 1, 2] as const;
export const BASE_INTERVAL_MS = 1800;

export interface PlayerState {
  scenario: number;
  step: number;
  layer: string;
  playing: boolean;
  speed: number;
  /** 예측 질문에 답하기 전이면 그 단계로 넘어가지 않는다 */
  awaitingPrediction: boolean;
  lastAnswer?: { chosen: number; correct: boolean };
}

export class Player {
  readonly scene: SceneData;
  private clock: Clock;
  private timer: unknown = null;
  private listeners = new Set<(s: PlayerState) => void>();
  state: PlayerState;
  predictMode = true;

  constructor(scene: SceneData, clock: Clock = realClock) {
    if (!scene.scenarios.length) throw new Error(`장면 ${scene.id}에 시나리오가 없습니다`);
    this.scene = scene;
    this.clock = clock;
    this.state = { scenario: 0, step: 0, layer: scene.layers[0]?.id ?? 'language', playing: false, speed: 1, awaitingPrediction: false };
  }

  get scenario() { return this.scene.scenarios[this.state.scenario]; }
  get steps() { return this.scenario.steps; }
  get current(): Step { return this.steps[this.state.step]; }
  get atEnd() { return this.state.step >= this.steps.length - 1; }

  caption(step: Step = this.current): string {
    return step.captions?.[this.state.layer] ?? step.caption;
  }

  view(step: Step = this.current): View {
    return step.views?.[this.state.layer] ?? step.view;
  }

  subscribe(fn: (s: PlayerState) => void): () => void {
    this.listeners.add(fn);
    fn(this.state);
    return () => this.listeners.delete(fn);
  }

  private emit() {
    for (const fn of this.listeners) fn(this.state);
  }

  private set(patch: Partial<PlayerState>) {
    this.state = { ...this.state, ...patch };
    this.emit();
  }

  /** 다음 단계. 다음 단계에 예측 질문이 있으면 먼저 질문을 띄운다. */
  next(): boolean {
    if (this.state.awaitingPrediction) return false;
    if (this.atEnd) { this.pause(); return false; }
    const upcoming = this.steps[this.state.step + 1];
    if (this.predictMode && upcoming.predict) {
      this.stopTimer();
      this.set({ awaitingPrediction: true, playing: false });
      return false;
    }
    this.set({ step: this.state.step + 1, lastAnswer: undefined });
    return true;
  }

  answer(choice: number) {
    if (!this.state.awaitingPrediction) return;
    const upcoming = this.steps[this.state.step + 1];
    const correct = upcoming.predict!.answer === choice;
    this.set({ awaitingPrediction: false, step: this.state.step + 1, lastAnswer: { chosen: choice, correct } });
  }

  prev() {
    if (this.state.step === 0) return;
    this.pause();
    this.set({ step: this.state.step - 1, awaitingPrediction: false, lastAnswer: undefined });
  }

  reset() {
    this.pause();
    this.set({ step: 0, awaitingPrediction: false, lastAnswer: undefined });
  }

  goTo(step: number) {
    const s = Math.max(0, Math.min(step, this.steps.length - 1));
    this.pause();
    this.set({ step: s, awaitingPrediction: false, lastAnswer: undefined });
  }

  selectScenario(index: number) {
    if (index < 0 || index >= this.scene.scenarios.length) return;
    this.pause();
    this.set({ scenario: index, step: 0, awaitingPrediction: false, lastAnswer: undefined });
  }

  selectLayer(layer: string) {
    if (!this.scene.layers.some((l) => l.id === layer)) return;
    this.set({ layer });
  }

  setSpeed(speed: number) {
    this.set({ speed });
    if (this.state.playing) { this.stopTimer(); this.schedule(); }
  }

  play() {
    if (this.state.playing || this.state.awaitingPrediction) return;
    if (this.atEnd) this.set({ step: 0, lastAnswer: undefined });
    this.set({ playing: true });
    this.schedule();
  }

  pause() {
    this.stopTimer();
    if (this.state.playing) this.set({ playing: false });
  }

  toggle() { this.state.playing ? this.pause() : this.play(); }

  private schedule() {
    this.timer = this.clock.setTimeout(() => {
      this.timer = null;
      if (!this.state.playing) return;
      if (this.next() && !this.atEnd) this.schedule();
      else if (this.atEnd) this.set({ playing: false });
    }, BASE_INTERVAL_MS / this.state.speed);
  }

  private stopTimer() {
    if (this.timer !== null) { this.clock.clearTimeout(this.timer); this.timer = null; }
  }
}
