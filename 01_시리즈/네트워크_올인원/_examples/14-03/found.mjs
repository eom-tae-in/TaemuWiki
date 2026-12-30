// 화면이 쓰는 파일을 언제 부르고 언제 받았는지 재요(ms)
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage();
await p.goto(`https://www.example.com/${process.argv[2]}.html`); await p.waitForTimeout(500);
for (const [name, a, b] of await p.evaluate(() => { const base = performance.getEntriesByType('navigation')[0].responseStart;
  return performance.getEntriesByType('resource').map(r => [r.name.split('/').pop(), r.startTime - base, r.responseEnd - base].map(v => +v ? Math.round(v) : v)); }))
  say(name, 16, a, 6, b);
await end();
