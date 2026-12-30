// 닫힌 방식: 손님 10명이 저마다 답을 받은 다음에야 다음 것을 보내요
import http from 'k6/http';

export const options = {
  scenarios: { shop: { executor: 'constant-vus', vus: 10, duration: '10s' } },
  summaryTrendStats: ['med', 'p(90)', 'p(99)', 'max'],
};

export default function () { http.get('http://localhost:8080/'); }
