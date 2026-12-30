// 같은 것을 네 번 불러요. 서버 캐시와 브라우저 캐시가 하나씩 채워져요
import { start, say } from '/lab/see.mjs';
const { b, c, end } = await start(), W = 'https://www.example.com', ASK = W + '/logo?cc=max-age=60&ms=200';
const load = async p => p.evaluate(async url => { performance.clearResourceTimings(); const t = performance.now(); const r = await fetch(url); await r.text();
  const e = performance.getEntriesByType('resource').at(-1); return [Math.round(performance.now() - t) + 'ms', e.transferSize + '바이트', r.headers.get('x-cache')]; }, ASK);
const p = await c.newPage(); await p.goto(W + '/');
const q = await (await b.newContext()).newPage(); await q.goto(W + '/');            // 다른 사람의 브라우저
for (const [who, page] of [['mina, 처음', p], ['jun, 처음', q], ['jun, 다시', q]]) { const [ms, size, x] = await load(page); say(who, 14, ms, 9, size, 12, 'X-Cache ' + x); }
await end();
