// 새 판(v2)을 배포한 뒤 언제 바뀌는지 봐요.  see update.mjs      see update.mjs hurry      see update.mjs gone
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), W = 'https://www.example.com', how = process.argv[2] ?? 'plain';
let p = await c.newPage(); const see = async name => { say(name, 26, await p.title()); await p.waitForTimeout(3000); };
await p.goto(W); await p.evaluate(() => navigator.serviceWorker.ready); await see('처음');
await c.addCookies([{ name: 'v', value: '2', url: W }, { name: how, value: '1', url: W }]); say('v2를 배포함', 0);
for (const n of ['다시 열기', '또 다시 열기', '세 번째로 열기']) { await p.goto(W); await see(n); }
await p.close(); p = await c.newPage(); await p.waitForTimeout(1500); await p.goto(W); await see('탭을 닫고 새로 열기');
say('담아 둔 것', 26, await p.evaluate(() => caches.keys()).then(k => k.join(', ') || '없음')); await end();
