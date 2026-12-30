// 튀는 순간의 보기. 1초에 RATE번씩 10초 동안 대여소 서비스를 바로 불러요
import http from 'k6/http';
export const options = {
  scenarios: { peak: { executor: 'constant-arrival-rate', rate: +__ENV.RATE, timeUnit: '1s', duration: '10s', preAllocatedVUs: 100, maxVUs: 400 } },
  summaryTrendStats: ['med', 'p(95)', 'p(99)'],
};
export default function () {
  const id = Math.min(3000, Math.floor(1 / (1 - Math.random())));       // 몇몇 인기 있는 대여소에 몰려요
  http.get(`http://station:8080/stations/${id}`, { tags: { name: 'station' } });
}
