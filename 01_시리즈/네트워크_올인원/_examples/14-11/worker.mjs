// 서비스 워커가 자리를 잡은 뒤, 화면을 여는 시간과 선이 끊긴 때를 봐요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage(), W = 'https://www.example.com';
const open = async (name, path = '/') => { const t = Date.now(); const ok = await p.goto(W + path).then(() => true, () => false); 
  say(name, 26, ok ? await p.title() : '안 열림', 10, ok ? Math.round(await p.evaluate(() => performance.getEntriesByType('navigation')[0].responseEnd)) + 'ms' : '', 10,
    ok && await p.evaluate(() => navigator.serviceWorker.controller) ? '워커를 거침' : '워커를 안 거침'); };
await open('첫 방문'); await p.evaluate(() => navigator.serviceWorker.ready); await p.waitForTimeout(500);
await open('두 번째 방문');
await c.setOffline(true);
await open('선이 끊긴 채로'); await open('안 담아 둔 화면', '/news');
say('API', 26, await p.evaluate(() => fetch('/api').then(r => r.status, () => '실패')));
await end();
