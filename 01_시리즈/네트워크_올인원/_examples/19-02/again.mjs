// 브라우저가 스스로 다시 붙는 모습.  page 19-02/again.mjs
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(); const p = await c.newPage();
const post = path => fetch('http://localhost:8080' + path, { method: 'POST' });
await p.goto('http://localhost:8080/');
await p.exposeFunction('note', (t, what) => say((t / 1000).toFixed(1) + '초', 8, what));
await p.evaluate(() => {
  const t0 = performance.now(), log = what => note(performance.now() - t0, what);
  const es = new EventSource('/stream');
  es.onopen = () => log('붙음');
  es.onerror = () => log(es.readyState === 0 ? '끊김, 다시 붙으려는 중' : '포기함');
  es.addEventListener('order', e => log(`${e.lastEventId}번 ${e.data}`));
});
const nap = ms => new Promise(r => setTimeout(r, ms));
await nap(500); await post('/news?text=accepted');
await nap(500); await post('/cut'); await nap(200); await post('/news?text=picked'); await post('/news?text=arrived');
await nap(2000); await end();
