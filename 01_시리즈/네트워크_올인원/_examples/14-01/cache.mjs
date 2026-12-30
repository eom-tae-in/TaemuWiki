// 10분 동안 다시 써도 되는 것을 세 화면에서 불러요. 서버까지 몇 번 가는지 봐요
import { start } from '/lab/see.mjs';
const { b, c, end } = await start();
for (const host of ['www.example.com', 'api.example.com', 'www.example.net']) {
  const p = await c.newPage(); await p.goto('https://' + host + '/?from');
  await p.evaluate(() => fetch('https://img.example.com/logo', { mode: 'no-cors' }));
}
await end();
