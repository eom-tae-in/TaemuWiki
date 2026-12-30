// 같은 PUT을 다시 보내며 걸린 시간을 재요. 허락을 물어보는 왕복이 언제 사라지는지 봐요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage();
await p.goto('https://www.example.com/');
const put = u => p.evaluate(async u => { const t = performance.now(); await fetch(u, { method: 'PUT' }); return Math.round(performance.now() - t) + 'ms'; }, u);
const api = 'https://api.example.com/open/bikes', short = 'https://img.example.com/short';
await p.evaluate(u => fetch(u), api); await p.evaluate(u => fetch(u), short);          // 연결은 미리 맺어 둬요
say('Max-Age 1시간', 16, await put(api), 8, await put(api), 8, await put(api));
await p.waitForTimeout(6000); say('6초 뒤', 16, await put(api));
say('Max-Age 없음', 16, await put(short), 8, await put(short));
await p.waitForTimeout(6000); say('6초 뒤', 16, await put(short));
await end();
