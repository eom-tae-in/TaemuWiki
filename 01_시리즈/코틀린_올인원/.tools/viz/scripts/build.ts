// 시각화 빌드: 장면 데이터(JSON) 생성 → 검사 → 정적 대체본(transcript.md) 생성 → 웹 컴포넌트 번들.
// 결과: .tools/viz/dist/kt-viz.js, .tools/viz/dist/scenes/<id>.json, .tools/viz/scenes/<id>/fallback/transcript.md
// 노트의 [!viz] 콜아웃은 이 장면 데이터로 npm run viz:sync가 채운다.
import fs from 'node:fs';
import path from 'node:path';
import { pathToFileURL } from 'node:url';
import * as esbuild from 'esbuild';
import { validateScene } from '../engine/validate.ts';
import { viewToMarkdown } from '../engine/render.ts';
import type { SceneData } from '../engine/types.ts';
import { ROOT } from '../scenes/lib.ts';

const VIZ = path.join(ROOT, '.tools/viz');
const DIST = path.join(VIZ, 'dist');

export async function buildScenes(): Promise<SceneData[]> {
  const scenes: SceneData[] = [];
  for (const dir of fs.readdirSync(path.join(VIZ, 'scenes'), { withFileTypes: true })) {
    const builder = path.join(VIZ, 'scenes', dir.name, 'build.ts');
    if (!dir.isDirectory() || !fs.existsSync(builder)) continue;
    const mod = await import(pathToFileURL(builder).href);
    const scene = mod.build() as SceneData;
    if (scene.id !== dir.name) throw new Error(`장면 id(${scene.id})가 폴더(${dir.name})와 다릅니다`);
    scenes.push(scene);
  }
  return scenes;
}

function transcript(scene: SceneData): string {
  const out = [
    `# ${scene.title} — 텍스트 대체본`,
    '',
    `> 자동 생성 (viz/scripts/build.ts). 손으로 고치지 마세요. 인터랙티브 버전은 사이트의 \`<kt-viz scene="${scene.id}">\`입니다.`,
    `> 학습 목표: ${scene.learningGoal}`,
    `> ${scene.modelNote}`,
    '',
  ];
  for (const sc of scene.scenarios) {
    out.push(`## ${sc.label}`, '');
    if (sc.note) out.push(sc.note, '');
    for (const b of sc.code) {
      out.push(`\`${b.file}\` (${b.startLine}~${b.startLine + b.lines.length - 1}행)`, '', '```kotlin', ...b.lines, '```', '');
    }
    sc.steps.forEach((st, i) => {
      out.push(`### ${i + 1}단계`, '');
      if (st.predict) out.push(`**예측 질문**: ${st.predict.question} (${st.predict.options.map((o, j) => `${j + 1}) ${o}`).join(' ')}) → 정답: ${st.predict.options[st.predict.answer]}. ${st.predict.explain}`, '');
      out.push(st.caption, '');
      if (st.highlights.length) out.push(`강조: ${st.highlights.map((h) => `${h.line}행(${h.kind})`).join(', ')}`, '');
      out.push(viewToMarkdown(st.view), '');
      for (const [layer, v] of Object.entries(st.views ?? {})) {
        const label = scene.layers.find((l) => l.id === layer)?.label ?? layer;
        out.push(`**${label}**: ${st.captions?.[layer] ?? ''}`, '', viewToMarkdown(v), '');
      }
    });
  }
  return out.join('\n').replace(/\n{3,}/g, '\n\n') + '\n';
}

async function main() {
  const scenes = await buildScenes();
  let failed = false;
  fs.mkdirSync(path.join(DIST, 'scenes'), { recursive: true });
  for (const s of scenes) {
    const errors = validateScene(s);
    if (errors.length) {
      failed = true;
      errors.forEach((e) => console.error(`오류  ${e}`));
      continue;
    }
    fs.writeFileSync(path.join(DIST, 'scenes', `${s.id}.json`), JSON.stringify(s), 'utf8');
    const fb = path.join(VIZ, 'scenes', s.id, 'fallback');
    fs.mkdirSync(fb, { recursive: true });
    fs.writeFileSync(path.join(fb, 'transcript.md'), transcript(s), 'utf8');
    console.log(`장면 ${s.id}: 시나리오 ${s.scenarios.length}개, 단계 ${s.scenarios.reduce((n, x) => n + x.steps.length, 0)}개`);
  }
  if (failed) process.exit(1);
  await esbuild.build({
    entryPoints: [path.join(VIZ, 'element/kt-viz.ts')],
    bundle: true,
    format: 'esm',
    target: 'es2022',
    minify: true,
    outfile: path.join(DIST, 'kt-viz.js'),
    logLevel: 'warning',
  });
  console.log(`번들: .tools/viz/dist/kt-viz.js (${(fs.statSync(path.join(DIST, 'kt-viz.js')).size / 1024).toFixed(1)} KB)`);
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) await main();
