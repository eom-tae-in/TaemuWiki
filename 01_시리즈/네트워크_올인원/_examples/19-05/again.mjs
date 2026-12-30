// 서버가 10초쯤 죽었다 살아나는 동안의 손님.  page 19-05/again.mjs
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(); const t0 = Date.now();
const p = await c.newPage(); await p.goto('http://localhost:8080/');
await p.exposeFunction('note', what => say(((Date.now() - t0) / 1000).toFixed(1) + '초', 8, what));
await p.addScriptTag({ path: '/ex/19-05/client.js' });
await p.evaluate(() => keep('ws://localhost:8080/chat', { onState: note })); console.log('준비');
await new Promise(r => setTimeout(r, 30000)); await end(); process.exit();
