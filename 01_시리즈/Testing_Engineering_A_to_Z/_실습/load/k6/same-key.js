// 한 명이 같은 요청을 백 번 보내요. 답은 늘 처음 승인이어야 해요.
import { check } from 'k6';
import { approve, approved, broken } from './bikes.js';
export { handleSummary } from './bikes.js';

export const options = {
  scenarios: { again: { executor: 'shared-iterations', vus: 20, iterations: 100 } },
  summaryTrendStats: ['p(95)', 'p(99)'],
  thresholds: __ENV.RULES === 'no' ? {} : { checks: ['rate==1'] },
};

// #region again
export function setup() { return approve('L1', 'k1', 'P1').json('approvalId'); }

export default function (first) {
  const r = approve('L1', 'k1', 'P1');
  const same = r.status === 201 && r.json('approvalId') === first;
  if (r.status === 201) approved.add(1);
  broken.add(!same);
  check(r, { '처음 승인과 같은 번호': () => same });
}
// #endregion
