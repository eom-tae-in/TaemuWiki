// 시각화 콜아웃 채우기·검사: 노트의 `> [!viz] V02 · 제목` 아래에
// "웹에서 조작하며 보기" 링크와 접힌 단계별 설명을 장면 데이터(.tools/viz/dist/scenes/<id>.json)에서 만들어 넣는다.
// Obsidian에서는 스크립트가 돌지 않으므로 단계 설명으로 읽고, 단계 이동·일시정지·속도 조절은 웹(GitHub Pages)에서 한다.
// 사용: node checks/viz-sync.mjs [--write]   (먼저 npm run viz:build)
import fs from 'node:fs';
import { pathToFileURL } from 'node:url';
import { abs, listNotes, plan, readYaml, REG } from '../lib/repo.mjs';
import { displayFileName } from '../../viz/engine/file-name.ts';

export const name = '시각화 콜아웃';
const HEAD = /^> \[!viz\][+-]?\s*(V\d\d)\b.*$/;

function sceneJson(id) {
  const p = abs(`.tools/viz/dist/scenes/${id}.json`);
  return fs.existsSync(p) ? JSON.parse(fs.readFileSync(p, 'utf8')) : null;
}

/** 강조한 줄을 파일별로 묶는다: "app/build.gradle.kts 5·6행, settings.gradle.kts 2행" */
function highlightedPlaces(highlights, shownFiles) {
  const linesByFile = Map.groupBy(highlights, (highlight) => highlight.file);
  return [...linesByFile]
    .map(([file, group]) => `${displayFileName(file, shownFiles)} ${[...new Set(group.map((h) => h.line))].join('·')}행`)
    .join(', ');
}

/** 장면 데이터 → 콜아웃 본문 줄 (제목 줄 제외) */
export function calloutBody(scene, pagesUrl) {
  const steps = scene.scenarios.reduce((n, s) => n + s.steps.length, 0);
  const out = [
    `> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](${pagesUrl}/viz/${scene.id}/)`,
    `> **학습 목표**: ${scene.learningGoal}`,
    '>',
    `> > [!note]- 단계별 설명 (시나리오 ${scene.scenarios.length}개 · ${steps}단계)`,
  ];
  const layerLabel = (id) => scene.layers.find((l) => l.id === id)?.label ?? id;
  scene.scenarios.forEach((sc, si) => {
    if (si > 0) out.push('> >');
    out.push(`> > **${sc.label}**${sc.note ? ` — ${sc.note}` : ''}`);
    const shownFiles = sc.code.map((block) => block.file);
    sc.steps.forEach((st, i) => {
      const places = highlightedPlaces(st.highlights, shownFiles);
      out.push(`> > ${i + 1}. ${st.caption}${places ? ` (${places})` : ''}`);
      if (st.predict) out.push(`> >     - 🔮 ${st.predict.question} → **${st.predict.options[st.predict.answer]}**. ${st.predict.explain}`);
      for (const [layer, cap] of Object.entries(st.captions ?? {})) if (cap) out.push(`> >     - ${layerLabel(layer)}: ${cap}`);
    });
  });
  out.push('> >', `> > ${scene.modelNote}`);
  return out;
}

export function processNote(notePath, { write = false } = {}) {
  const text = fs.readFileSync(abs(notePath), 'utf8');
  const lines = text.split('\n');
  const vizPlan = readYaml(`${REG}/viz-plan.yml`).scenes;
  const pagesUrl = plan().site.pages_url;
  const errors = [];
  const out = [];
  let changed = 0;
  for (let i = 0; i < lines.length; i++) {
    const m = lines[i].match(HEAD);
    if (!m) { out.push(lines[i]); continue; }
    let j = i + 1;
    while (j < lines.length && lines[j].startsWith('>')) j++;
    const current = lines.slice(i + 1, j);
    const plannedScene = vizPlan.find((s) => s.code === m[1]);
    const scene = plannedScene && sceneJson(plannedScene.id);
    out.push(lines[i]);
    if (!scene) {
      errors.push(`${notePath}:${i + 1} ${m[1]} 장면 데이터가 없습니다 (npm run viz:build 먼저)`);
      out.push(...current);
    } else {
      const body = calloutBody(scene, pagesUrl);
      if (body.join('\n') !== current.join('\n')) {
        changed++;
        if (!write) errors.push(`${notePath}:${i + 1} ${m[1]} 콜아웃 내용이 장면 데이터와 다릅니다 — npm run viz:sync`);
      }
      out.push(...(write ? body : current));
    }
    i = j - 1;
  }
  if (write && changed) fs.writeFileSync(abs(notePath), out.join('\n'), 'utf8');
  return { errors, changed };
}

export function run() {
  const errors = [];
  for (const p of listNotes()) errors.push(...processNote(p).errors);
  return { errors, warnings: [] };
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const write = process.argv.includes('--write');
  let total = 0;
  const errors = [];
  for (const p of listNotes()) {
    const r = processNote(p, { write });
    total += r.changed;
    errors.push(...r.errors);
    if (write && r.changed) console.log(`채움: ${p} (${r.changed}개 시각화)`);
  }
  for (const e of errors) console.error(`오류  ${e}`);
  console.log(write ? `시각화 콜아웃: ${total}개 갱신, 오류 ${errors.length}` : `시각화 콜아웃 검사: 오류 ${errors.length}`);
  process.exit(errors.length ? 1 : 0);
}
