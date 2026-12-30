// 같은 화면을 네 가지 방법으로 열어, 틀과 내용이 보이고 버튼이 살아난 때를 재요(ms). 그다음 다른 자전거로 옮겨 가요
import { start, say } from '/lab/see.mjs';
const { b, end } = await start(), W = 'https://www.example.com';
const when = p => p.evaluate(() => new Promise(ok => { const got = {}, need = () => got.bike && performance.getEntriesByName('ready').length;
  new PerformanceObserver(l => { for (const e of l.getEntries()) got[e.identifier] ??= Math.round(e.renderTime || e.loadTime); }).observe({ type: 'element', buffered: true });
  const t = setInterval(() => { if (need()) { clearInterval(t); ok([got.frame, got.bike, Math.round(performance.getEntriesByName('ready')[0].startTime)]); } }, 10); }));
say('방법', 10, '틀', 8, '내용', 8, '버튼', 8, '다음 화면', 0);
for (const way of ['spa', 'ssr', 'stream', 'static']) {
  const c = await b.newContext(), p = await c.newPage();
  await p.goto(`${W}/${way}/1`); const [frame, bike, ready] = await when(p); await p.waitForTimeout(300);
  let next;
  if (way === 'spa') next = await p.evaluate(async () => { const t = performance.now(); await show(2); return Math.round(performance.now() - t); });   // 화면을 안 바꾸고 내용만
  else { await p.goto(`${W}/${way}/2`); next = (await when(p))[1]; }
  say(way, 10, frame, 8, bike, 8, ready, 8, next, 0); await c.close();
}
await end();
