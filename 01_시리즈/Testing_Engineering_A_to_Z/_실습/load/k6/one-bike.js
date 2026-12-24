// 백 명이 자전거 한 대를 두고 한 번씩 요청해요. 한 명만 승인돼야 해요.
import http from 'k6/http';
import { check } from 'k6';
import { approve, approved, refused, broken } from './bikes.js';
export { handleSummary } from './bikes.js';

if (__ENV.KNOWN !== 'no') http.setResponseCallback(http.expectedStatuses(201, 409));

// #region options
export const options = {
  scenarios: {
    race: { executor: 'per-vu-iterations', vus: 100, iterations: 1 },
  },
  summaryTrendStats: ['p(95)', 'p(99)'],
  thresholds: __ENV.RULES === 'no' ? {} : {
    broken_promise: ['rate==0'],                // 201이나 약속한 409만
    approved: ['count==1'],                     // 한 명만
  },
};
// #endregion

// #region race
export default function () {
  const r = approve(`L${__VU}`, 'k1', 'P1');
  const won = r.status === 201;
  const lost = r.status === 409 && r.json('code') === 'BIKE_UNAVAILABLE';
  if (won) approved.add(1);
  if (lost) refused.add(1);
  broken.add(!won && !lost);
  check(r, { '승인되거나 약속대로 거절됨': () => won || lost });
}
// #endregion
