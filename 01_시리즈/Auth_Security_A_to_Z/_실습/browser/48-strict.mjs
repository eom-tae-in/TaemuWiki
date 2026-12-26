// 인가 서버가 우리와 같은 사이트인지에 따라, 세션 쿠키의 SameSite가 로그인을 막는지 봐요.
import { app, chromium, fresh, row, done } from './kit.mjs';
const b = await chromium(), W = [30, 12, 14];
const go = async (auth, site) => {
  const password = 'lab-' + crypto.randomUUID(), P = await app('ch48.Bff$App', 'https=web.example.test', `lab.auth=${auth}`, `lab.password=${password}`, `server.servlet.session.cookie.same-site=${site}`);
  const c = await fresh(b), t = await c.newPage(); t.setDefaultTimeout(8000); await t.goto(`https://web.example.test:${P}/ssr`); await t.fill('#username', 'u1'); await t.fill('#password', password); await t.click('button'); await t.waitForURL(u => u.hostname === 'web.example.test' && !u.search.includes('code=')); await t.waitForLoadState();
  return (await t.locator('#bike').count()) ? '들어감' : t.url().includes('error') ? '로그인 실패' : '?';
};
const cases = [['같은 사이트 auth.example.test', 'auth.example.test', 'strict'], ['다른 사이트 login.other.test', 'login.other.test', 'strict'], ['다른 사이트 login.other.test', 'login.other.test', 'lax']];
const got = await Promise.all(cases.map(([, a, s]) => go(a, s)));
row(W, '인가 서버의 자리', '세션 쿠키', '로그인'); cases.forEach(([n, , s], i) => row(W, n, s === 'strict' ? 'Strict' : 'Lax', got[i]));
await done();
