// 개발할 때처럼 화면은 localhost:3000, API는 8080에 두고, API의 주소를 바꿔 가며 로그인이 이어지는지 봐요
import { createServer } from 'http'; import { start, say } from '/lab/see.mjs';
const FRONT = 'http://localhost:3000';
createServer((q, r) => r.end('<!doctype html><title>dev</title>')).listen(3000);
createServer((q, r) => { r.setHeader('Access-Control-Allow-Origin', FRONT); r.setHeader('Access-Control-Allow-Credentials', 'true');
  if (q.url === '/login') r.setHeader('Set-Cookie', ['lax=1; HttpOnly; SameSite=Lax', 'secure=1; HttpOnly; Secure; SameSite=Lax', 'none=1; HttpOnly; Secure; SameSite=None']);
  r.end(q.headers.cookie ?? '쿠키 없음'); }).listen(8080, '0.0.0.0');
const { b, end } = await start(); say('API의 주소', 26, '다시 온 쿠키', 0);
for (const api of ['http://localhost:8080', 'http://127.0.0.1:8080']) {
  const c = await b.newContext(), p = await c.newPage(); await p.goto(FRONT);
  say(api, 26, await p.evaluate(async api => { const o = { credentials: 'include' }; await fetch(api + '/login', o); return (await fetch(api + '/me', o)).text(); }, api)); await c.close();
}
await end(); process.exit();
