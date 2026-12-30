// 어긋난 요청을 토큰 서버와 정비소가 어떻게 막는지 봐요. 여기서는 우리가 정비소 앱이 되어 직접 물어요
import { start, say } from '/lab/see.mjs'; import { createHash, randomBytes } from 'crypto';
import tls from 'tls'; import { readFileSync } from 'fs';
tls.setDefaultCACertificates([...tls.getCACertificates(), readFileSync('/certs/root.crt', 'utf8')]);   // 연습용 인증 기관을 믿어요
const AUTH = 'https://auth.example.com', BACK = 'https://www.example.net/authorized';
const b64 = x => Buffer.from(x).toString('base64url');
const { c, end } = await start(); const p = await c.newPage();
await p.route(BACK + '*', r => r.fulfill({ body: 'stop' }));            // 코드를 정비소 대신 우리가 받아요

async function code(verifier, back = BACK) {                             // 허락까지 마치고 코드를 받아 와요
  const q = new URLSearchParams({ response_type: 'code', client_id: 'fix', scope: 'bikes.read', state: 'abc', redirect_uri: back });
  if (verifier) { q.set('code_challenge', b64(createHash('sha256').update(verifier).digest())); q.set('code_challenge_method', 'S256'); }
  const res = await p.goto(AUTH + '/oauth2/authorize?' + q);
  if (await p.locator('[name=username]').count()) { await p.fill('[name=username]', 'mina'); await p.fill('[name=password]', 'mina-pw'); await p.click('button'); await p.waitForLoadState(); }
  if (await p.locator('#submit-consent').count()) { await p.check('input[name=scope]'); await p.click('#submit-consent'); await p.waitForURL(BACK + '*'); }
  return { status: res.status(), at: new URL(p.url()), code: new URL(p.url()).searchParams.get('code'), error: new URL(p.url()).searchParams.get('error') };
}
async function swap(code, verifier, secret = 'fix-secret') {             // 코드를 토큰으로 바꿔요
  const r = await fetch(AUTH + '/oauth2/token', { method: 'POST', headers: { Authorization: 'Basic ' + Buffer.from('fix:' + secret).toString('base64') },
    body: new URLSearchParams({ grant_type: 'authorization_code', code, redirect_uri: BACK, ...(verifier && { code_verifier: verifier }) }) });
  const t = await r.json(); return `${r.status} ${t.error ?? 'scope ' + t.scope + ', ' + t.expires_in + '초'}`;
}
const v = b64(randomBytes(32));
const one = await code(v);  say('훔친 코드, 확인 값이 없음', 34, await swap(one.code, null));
const two = await code(v);  say('훔친 코드, 확인 값이 다름', 34, await swap(two.code, b64(randomBytes(32))));
const ok  = await code(v);  say('코드와 확인 값이 맞음', 34, await swap(ok.code, v)); say('같은 코드를 한 번 더', 34, await swap(ok.code, v));
const no  = await code(null); say('PKCE 없이 시작', 34, no.error);
const bad = await code(v, 'https://www.example.net.evil.example/authorized'); say('등록 안 한 돌아올 주소', 34, `${bad.status}, 화면이 ${bad.at.host}에 머묾`);
await p.unroute(BACK + '*');
const f = await p.goto(BACK + '?code=stolen&state=made-up'); say('우리가 시작 안 한 답(state)', 34, `${f.status()}, ${p.url()}`);
await end();
