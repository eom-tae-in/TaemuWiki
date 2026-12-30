// 크롬이 stale-while-revalidate를 어떻게 쓰는지 봐요. 1초 지나면 옛것이지만 30초까지는 먼저 보여 주고 뒤에서 받아요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), P = 'https://api.example.com', p = await c.newPage(); await p.goto(P + '/__log?clear');
const wait = s => new Promise(ok => setTimeout(ok, s * 1000));
const get = async (when, cc) => { const [ms, t] = await p.evaluate(async u => { const a = performance.now(); const t = await (await fetch(u)).text(); return [Math.round(performance.now() - a), t.split('\n')[0]]; }, `${P}/s?ms=300&cc=${cc}`); say(when, 14, ms + 'ms', 10, t); };
for (const cc of ['max-age=1', 'max-age=1,stale-while-revalidate=30']) { console.log(cc); await get('처음', cc); await wait(2); await get('2초 뒤', cc); await wait(0.6); await get('바로 다시', cc); }
await end();
