// 허술한 버전. 201이나 409면 모두 괜찮다고 해요.
import http from 'k6/http';
import { check } from 'k6';
import { approve, approved, refused } from './bikes.js';
export { handleSummary } from './bikes.js';

http.setResponseCallback(http.expectedStatuses(201, 409));

// #region loose
export const options = {
  scenarios: {
    race: { executor: 'per-vu-iterations', vus: 100, iterations: 1 },
  },
  summaryTrendStats: ['p(95)', 'p(99)'],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<2000'],
    checks: ['rate==1'],
  },
};
export default function () {
  const r = approve(`L${__VU}`, 'k1', 'P1');
  if (r.status === 201) approved.add(1); else refused.add(1);
  check(r, { '201이나 409': () => r.status === 201 || r.status === 409 });
}
// #endregion
