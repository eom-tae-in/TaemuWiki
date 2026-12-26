// 이동과 뒤로 가기와 Referer에 무엇이 남는지 진짜 브라우저로 봐요. 표식은 뜻 없는 글자예요.
import { app, serve, chromium, fresh, row, done } from './kit.mjs';
const R = await app('ch11.Redirects', 'https=rent.example.test');
let from = null, open = true;
const page = (req, res) => {
  const u = new URL(req.url, 'https://x'), html = { 'Content-Type': 'text/html; charset=utf-8' };
  if (u.pathname === '/landed') from = req.headers.referer ?? '(없음)';
  if (u.pathname === '/reset') { const p = u.searchParams.get('policy'); res.writeHead(200, { ...html, ...(p ? { 'Referrer-Policy': p } : {}) }); return res.end(`<a id=out href="https://ad.other.test:${S}/landed">x</a><a id=in href="/landed">y</a>`); }
  if (u.pathname.startsWith('/me/')) { if (!open) { res.writeHead(200, { ...html, 'Cache-Control': 'no-store' }); return res.end('로그인해 주세요'); } res.writeHead(200, { ...html, ...(u.pathname === '/me/stored' ? {} : { 'Cache-Control': 'no-cache, no-store, max-age=0, must-revalidate' }) }); return res.end('u1의 대여 기록'); }
  if (u.pathname === '/logout') open = false;
  res.writeHead(200, html); res.end('ok');
};
const S = await serve(page), H = await serve(page, true);      // 인증서 경고를 넘긴 https는 캐시에 안 남아서, 뒤로 가기는 http로 봐요
const b = await chromium(), t = await (await fresh(b)).newPage();

const W = [32, 26];
row(W, '주소에 적힌 next', '"/"로 시작하는지 봄', '이름만 받음');
for (const next of ['/my/rentals', 'rentals', 'https://evil.other.test/', '//evil.other.test/', '/\\evil.other.test/', '/\t/evil.other.test/']) {
  const at = async kind => {
    const q = await t.context().newPage(), real = next.replace('test/', `test:${S}/`);        // 시험 서버의 포트를 붙여요
    await q.goto(`https://rent.example.test:${R}/${kind}/done?next=${encodeURIComponent(real)}`); const u = new URL(q.url()); await q.close();
    return u.hostname === 'rent.example.test' ? u.pathname : `✕ ${u.hostname}`;
  };
  row(W, next.replace('\t', '(탭)'), await at('wrong'), await at('right'));
}
console.log('');
row([20, 26], 'Referrer-Policy', '다른 site가 받은 것', '같은 주소가 받은 것');
for (const p of ['', 'unsafe-url', 'no-referrer']) {
  const go = async id => { await t.goto(`https://rent.example.test:${S}/reset?token=RESET-CANARY&policy=${p}`); await t.click(id); await t.waitForURL('**/landed'); return from.includes('CANARY') ? '토큰까지 통째로' : from.startsWith('http') ? '서버 이름만' : from; };
  row([20, 26], p || '(안 적음)', await go('#out'), await go('#in'));
}
console.log('');
row([32], '로그아웃 뒤 "뒤로 가기"', '화면에 보인 것');
for (const [k, name] of [['stored', 'Cache-Control 없음'], ['fresh', '스프링의 처음 값(no-store)']]) { open = true; await t.goto(`http://rent.example.test:${H}/me/${k}`); await t.goto(`http://rent.example.test:${H}/logout`); await t.goBack(); row([32], name, await t.evaluate(() => document.body.innerText)); }
await done();
