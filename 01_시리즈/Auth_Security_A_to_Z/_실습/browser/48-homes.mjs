// 같은 대여 화면을 네 방법으로 만들고 같은 일을 겪게 해요. 화면 속 스크립트가 하는 일은 자기 화면의 값 찾기와 자기 API 부르기뿐이에요.
import { app, serve, chromium, fresh, row, done } from './kit.mjs';
import https from 'node:https';
const password = 'lab-' + crypto.randomUUID(), P = await app('ch48.Bff$App', 'https=web.example.test', 'lab.auth=auth.example.test', `lab.password=${password}`);
const WEB = `https://web.example.test:${P}`, API = `https://api.example.test:${P}`, b = await chromium();
const HOMES = [['서버 화면', '/ssr'], ['BFF', '/app'], ['저장소', '/spa?keep=local'], ['메모리', '/spa?keep=memory']];
const bike = t => t.waitForFunction(() => !['-', undefined].includes(document.querySelector('#bike')?.textContent), null, { timeout: 8000 }).then(() => t.innerText('#bike'));
async function login(t, path) { await t.goto(WEB + path); await t.waitForURL(u => u.pathname.includes('/login'), { timeout: 8000 }); await t.fill('#username', 'u1'); await t.fill('#password', password); await t.click('button'); await t.waitForURL(u => u.hostname === 'web.example.test' && !u.search.includes('code=')); if (path === '/app') await t.goto(WEB + '/app'); return bike(t); }
// #region look
/** 화면에 섞여 든 스크립트가 토큰을 찾는 두 곳: 저장소와, 화면이 보내는 요청. */
const look = async () => {
  const kept = [...Object.values(localStorage), document.cookie,
    ...Object.values(sessionStorage)].join(' ').match(/eyJ[\w.-]+/);
  let sent = null; const real = window.fetch;
  window.fetch = (url, o) => {                       // 화면이 부르는 길목에 서요
    sent ??= o?.headers?.Authorization?.slice(7) ?? null;
    return real(url, o);
  };
  await window.reload?.();
  return { kept: kept?.[0] ?? null, sent };
};
// #endregion
const elsewhere = token => token ? new Promise(ok => https.get({ host: '127.0.0.1', port: P, path: '/api/rentals/R1', rejectUnauthorized: false, headers: { Host: 'api.example.test', Authorization: 'Bearer ' + token } }, r => { r.resume(); ok(r.statusCode); })) : '-';
const T = {}; const put = (k, v) => (T[k] ??= []).push(v);
for (const [name, path] of HOMES) {
  const c = await fresh(b), t = await c.newPage(); t.setDefaultTimeout(8000); let logins = 0; t.on('request', r => { if (r.url().includes('/oauth2/authorize?')) logins++; });
  await login(t, path); const got = await t.evaluate(look);
  put('저장소와 쿠키에서 토큰을 찾음', got.kept ? '찾음' : '없음'); put('화면이 보내는 요청에서 찾음', got.sent ? '찾음' : '없음');
  put('찾은 것으로 다른 컴퓨터에서 API', await elsewhere(got.kept ?? got.sent));
  put('그 화면 안에서 API 부르기', await t.evaluate(async ([api, spa]) => { if (spa) { await window.reload(); return document.querySelector('#bike').textContent === 'B17' ? 200 : 0; } return (await fetch('/bff/rentals/R1')).status; }, [API, path.includes('spa')]));
  logins = 0; await t.reload(); await t.waitForLoadState('networkidle'); const seen = await bike(t); put('새로고침', seen === 'B17' ? logins ? '다시 받음' : '그대로' : seen);
  const n = await c.newPage(); let more = 0; n.on('request', r => { if (r.url().includes('/oauth2/authorize?')) more++; }); await n.goto(WEB + path); await n.waitForLoadState('networkidle'); put('새 탭', await bike(n) === 'B17' ? more ? '다시 받음' : '그대로' : '?');
  await c.close();
}
const W = [34, 12, 12, 12, 10]; row(W, '나쁜 스크립트가 돌면', ...HOMES.map(h => h[0])); for (const k of Object.keys(T).slice(0, 4)) row(W, k, ...T[k]);
console.log(''); row(W, '이용자가 겪는 일', ...HOMES.map(h => h[0])); for (const k of Object.keys(T).slice(4)) row(W, k, ...T[k]);

// 다른 사이트의 폼이 BFF에 요청을 보내요
const S = await serve((q, r) => { r.writeHead(200, { 'Content-Type': 'text/html' }); r.end(`<form method=post action="${WEB}/bff/rentals/R1/return-requests"><button>x</button></form>`); });
const c = await fresh(b), t = await c.newPage(); await login(t, '/app'); const V = [44, 6];
const post = h => t.evaluate(async on => (await fetch('/bff/rentals/R1/return-requests', { method: 'POST', headers: on ? { 'X-XSRF-TOKEN': document.cookie.match(/XSRF-TOKEN=([^;]+)/)?.[1] ?? '' } : {} })).status, h);
console.log(''); row(V, 'BFF에 반납 요청 보내기', '답'); row(V, '우리 화면, CSRF 머리글 있음', await post(true)); row(V, '우리 화면, 머리글을 빠뜨림', await post(false));
const e = await c.newPage(); await e.goto(`https://news.other.test:${S}/`); const [r] = await Promise.all([e.waitForResponse(r => r.url().includes('return-requests')), e.click('button')]); row(V, '다른 사이트의 폼', r.status());
await done();
