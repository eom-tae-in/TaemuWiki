// 화면마다 첫 그림, HTML을 다 읽은 때, 모두 끝난 때를 재요(ms)
import { start, say } from '/lab/see.mjs';
const { c, end } = await start();
say('화면', 10, '첫 그림', 10, '다 읽음', 10, '모두 끝', 10);
for (const name of process.argv.slice(2)) {
  const p = await c.newPage(); await p.goto(`https://www.example.com/${name}.html`); await p.waitForTimeout(1500);
  const [fcp, dcl, load] = await p.evaluate(() => { const n = performance.getEntriesByType('navigation')[0];
    const base = n.responseStart, fcp = performance.getEntriesByName('first-contentful-paint')[0]?.startTime ?? NaN;
    return [fcp - base, n.domContentLoadedEventStart - base, n.loadEventStart - base].map(Math.round); });
  say(name, 10, fcp, 10, dcl, 10, load, 10); await p.close();
}
await end();
