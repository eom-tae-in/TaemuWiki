// 진행 현황: 계획 레지스트리 + 작성된 노트의 status를 합쳐 단계별·상태별로 집계한다 (ADR-0003)
// 사용: node checks/progress.mjs [--write]   (--write면 레지스트리 progress.yml을 쓴다)
import fs from 'node:fs';
import { pathToFileURL } from 'node:url';
import yaml from 'js-yaml';
import { abs, listNotes, loadDoc, plan, REG } from '../lib/repo.mjs';

export function progress() {
  const written = new Map(listNotes().map(loadDoc).filter((d) => d.fm).map((d) => [d.name, d.fm]));
  const byPhase = {};
  const byStatus = { planned: 0, draft: 0, review: 0, verified: 0, outdated: 0 };
  const notes = [];
  for (const p of plan().docs) {
    const fm = written.get(p.file);
    const status = fm?.status ?? 'planned';
    byStatus[status] = (byStatus[status] ?? 0) + 1;
    byPhase[p.phase] ??= { total: 0, planned: 0, draft: 0, review: 0, verified: 0, outdated: 0 };
    byPhase[p.phase].total++;
    byPhase[p.phase][status]++;
    if (fm) notes.push({ id: p.id, file: p.file, status, checked_kotlin: fm.checked_kotlin ?? null, checked_on: fm.checked_on ?? null });
  }
  return { total: plan().docs.length, byStatus, byPhase, written: notes };
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const p = progress();
  const header = '# 자동 생성 — npm run plan:report. 손으로 고치지 마세요.\n';
  if (process.argv.includes('--write')) {
    fs.writeFileSync(abs(`${REG}/progress.yml`), header + yaml.dump({ generated_on: new Date().toISOString().slice(0, 10), ...p }, { lineWidth: 160 }), 'utf8');
    console.log(`${REG}/progress.yml 기록`);
  }
  console.log(`전체 ${p.total}개 노트:`, p.byStatus);
  for (const [phase, c] of Object.entries(p.byPhase)) console.log(`  단계 ${phase}: ${c.total}개 (계획 ${c.planned}, 초안 ${c.draft}, 검토 ${c.review}, 검증 ${c.verified})`);
}
