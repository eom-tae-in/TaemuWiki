// 진짜 브라우저로 로그인부터 화면의 자전거 번호까지 봐요. 결함은 ch43.WhatMocksSkip과 같아요.
import { randomUUID } from 'node:crypto';
import { app, serve, chromium, fresh, row, done } from './kit.mjs';
// #region page
/** 웹 화면이 하는 일. 코드가 없으면 로그인하러 가고, 있으면 대여를 불러요. */
const script = AUTH => `
const b64 = b => btoa(String.fromCharCode(...new Uint8Array(b)))
  .replace(/\\+/g, '-').replace(/\\//g, '_').replace(/=/g, '');
const back = location.origin + '/cb', q = new URLSearchParams(location.search);
if (!q.has('code')) {
  const verifier = b64(crypto.getRandomValues(new Uint8Array(32)));
  const state = b64(crypto.getRandomValues(new Uint8Array(16)));
  sessionStorage.verifier = verifier; sessionStorage.state = state;
  const bytes = new TextEncoder().encode(verifier);
  const hash = await crypto.subtle.digest('SHA-256', bytes);
  location = '${AUTH}/oauth2/authorize?' + new URLSearchParams({
    response_type: 'code', client_id: 'ride-mobile', redirect_uri: back,
    scope: 'openid rental.read', state,
    code_challenge: b64(hash), code_challenge_method: 'S256' });
} else if (q.get('state') === sessionStorage.state) {
  const body = new URLSearchParams({ grant_type: 'authorization_code',
    code: q.get('code'), redirect_uri: back, client_id: 'ride-mobile',
    code_verifier: sessionStorage.verifier });
  const got = await fetch('${AUTH}/oauth2/token', { method: 'POST', body });
  const token = (await got.json()).access_token;
  const headers = { Authorization: 'Bearer ' + token };
  const r = await fetch('${AUTH}/api/rentals/R1', { headers });
  const bike = r.ok ? await r.text() : 'error ' + r.status;
  document.querySelector('#bike').textContent = bike;
}`;
// #endregion
const DEFECTS = [['', '결함 없음'], ['owner', '소유자 확인이 빠짐'], ['scope', '범위 규칙이 빠짐'], ['key', '서명을 안 봄'], ['aud', '대상을 안 봄'], ['issue', '인가 서버가 대상을 안 적음'], ['cors', '웹 화면의 출처를 안 적음']];
let AUTH = ''; const S = await serve((q, r) => { r.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' }); r.end(`<p id=bike>-</p><script type=module>try { ${script(AUTH)} } catch (e) { document.querySelector('#bike').textContent = '못 읽음'; }</script>`); });
const WEB = `https://web.example.test:${S}`, b = await chromium(), W = [30, 20, 12];
row(W, '심은 결함', '화면에 보인 것', '실브라우저');
for (const [defect, name] of DEFECTS) {
  const password = randomUUID(), P = await app('ch43.WhatMocksSkip$App', 'https=auth.example.test', `lab.defect=${defect}`, `lab.web=${WEB}`, `lab.password=${password}`); AUTH = `https://auth.example.test:${P}`;
  const c = await fresh(b), t = await c.newPage(); await t.goto(WEB + '/'); await t.waitForURL(u => u.pathname.includes('/login')); await t.fill('#username', 'u1'); await t.fill('#password', password); await t.click('button');
  await t.waitForURL(u => u.pathname === '/cb'); await t.waitForFunction(() => document.querySelector('#bike').textContent !== '-', null, { timeout: 8000 }); const seen = await t.innerText('#bike'); await c.close();
  row(W, name, seen, defect ? seen === 'B17' ? '모름' : '알아챔' : seen === 'B17' ? '통과' : '실패');
}
await done();
