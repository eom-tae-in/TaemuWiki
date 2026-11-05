// <kt-viz scene="장면-id"> 웹 컴포넌트.
// 사이트 생성기와 무관하게 동작하도록 표준 웹 컴포넌트로 만든다. (meta/design/04 §9)
// 장면 데이터: 기본은 이 스크립트 옆의 scenes/<id>.json, src 속성으로 바꿀 수 있다.
import { Player, SPEEDS } from '../engine/player.ts';
import { esc, renderCode, renderView } from '../engine/render.ts';
import type { SceneData } from '../engine/types.ts';
import { STYLE } from './style.ts';

const SCRIPT_URL = import.meta.url;

class KtViz extends HTMLElement {
  private player: Player | null = null;
  private root: ShadowRoot;
  private unsubscribe: (() => void) | null = null;

  constructor() {
    super();
    this.root = this.attachShadow({ mode: 'open' });
  }

  async connectedCallback() {
    const id = this.getAttribute('scene');
    if (!id) return this.fail('scene 속성이 없습니다');
    const src = this.getAttribute('src') ?? new URL(`./scenes/${id}.json`, SCRIPT_URL).href;
    this.root.innerHTML = `<style>${STYLE}</style><div class="loading">시각화를 불러오는 중…</div>`;
    try {
      const res = await fetch(src);
      if (!res.ok) throw new Error(`${res.status}`);
      const scene = (await res.json()) as SceneData;
      this.player = new Player(scene);
      this.build(scene);
      this.unsubscribe = this.player.subscribe(() => this.update());
    } catch (e) {
      this.fail(`장면 데이터를 불러오지 못했습니다 (${src}): ${(e as Error).message}`);
    }
  }

  disconnectedCallback() {
    this.player?.pause();
    this.unsubscribe?.();
  }

  private fail(message: string) {
    this.root.innerHTML = `<style>${STYLE}</style><p class="error" role="alert">${esc(message)}</p>`;
  }

  private $(sel: string) {
    return this.root.querySelector(sel) as HTMLElement;
  }

  private build(scene: SceneData) {
    const scenarioOptions = scene.scenarios.map((s, i) => `<option value="${i}">${esc(s.label)}</option>`).join('');
    const layerButtons = scene.layers.length > 1
      ? `<fieldset class="layers"><legend>층</legend>${scene.layers.map((l, i) => `<label><input type="radio" name="layer" value="${esc(l.id)}" ${i === 0 ? 'checked' : ''}> ${esc(l.label)}</label>`).join('')}</fieldset>`
      : '';
    const modelLabel = scene.model === 'concept' ? '개념 모델' : scene.model === 'observed' ? '실행 관찰' : '개념 모델 + 실행 관찰';
    this.root.innerHTML = `<style>${STYLE}</style>
<section class="viz" tabindex="0" aria-label="${esc(scene.title)} — 시각화. 스페이스: 재생/일시정지, 좌우 화살표: 단계 이동, Home: 처음으로">
  <header>
    <div class="title"><strong>${esc(scene.title)}</strong> <span class="badge model" title="${esc(scene.modelNote)}">${modelLabel}</span></div>
    <div class="options">
      ${scene.scenarios.length > 1 ? `<label class="scenario">시나리오 <select>${scenarioOptions}</select></label>` : ''}
      ${layerButtons}
      <label class="predict-toggle"><input type="checkbox" checked> 예측 질문</label>
    </div>
  </header>
  <p class="scenario-note"></p>
  <div class="body">
    <div class="code" aria-label="코드"></div>
    <div class="view"></div>
  </div>
  <div class="caption" aria-live="polite"></div>
  <div class="predict" hidden></div>
  <footer class="controls">
    <button type="button" data-act="reset" aria-label="처음으로">⏮</button>
    <button type="button" data-act="prev" aria-label="이전 단계">◀</button>
    <button type="button" data-act="toggle" class="play" aria-label="재생">▶</button>
    <button type="button" data-act="next" aria-label="다음 단계">▶▏</button>
    <label class="speed">속도 <select>${SPEEDS.map((s) => `<option value="${s}" ${s === 1 ? 'selected' : ''}>${s}×</option>`).join('')}</select></label>
    <input type="range" class="scrub" min="0" value="0" aria-label="단계">
    <span class="counter"></span>
  </footer>
  <details class="about"><summary>이 시각화에 대해</summary><p><strong>학습 목표</strong>: ${esc(scene.learningGoal)}</p><p>${esc(scene.modelNote)}</p><p>검증 버전: ${Object.entries(scene.verifiedWith).map(([k, v]) => `${esc(k)} ${esc(v)}`).join(', ')}</p></details>
</section>`;

    const p = this.player!;
    this.root.querySelectorAll<HTMLButtonElement>('button[data-act]').forEach((b) =>
      b.addEventListener('click', () => {
        const act = b.dataset.act!;
        if (act === 'reset') p.reset();
        if (act === 'prev') p.prev();
        if (act === 'next') p.next();
        if (act === 'toggle') p.toggle();
      }),
    );
    this.root.querySelector<HTMLSelectElement>('.scenario select')?.addEventListener('change', (e) => p.selectScenario(Number((e.target as HTMLSelectElement).value)));
    this.root.querySelectorAll<HTMLInputElement>('input[name="layer"]').forEach((r) => r.addEventListener('change', () => p.selectLayer(r.value)));
    this.root.querySelector<HTMLSelectElement>('.speed select')!.addEventListener('change', (e) => p.setSpeed(Number((e.target as HTMLSelectElement).value)));
    this.root.querySelector<HTMLInputElement>('.predict-toggle input')!.addEventListener('change', (e) => { p.predictMode = (e.target as HTMLInputElement).checked; });
    this.root.querySelector<HTMLInputElement>('.scrub')!.addEventListener('input', (e) => p.goTo(Number((e.target as HTMLInputElement).value)));
    this.$('.viz').addEventListener('keydown', (e: KeyboardEvent) => {
      const t = e.target as HTMLElement;
      if (t.tagName === 'SELECT' || t.tagName === 'INPUT') return;
      if (e.key === ' ') { e.preventDefault(); p.toggle(); }
      else if (e.key === 'ArrowRight') { e.preventDefault(); p.next(); }
      else if (e.key === 'ArrowLeft') { e.preventDefault(); p.prev(); }
      else if (e.key === 'Home') { e.preventDefault(); p.reset(); }
      else if (e.key === '+') p.setSpeed(Math.min(2, p.state.speed * 2));
      else if (e.key === '-') p.setSpeed(Math.max(0.5, p.state.speed / 2));
    });
  }

  private update() {
    const p = this.player!;
    const s = p.state;
    const step = p.current;
    this.$('.scenario-note').textContent = p.scenario.note ?? '';
    this.$('.code').innerHTML = renderCode(p.scenario.code, step.highlights);
    this.$('.view').innerHTML = renderView(p.view(step));

    let caption = esc(p.caption(step));
    if (s.lastAnswer && step.predict) {
      caption = `<span class="${s.lastAnswer.correct ? 'right' : 'wrong'}">${s.lastAnswer.correct ? '✓ 맞았습니다.' : `✕ 정답은 "${esc(step.predict.options[step.predict.answer])}"입니다.`}</span> ${esc(step.predict.explain)}<br>${caption}`;
    }
    this.$('.caption').innerHTML = `<span class="step-no">${s.step + 1}단계</span> ${caption}`;

    const predict = this.$('.predict');
    if (s.awaitingPrediction) {
      const q = p.steps[s.step + 1].predict!;
      predict.hidden = false;
      predict.innerHTML = `<p><strong>예측해 보세요</strong> ${esc(q.question)}</p><div class="choices">${q.options.map((o, i) => `<button type="button" data-choice="${i}">${esc(o)}</button>`).join('')}</div>`;
      predict.querySelectorAll<HTMLButtonElement>('button').forEach((b) => b.addEventListener('click', () => p.answer(Number(b.dataset.choice))));
      predict.querySelector<HTMLButtonElement>('button')?.focus();
    } else {
      predict.hidden = true;
      predict.innerHTML = '';
    }

    const play = this.$('.play');
    play.textContent = s.playing ? '⏸' : '▶';
    play.setAttribute('aria-label', s.playing ? '일시정지' : '재생');
    const scrub = this.root.querySelector<HTMLInputElement>('.scrub')!;
    scrub.max = String(p.steps.length - 1);
    scrub.value = String(s.step);
    this.$('.counter').textContent = `${s.step + 1} / ${p.steps.length}`;
    (this.$('[data-act="prev"]') as HTMLButtonElement).disabled = s.step === 0;
    (this.$('[data-act="next"]') as HTMLButtonElement).disabled = p.atEnd || s.awaitingPrediction;
  }
}

if (!customElements.get('kt-viz')) customElements.define('kt-viz', KtViz);
