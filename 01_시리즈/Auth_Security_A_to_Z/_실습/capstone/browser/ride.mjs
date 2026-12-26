// 진짜 브라우저로 로그인하고, 단추를 눌러 반납하고, 새로 고쳐 봐요.
// 인증서는 방금 만든 인증 기관만 믿게 하고 검사해요. certutil이 없으면 검사를 끄고 그렇다고 적어요.
import { execFileSync } from 'node:child_process';
import { createRequire } from 'node:module';
import { mkdirSync } from 'node:fs';
const need = createRequire(import.meta.url), env = process.env, DIR = env.RIDE_DIR;
const playwright = ['playwright', env.PLAYWRIGHT, '/opt/node22/lib/node_modules/playwright'].reduce((got, p) => { if (got || !p) return got; try { return need(p); } catch { return null; } }, null);
if (!playwright) throw new Error('Playwright가 없어요. npm install playwright 뒤에 PLAYWRIGHT에 경로를 적어 주세요');
const wide = s => [...s].reduce((n, c) => n + (c.codePointAt(0) >= 0x1100 ? 2 : 1), 0);
let failed = 0;
const check = (name, wanted, seen) => { const ok = String(wanted) === String(seen); if (!ok) failed++; console.log(name + ' '.repeat(Math.max(1, 46 - wide(name))) + seen + (ok ? '' : `   <- 바란 것: ${wanted}`)); };

let trusted = true;
try {
  const db = `${DIR}/home/.pki/nssdb`; mkdirSync(db, { recursive: true });
  execFileSync('certutil', ['-d', `sql:${db}`, '-N', '--empty-password'], { stdio: 'ignore' });
  execFileSync('certutil', ['-d', `sql:${db}`, '-A', '-t', 'C,,', '-n', 'lab', '-i', `${DIR}/ca.crt`], { stdio: 'ignore' });
} catch { trusted = false; }
const own = Object.fromEntries(Object.entries(env).filter(([k]) => !/proxy/i.test(k)));
const browser = await playwright.chromium.launch({ env: { ...own, HOME: `${DIR}/home` }, args: ['--host-resolver-rules=MAP * 127.0.0.1'] });
const page = await (await browser.newContext({ ignoreHTTPSErrors: !trusted })).newPage();
const calls = [], blocked = [];
page.on('request', q => calls.push(q));
page.on('console', m => { if (/Content Security Policy/.test(m.text())) blocked.push(m.text()); });

// #region ride
await page.goto(env.RIDE_WEBURL + '/');
check('로그인하기 전의 화면', '로그인하지 않았어요', await page.innerText('#who'));
await page.click('#login');
await page.waitForURL(u => u.pathname === '/login');
check('비밀번호를 넣는 곳', 'auth.example.test', new URL(page.url()).hostname);
await page.fill('#username', 'u1');
await page.fill('#password', env.RIDE_LABPASSWORD);
await page.click('button');
await page.waitForFunction(() => document.querySelector('#who')?.textContent === 'u1');
check('돌아온 곳', 'web.example.test /', new URL(page.url()).hostname + ' '
  + new URL(page.url()).pathname);
await page.waitForSelector('#list li');
check('내 대여', 'B1 ACTIVE 반납', await page.innerText('#list'));
await page.click('#list button');
await page.waitForFunction(() => document.querySelector('#said').textContent);
check('단추를 누른 뒤', '반납을 받았어요', await page.innerText('#said'));
await page.waitForTimeout(600);
await page.reload();
await page.waitForFunction(() => document.querySelector('#list li'));
check('새로 고친 화면', 'B1 CLOSED', (await page.innerText('#list')).trim());
// #endregion
// #region seen
const js = await page.evaluate(() => document.cookie + JSON.stringify(localStorage)
  + JSON.stringify(sessionStorage));
check('스크립트가 읽을 수 있는 쿠키', 'XSRF-TOKEN', js.split('=')[0]);
const hosts = new Set(calls.map(q => new URL(q.url()).hostname.split('.')[0]));
check('브라우저가 부른 곳', 'web,auth', [...hosts].join());
let bearer = 0;
for (const q of calls) if ((await q.allHeaders()).authorization) bearer++;
check('Authorization 머리글을 보낸 요청', 0, bearer);
const cookies = await page.context().cookies();
check('HttpOnly 세션 쿠키', '__Host-auth,__Host-web',
  cookies.filter(c => c.httpOnly).map(c => c.name).sort().join());
// #endregion
// #region bye
await page.click('#bye');
await page.waitForFunction(() => document.querySelector('#who')?.textContent === '로그인하지 않았어요');
await page.click('#login');
await page.waitForURL(u => u.pathname === '/login');
check('로그아웃하고 다시 로그인을 누르면', '비밀번호를 물음', await page.isVisible('#password') ? '비밀번호를 물음' : '그냥 들어감');
// #endregion
check('인증서를 진짜로 검사했나', true, trusted);
await browser.close();
console.log(failed ? `\n바란 것과 다른 것 ${failed}개` : '\n바란 것과 모두 같아요');
process.exit(failed ? 1 : 0);
