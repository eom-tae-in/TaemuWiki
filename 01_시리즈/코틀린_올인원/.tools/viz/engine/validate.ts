// 장면 데이터 검사 — 빌드와 테스트가 함께 쓴다.
import type { SceneData } from './types.ts';

export function validateScene(scene: SceneData): string[] {
  const errors: string[] = [];
  const layerIds = new Set(scene.layers.map((l) => l.id));
  if (!scene.scenarios.length) errors.push('시나리오가 없습니다');
  for (const sc of scene.scenarios) {
    const where = `${scene.id}/${sc.id}`;
    if (!sc.steps.length) errors.push(`${where}: 단계가 없습니다`);
    if (!sc.code.length) errors.push(`${where}: 코드 조각이 없습니다`);
    sc.steps.forEach((st, i) => {
      const at = `${where} ${i + 1}단계`;
      if (!st.caption.trim()) errors.push(`${at}: 설명이 비어 있습니다`);
      for (const h of st.highlights) {
        const inBlock = sc.code.some((b) => b.file === h.file && h.line >= b.startLine && h.line < b.startLine + b.lines.length);
        if (!inBlock) errors.push(`${at}: 강조 줄 ${h.file}:${h.line}이 코드 조각 밖입니다`);
      }
      for (const k of Object.keys(st.views ?? {})) if (!layerIds.has(k)) errors.push(`${at}: 알 수 없는 층 ${k}`);
      for (const k of Object.keys(st.captions ?? {})) if (!layerIds.has(k)) errors.push(`${at}: 알 수 없는 층 ${k}`);
      for (const v of [st.view, ...Object.values(st.views ?? {})]) {
        if (v.type === 'bars' && v.bars.some((b) => !(b.value > 0))) errors.push(`${at}: 0보다 큰 값만 막대로 그릴 수 있습니다`);
        if (v.type !== 'graph') continue;
        const ids = new Set(v.rows.flat().map((n) => n.id));
        for (const e of v.edges) if (!ids.has(e.from) || !ids.has(e.to)) errors.push(`${at}: 없는 상자를 잇는 화살표 ${e.from} → ${e.to}`);
      }
      if (st.predict) {
        if (i === 0) errors.push(`${at}: 첫 단계에는 예측 질문을 둘 수 없습니다`);
        if (st.predict.answer < 0 || st.predict.answer >= st.predict.options.length) errors.push(`${at}: 예측 정답 번호가 범위 밖입니다`);
      }
    });
  }
  return errors;
}
