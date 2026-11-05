// 일회성 이행 스크립트: 설계 문서 04(시각화 설계) §7 표를 읽어 viz/plan.yml을 만든다.
// 이행 이후에는 viz/plan.yml과 각 장면의 scene.yml이 원본이다. (ADR-0003)
import fs from 'node:fs';
import path from 'node:path';
import yaml from 'js-yaml';

const ROOT = path.resolve(path.dirname(new URL(import.meta.url).pathname), '../..');
const src = fs.readFileSync(path.join(ROOT, 'meta/design/04-visualizations.md'), 'utf8');
const out = path.join(ROOT, 'viz/plan.yml');
if (fs.existsSync(out) && !process.argv.includes('--force')) {
  console.error('viz/plan.yml이 이미 있습니다. 덮어쓰려면 --force');
  process.exit(1);
}

const sceneIds = {
  V01: 'found-references', V02: 'core-smart-cast', V03: 'core-equality', V04: 'core-closure-capture',
  V05: 'core-hof-call-order', V06: 'core-inline-expansion', V07: 'core-extension-dispatch', V08: 'core-init-order',
  V09: 'core-property-delegation', V10: 'core-variance', V11: 'core-type-hierarchy', V12: 'core-sequence-vs-collection',
  V13: 'core-collection-hierarchy', V14: 'core-exception-unwinding', V15: 'conc-threads-and-coroutines',
  V16: 'conc-blocking-vs-suspending', V17: 'conc-state-machine', V18: 'conc-dispatchers', V19: 'conc-job-tree',
  V20: 'conc-supervisor', V21: 'conc-cooperative-cancellation', V22: 'conc-cold-flow', V23: 'conc-flow-buffering',
  V24: 'conc-flow-cancellation', V25: 'conc-state-shared-flow', V26: 'conc-channel', V27: 'conc-race-and-mutex',
  V28: 'plat-compilation-pipeline', V29: 'kmp-source-sets', V30: 'kmp-expect-actual', V31: 'tool-gradle-lifecycle',
  V32: 'tool-api-vs-implementation', V33: 'found-gc-reachability', V34: 'track-compose-recomposition',
  V35: 'conc-cost-comparison', V36: 'conc-context-composition', V37: 'conc-cold-vs-hot', V38: 'conc-select',
  V39: 'plat-kotlin-from-java', V40: 'core-sealed-when',
};

const rows = [];
for (const line of src.split('\n')) {
  const m = line.match(/^\| (V\d\d) \| ([^|]+) \| ([^|]+) \| ([^|]+) \| ([^|]+) \| ([^|]+) \| (P\d) \|$/);
  if (!m) continue;
  const [, code, title, kind, docsCell, goal, data, priority] = m.map((s) => s.trim());
  const docs = [];
  let prev = null;
  for (const d of [...docsCell.matchAll(/`([^`]+)`/g)].map((x) => x[1])) {
    const full = d.startsWith('…') ? `${prev.split('.').slice(0, -1).join('.')}.${d.slice(1)}` : d;
    docs.push(full);
    prev = full;
  }
  rows.push({ code, id: sceneIds[code], title, kind, docs, goal, data, priority });
}

const header = `# 시각화 계획 레지스트리 — 설계 문서 04 §7의 40개 장면 (원본)
# 장면을 만들면 viz/scenes/<id>/scene.yml을 추가합니다. scene.yml이 있으면 그쪽이 우선합니다.
# 최초 생성: tools/migrate/design-to-viz-plan.mjs (2026-10-23)
`;
fs.writeFileSync(out, header + yaml.dump({ version: 1, scenes: rows }, { lineWidth: 160 }), 'utf8');
console.log(`viz/plan.yml: ${rows.length}개 장면`);
