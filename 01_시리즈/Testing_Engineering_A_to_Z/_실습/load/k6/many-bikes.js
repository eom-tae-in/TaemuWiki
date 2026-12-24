// 자전거마다 한 명씩 요청해요. 정한 속도로 새 요청이 와요.
import exec from 'k6/execution';
import { check } from 'k6';
import { approve, approved, broken } from './bikes.js';
export { handleSummary } from './bikes.js';

// #region options
const rate = Number(__ENV.RATE || 50), vus = Number(__ENV.VUS || 20);

export const options = {
  scenarios: {
    arrivals: {
      executor: 'constant-arrival-rate',        // 답을 기다리지 않고 정한 수만큼 시작해요
      rate, timeUnit: '1s', duration: '10s',
      preAllocatedVUs: vus, maxVUs: vus,
    },
  },
  summaryTrendStats: ['p(95)', 'p(99)'],
  thresholds: {
    http_req_duration: ['p(95)<250'],
    broken_promise: ['rate==0'],
    ...(__ENV.DROPS === 'ok' ? {} : { dropped_iterations: ['count==0'] }),
  },
};
// #endregion

export default function () {
  const n = exec.scenario.iterationInTest + 1;
  const r = approve(`L${(n % 100) + 1}`, `k${n}`, `P${n}`);
  if (r.status === 201) approved.add(1);
  broken.add(r.status !== 201);
  check(r, { '승인됨': () => r.status === 201 });
}
