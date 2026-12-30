// 같은 요청 세 개를 하나씩 기다렸다가 보낼 때와 한꺼번에 보낼 때, 줄이 어떤 모양인지 봐요(한 칸 25ms)
import { say } from '/lab/see.mjs'; import { open, W } from './tab.mjs';
const { p, read, ask, end } = await open(), three = ['/api/user?wait=100', '/api/orders?wait=100', '/api/coupons?wait=100'];
const draw = (name, list) => { say(name, 0); const t0 = Math.min(...list.map(r => r.asked)), ms = s => Math.round((s - t0) * 1000);
  for (const r of list) { const a = ms(r.asked), z = ms(r.done); say('  ' + r.path.split('?')[0], 16, ' '.repeat(Math.round(a / 25)) + '█'.repeat(Math.round((z - a) / 25)), 22, `${a}에서 ${z}`); } };
await p.goto(W + '/'); await read(); await ask(three); await read();
for (const u of three) await ask([u]); draw('하나씩', await read());
await ask(three); draw('한꺼번에', await read()); await end();
