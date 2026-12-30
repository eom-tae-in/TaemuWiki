// 0.6초 걸리는 첫째와 0.2초 걸리는 둘째 스크립트가 어떤 순서로 실행되는지 봐요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start();
for (const how of ['defer', 'async']) {
  const p = await c.newPage(); await p.goto(`https://www.example.com/${how}-two.html`);
  say(how, 8, (await p.evaluate(() => window.ran)).join(', '));
}
await end();
