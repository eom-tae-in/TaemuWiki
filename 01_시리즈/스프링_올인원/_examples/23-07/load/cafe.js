// 점심시간 흉내: 열에 여덟은 메뉴를 보고, 둘은 주문해요. 손님은 우리가 느려져도 줄지 않아요(도착률 고정)
import http from 'k6/http';
import { check } from 'k6';
import { SharedArray } from 'k6/data';

const URL = __ENV.URL || 'http://localhost:30080';
const RATE = Number(__ENV.RATE || 200);
const tokens = new SharedArray('tokens', () => JSON.parse(open(__ENV.TOKENS || './tokens.json')));
const HOT = __ENV.HOT === '1';                                   // 모두가 같은 메뉴만 주문하면

export const options = {
  scenarios: {
    lunch: {
      executor: 'constant-arrival-rate', rate: RATE, timeUnit: '1s', duration: __ENV.TIME || '30s',
      preAllocatedVUs: 100, maxVUs: 400,
    },
  },
  thresholds: {
    'http_req_duration{name:menus}': ['p(95)<200'],
    'http_req_duration{name:order}': ['p(95)<500'],
    http_req_failed: ['rate<0.001'],
  },
  summaryTrendStats: ['med', 'p(95)', 'p(99)', 'max'],
};

export function setup() {
  return http.get(`${URL}/api/menus`).json().map(m => m.id);
}

export default function (menus) {
  if (Math.random() < 0.8) {
    check(http.get(`${URL}/api/menus`, { tags: { name: 'menus' } }), { 'menus 200': r => r.status === 200 });
    return;
  }
  const menuId = HOT ? menus[0] : menus[Math.floor(Math.random() * menus.length)];
  const token = tokens[Math.floor(Math.random() * tokens.length)];
  const order = http.post(`${URL}/api/orders`, JSON.stringify({ lines: [{ menuId, quantity: 1 }] }), {
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` }, tags: { name: 'order' },
  });
  check(order, { 'order 201': r => r.status === 201 });
}
