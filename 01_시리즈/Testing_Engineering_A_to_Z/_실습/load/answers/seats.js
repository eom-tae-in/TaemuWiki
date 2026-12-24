// 연습문제 37. 좌석 열 개를 두고 서른 명이 예매해요. 좌석마다 세 명이에요.
import http from 'k6/http';
import { check } from 'k6';
import exec from 'k6/execution';
import { Counter } from 'k6/metrics';

http.setResponseCallback(http.expectedStatuses(201, 409));

// #region script
const booked = new Counter('booked');

export const options = {
  scenarios: { all: { executor: 'per-vu-iterations', vus: 30, iterations: 1 } },
  thresholds: {
    booked: ['count==10'],                      // 좌석이 열 개니까
    http_req_failed: ['rate==0'],
    http_req_duration: ['p(95)<500'],
  },
};
export default function () {
  const seat = (__VU % 10) + 1;
  const r = http.post(`${__ENV.APP}/seats/${seat}`);
  if (r.status === 201) booked.add(1, { seat: String(seat) });
  check(r, { '201이나 409': () => r.status === 201 || r.status === 409 });
}
// #endregion

if (__ENV.EACH) {
// #region each
for (let seat = 1; seat <= 10; seat++)
  options.thresholds[`booked{seat:${seat}}`] = ['count==1'];   // 좌석마다 한 명
// #endregion
}

export function handleSummary(d) {
  const lines = [];
  for (const [name, m] of Object.entries(d.metrics))
    for (const [rule, r] of Object.entries(m.thresholds || {})) if (!r.ok || !name.includes('{')) lines.push(`${r.ok ? '✓' : '✕'} ${name} ${rule}`);
  return { stdout: `예매 성공 ${d.metrics.booked.values.count}건\n${lines.sort().join('\n')}\n` };
}
