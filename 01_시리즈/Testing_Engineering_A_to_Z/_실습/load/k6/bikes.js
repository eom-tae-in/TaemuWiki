// 부하 시험 스크립트가 함께 쓰는 것들이에요.
import http from 'k6/http';
import { Counter, Rate } from 'k6/metrics';

// #region metrics
export const approved = new Counter('approved');            // 승인된 수
export const refused = new Counter('refused');              // 약속대로 거절된 수
export const broken = new Rate('broken_promise');           // 약속에 없는 답의 비율
// #endregion

// #region approve
export function approve(rider, key, bikeId) {
  return http.post(`${__ENV.APP}/tenants/A/approvals`, JSON.stringify({ bikeId }), {
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer test-${rider}`,
      'Idempotency-Key': key,
    },
  });
}
// #endregion

const count = (d, name) => (d.metrics[name] ? d.metrics[name].values.count : 0);
const percent = (d, name) => (d.metrics[name] ? `${(100 * d.metrics[name].values.rate).toFixed(1)}%` : '0.0%');

// 끝나면 볼 것만 짧게 적어요. 이 함수를 지우면 k6가 전체 표를 보여줘요
export function handleSummary(d) {
  const t = d.metrics.http_req_duration.values;
  const lines = [
    `요청 ${count(d, 'http_reqs')}개, 시작하지 못한 반복 ${count(d, 'dropped_iterations')}개`,
    `승인 ${count(d, 'approved')}, 약속한 거절 ${count(d, 'refused')}, 약속에 없는 답 ${percent(d, 'broken_promise')}, http_req_failed ${percent(d, 'http_req_failed')}`,
    `check 통과 ${percent(d, 'checks')}, p95 ${t['p(95)'].toFixed(0)}ms, p99 ${t['p(99)'].toFixed(0)}ms`,
  ];
  const rules = [];
  for (const [name, m] of Object.entries(d.metrics))
    for (const [rule, r] of Object.entries(m.thresholds || {})) rules.push(`${r.ok ? '✓' : '✕'} ${name} ${rule}`);
  return { stdout: [...lines, ...rules.sort((a, b) => (a.slice(2) < b.slice(2) ? -1 : 1))].join('\n') + '\n' };
}
