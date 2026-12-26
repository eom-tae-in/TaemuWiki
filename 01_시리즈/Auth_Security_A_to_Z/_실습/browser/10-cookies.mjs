// 쿠키 여덟 개를 굽고, 여덟 가지 상황에서 브라우저가 어느 것을 보내는지 적어요. 값은 뜻 없는 글자예요.
import { serve, chromium, fresh, row, done } from './kit.mjs';

// #region cookies
const COOKIES = [
  'plain=1',                                        // 아무 속성도 없음
  'domain=1; Domain=example.test',
  'path=1; Path=/api',
  'secure=1; Secure',
  'lax=1; SameSite=Lax',
  'strict=1; SameSite=Strict',
  'none=1; SameSite=None; Secure',
  '__Host-id=1; Path=/; Secure; HttpOnly',
];
// #endregion
let last = '';
const page = (req, res) => {
  const u = new URL(req.url, 'https://x'); const cors = req.headers.origin ? { 'Access-Control-Allow-Origin': req.headers.origin, 'Access-Control-Allow-Credentials': 'true' } : {};
  if (u.pathname === '/set') res.setHeader('Set-Cookie', u.searchParams.has('one') ? [u.searchParams.get('one')] : COOKIES);
  if (!['/favicon.ico', '/set', '/start'].includes(u.pathname)) last = req.headers.cookie ?? '';
  res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8', ...cors }); res.end('<body>ok');
};
const P = await serve(page), P2 = await serve(page), H = await serve(page, true);
const HOME = `https://rent.example.test:${P}`, EVIL = `https://evil.other.test:${P}`;
const b = await chromium(), c = await fresh(b), t = await c.newPage();
await t.goto(`${HOME}/set`);
const sent = async f => { last = null; await f(); for (let i = 0; i < 40 && last === null; i++) await t.waitForTimeout(50); return new Set((last ?? '').split('; ').map(x => x.split('=')[0])); };
const form = (m, to) => Promise.all([t.waitForURL(u => u.pathname === '/x'),   // 화면이 다 바뀐 뒤에 다음 일을 해요
  t.evaluate(([m, to]) => { const f = document.createElement('form'); f.method = m; f.action = to; document.body.append(f); f.submit(); }, [m, to])]);
const seen = {
  '같은곳': await sent(() => t.goto(`${HOME}/x`)),
  '/api/x': await sent(() => t.goto(`${HOME}/api/x`)),
  '포트만': await sent(() => t.goto(`https://rent.example.test:${P2}/x`)),
  '하위이름': await sent(() => t.goto(`https://blog.example.test:${P}/x`)),
  'http로': await sent(() => t.goto(`http://rent.example.test:${H}/x`)),
};
await t.goto(`${EVIL}/start`); seen['남링크'] = await sent(() => form('GET', `${HOME}/x`));
await t.goto(`${EVIL}/start`); seen['남폼'] = await sent(() => form('POST', `${HOME}/x`));
await t.goto(`${EVIL}/start`); seen['fetch'] = await sent(() => t.evaluate(u => fetch(u, { credentials: 'include' }).then(() => 0), `${HOME}/x`));
const names = COOKIES.map(x => x.split('=')[0]), W = [10, 10, 9, 10, 10, 8, 10, 8];
row(W, '쿠키', ...Object.keys(seen)); for (const n of names) row(W, n, ...Object.values(seen).map(s => s.has(n) ? '보냄' : '-'));

console.log(''); await t.goto(`${HOME}/start`);
const readable = await t.evaluate(() => document.cookie);
console.log('이 페이지의 스크립트가 못 읽는 쿠키:', names.filter(n => !readable.includes(n + '=')).map(n => n === 'path' ? 'path(길이 달라서)' : `${n}(HttpOnly)`).join(', '));
console.log('');
const kept = async (host, line) => { const d = await fresh(b), q = await d.newPage(); await q.goto(`https://${host}:${P}/set?one=${encodeURIComponent(line)}`); const all = await d.cookies(); await d.close(); return all.length ? `저장됨 → ${all[0].domain}` : '브라우저가 버림'; };
const V = [6, 50];
row(V, '쪽', '구우려는 쿠키', '결과');
for (const [h, l] of [['blog', 'id=2; Domain=example.test'], ['blog', '__Host-id=2; Domain=example.test; Path=/; Secure'], ['rent', 'id=2; SameSite=None'], ['rent', 'id=2; Domain=other.test']]) row(V, h, l, await kept(`${h}.example.test`, l));
await done();
