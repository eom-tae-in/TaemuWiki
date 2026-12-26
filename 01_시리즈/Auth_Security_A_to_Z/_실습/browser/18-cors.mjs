// 여러 출처의 페이지가 u1의 쿠키로 API를 불러요. 읽었는지, 서버가 일을 했는지, 미리 물었는지(OPTIONS)를 따로 적어요.
import { randomUUID } from 'node:crypto';
import { app, serve, chromium, fresh, row, done } from './kit.mjs';
const page = (q, r) => { r.writeHead(200, { 'Content-Type': 'text/html' }); r.end('<body>page'); };
const S = await serve(page), password = randomUUID(), WEB = `https://web.example.test:${S}`, EVIL = `https://evil.other.test:${S}`;
const P = await app('ch18.Cors', 'https=rent.example.test', `lab.password=${password}`, `lab.web=${WEB}`, 'server.servlet.session.cookie.same-site=none', 'server.servlet.session.cookie.secure=true');
const q = async () => { await look.goto(`${API}/ran`); return +(await look.innerText('body')); };
const API = `https://rent.example.test:${P}`, b = await chromium(), c = await fresh(b), t = await c.newPage(), look = await c.newPage(), cdp = await c.newCDPSession(t);
await t.goto(`${API}/login`); await t.fill('#username', 'u1'); await t.fill('#password', password); await t.click('button'); await t.waitForURL(u => !u.pathname.includes('/login'));
await cdp.send('Network.enable'); let asked = 0, askedStatus = 0; const pre = new Set();
cdp.on('Network.requestWillBeSent', e => { if (e.request.method === 'OPTIONS') { asked++; pre.add(e.requestId); } }); cdp.on('Network.responseReceived', e => { if (pre.has(e.requestId)) askedStatus = e.response.status; });

// #region call
/** 페이지 안에서 부르는 코드. 쿠키를 함께 보내 달라고 해요. */
const call = async ([url, method, type, token]) => {
  const headers = {};
  if (type) headers['Content-Type'] = type;
  if (token) headers.Authorization = 'Bearer x';
  const body = method === 'GET' ? undefined : '{}';
  try {
    const how = { method, headers, body, credentials: 'include' };
    return '읽음: ' + await (await fetch(url, how)).text();
  } catch { return '못 읽음'; }
};
// #endregion
const W = [20, 17, 15, 12];
row(W, '설정과 부른 출처', '보낸 요청', '미리 묻기', '서버가 일함', '페이지가 받은 것');
const run = async (name, from, path, method, type, token, what) => {
  await t.goto(from + '/'); await q(); asked = 0; askedStatus = 0; pre.clear(); const got = await t.evaluate(call, [API + path, method, type, token]);
  await t.waitForTimeout(50); const n = await q(); row(W, name, what, asked ? `함(${askedStatus || "허락 없음"})` : '안 함', n ? '예' : '아니요', got);
};
for (const [dir, label] of [['/none', '설정 없음'], ['/list', '이름을 적음'], ['/all', '모두 되비춤']]) {
  if (dir === '/list') await run(label + ', web', WEB, '/list/me', 'GET', '', false, 'GET');
  if (dir === '/list') await run(label + ', web', WEB, '/list/me', 'POST', 'application/json', false, 'POST JSON');
  await run(label + ', evil', EVIL, dir + '/me', 'GET', '', false, 'GET');
  await run(label + ', evil', EVIL, dir + '/me', 'POST', 'text/plain', false, 'POST text/plain');
  if (dir !== '/all') await run(label + ', evil', EVIL, dir + '/me', 'POST', 'application/json', false, 'POST JSON');
}
await done();
