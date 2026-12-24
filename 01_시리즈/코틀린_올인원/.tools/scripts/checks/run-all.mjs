// npm run check — 모든 검사를 실행한다. 오류가 하나라도 있으면 실패(종료 코드 1).
// 시각화 콜아웃 검사는 장면 데이터가 필요하므로 먼저 npm run viz:build 를 실행합니다.
import { checkDocs } from './docs.mjs';
import { run as checkSnippets } from './snippets.mjs';
import { run as checkVizCallouts } from './viz-sync.mjs';
import { run as checkMaps } from './maps.mjs';
import { run as checkReferences } from './references.mjs';
import { checkViz, checkVersions, checkPlan } from './other.mjs';

const checks = [
  ['계획 레지스트리', checkPlan],
  ['노트(front matter·번호·링크·선수 지식·집·근거·문체·용어·단정 표현·파일 이름)', checkDocs],
  ['스니펫', checkSnippets],
  ['시각화 콜아웃', checkVizCallouts],
  ['시각화 짝', checkViz],
  ['홈·파트 지도', checkMaps],
  ['레퍼런스 표', checkReferences],
  ['버전 기준선', checkVersions],
];

let errorCount = 0;
let warningCount = 0;
for (const [name, fn] of checks) {
  const r = fn();
  errorCount += r.errors.length;
  warningCount += r.warnings.length;
  const extra = r.info ? ` · ${Object.entries(r.info).map(([k, v]) => `${k}=${v}`).join(', ')}` : '';
  console.log(`${r.errors.length ? '✗' : '✓'} ${name}: 오류 ${r.errors.length}, 경고 ${r.warnings.length}${extra}`);
  for (const e of r.errors) console.log(`    오류  ${e}`);
  for (const w of r.warnings) console.log(`    경고  ${w}`);
}
console.log(`\n검사: 오류 ${errorCount}, 경고 ${warningCount}`);
process.exit(errorCount ? 1 : 0);
