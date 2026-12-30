// 화면을 닫고 서비스 워커가 잠든 뒤에 푸시가 오면.  page 19-08/asleep.mjs
import { start, say } from '/lab/see.mjs'; import http from 'http'; import fs from 'fs';
const t0 = Date.now(), log = what => say(((Date.now() - t0) / 1000).toFixed(1) + '초', 8, what), nap = ms => new Promise(r => setTimeout(r, ms));
http.createServer((q, r) => {
  if (q.url === '/sw.js') return r.writeHead(200, { 'content-type': 'text/javascript' }).end(fs.readFileSync('/ex/19-08/sw.js'));
  if (q.url === '/shown') { let b = ''; q.on('data', d => b += d).on('end', () => { log('  알림을 띄움: ' + b); r.end(); }); return; }
  r.writeHead(200, { 'content-type': 'text/html' }).end('<title>우리 가게</title>');
}).listen(8000);
const { b, c, end } = await start(); await c.grantPermissions(['notifications'], { origin: 'http://localhost:8000' });
const p = await c.newPage(); await p.goto('http://localhost:8000/');
const spare = await c.newPage(); const s = await c.newCDPSession(spare);           // 우리 사이트가 아닌 빈 화면
let id, state; s.on('ServiceWorker.workerRegistrationUpdated', e => { for (const r of e.registrations) if (r.scopeURL.includes(':8000')) id = r.registrationId; });
const names = { running: '깨어 있음', stopped: '잠듦' };
s.on('ServiceWorker.workerVersionUpdated', e => { for (const v of e.versions) if (v.scriptURL.includes(':8000') && names[v.runningStatus] && v.runningStatus !== state) { state = v.runningStatus; log('서비스 워커: ' + names[state]); } });
await p.evaluate(() => navigator.serviceWorker.register('/sw.js').then(() => navigator.serviceWorker.ready)); await s.send('ServiceWorker.enable'); await nap(500);
await p.close(); log('우리 가게 화면을 닫음');
await s.send('ServiceWorker.stopAllWorkers'); await nap(1000);                      // 할 일이 없으면 크롬이 재우는데, 개발자 도구가 붙어 있으면 안 자서 직접 재워요
for (const [title, tag] of [['배송 출발', '주문123'], ['배송 완료', '주문123'], ['새 쿠폰', '쿠폰']]) {
  log('푸시가 옴: ' + title); await s.send('ServiceWorker.deliverPushMessage', { origin: 'http://localhost:8000', registrationId: id, data: JSON.stringify({ title, tag }) }); await nap(1000);
}
await end(); process.exit();
