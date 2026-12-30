// 비밀번호로 들어와 패스키를 등록하고, 새 창에서 패스키로만 들어와요. 지문 대신 크롬의 가상 인증 장치를 써요
import { start, say } from '/lab/see.mjs';
const BANK = 'https://www.example.com', JSONIFY = x => JSON.stringify(x);
const { b, c, end } = await start(); const p = await c.newPage();
const device = await c.newCDPSession(p); await device.send('WebAuthn.enable');
const { authenticatorId } = await device.send('WebAuthn.addVirtualAuthenticator', { options: { protocol: 'ctap2', transport: 'internal',
  hasResidentKey: true, hasUserVerification: true, isUserVerified: true, automaticPresenceSimulation: true } });
const sent = {}; p.on('request', r => { if (r.method() === 'POST') sent[new URL(r.url()).pathname] = r.postData(); });
const at = async (what, path) => { const r = await p.goto(BANK + path); say(what, 26, r.status(), 6, new URL(p.url()).pathname, 20, p.url().includes('login') ? '' : (await p.innerText('body')).slice(0, 120)); };

await p.goto(BANK + '/me'); await p.fill('[name=username]', 'mina'); await p.fill('[name=password]', 'mina-pw'); await p.click('button[type=submit]'); await p.waitForURL('**/me*');
await at('비밀번호로 들어옴', '/me'); await at('  이체 화면', '/transfer');
await p.goto(BANK + '/webauthn/register'); await p.fill('#label', '내 노트북'); await p.click('#register'); await p.waitForURL('**success*'); say('패스키를 등록함');
if (process.argv[2] === 'stored') { const r = await p.goto(BANK + '/stored'); console.log('서버에 있는 것: ' + JSONIFY(await r.json())); await end(); process.exit(); }

await c.clearCookies(); await p.goto(BANK + '/login'); const t = Date.now();
await p.click('#passkey-signin'); await p.waitForURL(u => !u.pathname.includes('login')); say('새로 와서 패스키만', 26, `${Date.now() - t}ms`);
await at('패스키로 들어옴', '/me'); await at('  이체 화면', '/transfer');
const answer = JSON.parse(sent['/login/webauthn']); console.log('서명한 내용: ' + Buffer.from(answer.response.clientDataJSON, 'base64url'));

await c.clearCookies(); await p.goto(BANK + '/login');                       // 엿본 답을 그대로 다시 보내요
const again = await p.evaluate(async ({ body }) => { const csrf = document.documentElement.innerHTML.match(/"X-CSRF-TOKEN" ?: ?"([^"]+)/)?.[1];
  await fetch('/webauthn/authenticate/options', { method: 'POST', headers: { 'X-CSRF-TOKEN': csrf } });
  const r = await fetch('/login/webauthn', { method: 'POST', headers: { 'Content-Type': 'application/json', 'X-CSRF-TOKEN': csrf }, body }); return r.status; }, { body: sent['/login/webauthn'] });
say('엿본 답을 다시 보냄', 26, again);

await p.goto('https://www.example.net/');                                   // 이름이 다른 화면에서 같은 패스키를 불러요
say('다른 사이트에서', 26, await p.evaluate(async () => { try { await navigator.credentials.get({ publicKey: { rpId: 'example.com', challenge: new Uint8Array(32) } }); return '서명함'; } catch (e) { return e.name + ': ' + e.message; } }));
say('자기 이름으로 부르면', 26, await p.evaluate(async () => { try { await navigator.credentials.get({ publicKey: { rpId: 'example.net', challenge: new Uint8Array(32), timeout: 3000 } }); return '서명함'; } catch (e) { return e.name; } }));
await end();
