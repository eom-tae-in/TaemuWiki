// 처음 여는 화면이 완성되기까지 언제 무엇을 했는지 줄로 적어요(단위 ms)
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage();
await p.goto('https://www.example.com/'); await p.waitForTimeout(300);
for (const [name, a, b] of await p.evaluate(() => {
  const t = performance.getEntriesByType('navigation')[0], out = [
    ['DNS', t.domainLookupStart, t.domainLookupEnd], ['TCP', t.connectStart, t.secureConnectionStart],
    ['TLS', t.secureConnectionStart, t.connectEnd], ['HTML', t.requestStart, t.responseEnd]];
  for (const r of performance.getEntriesByType('resource')) out.push([r.name.split('/').pop(), r.startTime, r.responseEnd]);
  const paint = performance.getEntriesByName('first-contentful-paint')[0];
  out.push(['첫 그림', paint.startTime, paint.startTime], ['완료', t.loadEventEnd, t.loadEventEnd]); return out;
})) say(name, 12, Math.round(a), 6, Math.round(b));
await end();
