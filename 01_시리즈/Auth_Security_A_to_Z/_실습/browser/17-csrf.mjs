// u1이 로그인해 둔 채로 남의 페이지를 열어요. 그 페이지가 몰래 "알림 메일 바꾸기"를 시켜요. 메일 주소는 모두 지어낸 것이에요.
import { randomUUID } from 'node:crypto';
import { app, serve, chromium, fresh, row, done } from './kit.mjs';
const password = randomUUID();
const go = same => app('ch17.Csrf', 'https=rent.example.test', `lab.password=${password}`, `server.servlet.session.cookie.same-site=${same}`, 'server.servlet.session.cookie.secure=true');
const [N, L] = await Promise.all([go('none'), go('lax')]);
const E = await serve((q, r) => { r.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' }); r.end('<meta charset=utf-8><body>고양이 사진'); });
const b = await chromium();

// #region evil
/** 남의 페이지가 하는 일. 화면에는 고양이 사진만 보여요. */
const evilForm = to => {
  const f = document.createElement('form');
  f.method = 'POST'; f.action = to;                  // 주소만 알면 돼요
  f.innerHTML = '<input name="to" value="thief@evil.test">';
  document.body.append(f); f.submit();
};
// #endregion
const attack = async (port, from, path, how) => {
  const c = await fresh(b), t = await c.newPage(), HOME = `https://rent.example.test:${port}`;
  await t.goto(`${HOME}/login`); await t.fill('#username', 'u1'); await t.fill('#password', password); await t.click('button'); await t.waitForURL(u => !u.pathname.includes('/login'));
  if ((await t.goto(`${HOME}/seed`)).status() !== 200) throw new Error('준비가 안 됐어요');
  await t.goto(`https://${from}:${E}/`);
  let status = 0; t.on('response', r => { if (r.url().includes(path)) status = r.status(); });
  if (how === 'form') await t.evaluate(evilForm, HOME + path);
  else if (how === 'link') await t.evaluate(to => { location.href = to; }, `${HOME}${path}?to=thief@evil.test`);
  for (let i = 0; i < 60 && !status; i++) await t.waitForTimeout(50);
  const mine = await c.newPage(); await mine.goto(`${HOME}/mail`);   // u1이 새 탭에서 확인해요. 앞의 탭은 아직 옮겨 가는 중일 수 있어요
  const now = await mine.innerText('body'); await c.close();
  return { status, now: now.includes('thief') ? '도둑의 메일로 바뀜' : '그대로' };
};
const EVIL = 'evil.other.test', BLOG = 'blog.example.test', W = [46, 22, 6];
row(W, '문과 세션 쿠키', '알림 메일', '답');
for (const [name, port, from, path, how] of [
  ['CSRF 확인을 끔, SameSite=None', N, EVIL, '/open/mail', 'form'],
  ['CSRF 확인을 끔, SameSite=Lax', L, EVIL, '/open/mail', 'form'],
  ['같은 것을 blog.example.test에서', L, BLOG, '/open/mail', 'form'],
  ['CSRF 확인을 켬, SameSite=None', N, EVIL, '/safe/mail', 'form'],
  ['CSRF 확인을 켬, blog.example.test에서', L, BLOG, '/safe/mail', 'form'],
  ['Sec-Fetch-Site를 봄, blog.example.test에서', L, BLOG, '/fetch/mail', 'form'],
  ['CSRF 확인을 켰지만 GET으로 바꾸는 주소', L, EVIL, '/safe/mail-by-link', 'link'],
  ['JWT를 쿠키에 담고 확인을 끔', N, EVIL, '/jwt/mail', 'form'],
  ['JWT를 머리글로 받는 문(세션 설정은 안 적음)', N, EVIL, '/bearer/mail', 'form'],
  ['JWT를 머리글로 받는 문, STATELESS', N, EVIL, '/stateless/mail', 'form'],
]) { const r = await attack(port, from, path, how); row(W, name, r.now, r.status); }
await done();
