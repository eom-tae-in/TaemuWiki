// 같은 서버를 여러 자리에서 부르고, 서버의 기록에서 연결 번호를 견줘요
import { start } from '/lab/see.mjs';
const [WWW, NET, API] = ['www.example.com', 'www.example.net', 'api.example.com'].map(n => `https://${n}:${process.argv[2]}`);
const { b, c, end } = await start();
const tab = async (url, ctx = c) => { const p = await ctx.newPage(); await p.goto(url); return p; };
const call = (p, url, credentials) => p.evaluate(([u, credentials]) => fetch(u, { credentials }).then(r => r.text()), [url, credentials]);
const one = await tab(WWW + '/?tab=1');
await tab(WWW + '/?tab=2');
await call(one, API + '/?cookie=yes', 'include');
await call(one, API + '/?cookie=no', 'omit');
await call(await tab(NET + '/'), API + '/?cookie=yes&from=net', 'include');
await tab(WWW + '/?private', await b.newContext());
await end();
