// 열린 방식: 앞의 답과 상관없이 1초에 RATE개를 시작해요
import http from 'k6/http';

export const options = {
  scenarios: {
    shop: {
      executor: 'constant-arrival-rate',
      rate: Number(__ENV.RATE || 200), timeUnit: '1s', duration: '10s',
      preAllocatedVUs: Number(__ENV.VUS || 600),
    },
  },
  // P99를 주면 넘었을 때 실패로 끝나요(끝내는 값 99). 못 시작한 것이 있어도 실패예요
  thresholds: __ENV.P99 ? {
    http_req_duration: [`p(99)<${__ENV.P99}`],
    dropped_iterations: ['count==0'],
  } : {},
  summaryTrendStats: ['med', 'p(90)', 'p(99)', 'max'],
};

export default function () { http.get('http://localhost:8080/'); }
