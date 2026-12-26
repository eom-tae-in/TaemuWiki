// 패스키를 진짜 브라우저의 가상 인증기로 등록하고 로그인해요. 그다음 가짜 사이트에서 같은 패스키를 써 봐요.
import { createServer } from 'node:net';
import { randomUUID } from 'node:crypto';
import { app, serve, chromium, fresh, row, done } from './kit.mjs';
const free = await new Promise(r => { const s = createServer().listen(0, '127.0.0.1', () => { const p = s.address().port; s.close(() => r(p)); }); });
const HOME = `https://rent.example.test:${free}`, password = randomUUID();
await app('ch14.Passkey', 'https=rent.example.test', `server.port=${free}`, `lab.origin=${HOME}`, `lab.password=${password}`);
const F = await serve((q, r) => { r.writeHead(200, { 'Content-Type': 'text/html' }); r.end('<body>fake'); });

const b = await chromium(), c = await fresh(b), t = await c.newPage(), cdp = await c.newCDPSession(t);
await cdp.send('WebAuthn.enable');
const { authenticatorId: id } = await cdp.send('WebAuthn.addVirtualAuthenticator', { options: { protocol: 'ctap2', transport: 'internal', hasResidentKey: true, hasUserVerification: true, isUserVerified: true, automaticPresenceSimulation: true } });
const me = async () => { await t.goto(`${HOME}/me`); return t.url().includes('/login') ? '로그인 안 됨' : await t.innerText('body'); };
const passkey = async () => { await t.goto(`${HOME}/login`); await t.click('#passkey-signin'); await t.waitForURL(u => !u.pathname.includes('/login') || u.search.includes('error'), { timeout: 5000 }).catch(() => { }); return me(); };
const W = [40, 40];
row(W, '한 일', '서버가 아는 것');
await t.goto(`${HOME}/login`); await t.fill('#username', 'u1'); await t.fill('#password', password); await t.click('button[type=submit]:not(#passkey-signin)'); await t.waitForURL(u => !u.pathname.includes('/login'));
row(W, '비밀번호로 로그인', await me());
await t.goto(`${HOME}/webauthn/register`); await t.fill('#label', 'my-phone'); await t.click('#register'); await t.waitForURL('**/webauthn/register?success', { timeout: 5000 }).catch(() => { }); await t.waitForTimeout(300);
const kept = (await cdp.send('WebAuthn.getCredentials', { authenticatorId: id })).credentials; row(W, '패스키를 등록', `${kept.length}개, 이름 ${kept[0]?.rpId}`);
await c.clearCookies(); row(W, '쿠키를 지움', await me());
row(W, '패스키로 로그인(지문 확인됨)', await passkey());
await c.clearCookies(); await cdp.send('WebAuthn.setUserVerified', { authenticatorId: id, isUserVerified: false }); row(W, '지문 확인 없이 기기만 누름', await passkey()); await cdp.send('WebAuthn.setUserVerified', { authenticatorId: id, isUserVerified: true });

console.log(''); row(W, '가짜 사이트가 브라우저에 시킨 일', '브라우저의 답');
const ask = async (host, rpId) => { await t.goto(`https://${host}:${F}/`); return t.evaluate(async rpId => { try { await navigator.credentials.get({ publicKey: { challenge: crypto.getRandomValues(new Uint8Array(32)), timeout: 1500, ...(rpId ? { rpId } : {}) } }); return '서명을 내줌'; } catch (e) { return e.name === 'SecurityError' ? '거절: 이 주소는 그 이름을 못 써요' : `거절: 이 이름의 패스키가 없어요`; } }, rpId); };
row(W, 'rent-example.other.test: 진짜 이름으로', await ask('rent-example.other.test', 'rent.example.test'));
row(W, 'rent-example.other.test: 자기 이름으로', await ask('rent-example.other.test'));
row(W, 'blog.example.test: 진짜 이름으로', await ask('blog.example.test', 'rent.example.test'));
row(W, 'rent.example.test(진짜 이름의 페이지)', await ask('rent.example.test'));
await done();
