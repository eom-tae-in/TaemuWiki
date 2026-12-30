// 한 시간 두기로 한 답을 브라우저에서 비우는 두 가지 방법
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), P = 'https://api.example.com', p = await c.newPage(); await p.goto(P + '/__log');
const get = (u, o) => p.evaluate(([u, o]) => fetch(u, o).then(r => r.text()).then(t => t.split('\n')[0]), [u, o]), a = P + '/a?cc=max-age=3600', b = P + '/b?cc=max-age=3600';
await get(P + '/__set?v=v1'); say('처음', 28, await get(a), 22, await get(b));
await get(P + '/__set?v=v2'); say('원본을 v2로 고친 뒤', 28, await get(a), 22, await get(b));
await get(a, { method: 'POST' }); say('첫 주소에 POST를 보낸 뒤', 28, await get(a), 22, await get(b));
await get(P + '/out?clear=1'); say('Clear-Site-Data를 받은 뒤', 28, await get(a), 22, await get(b));
await end();
