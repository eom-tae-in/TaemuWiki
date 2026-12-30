// 정비소 앱에서 자전거를 불러와 봐요. 화면이 옮겨 간 곳을 차례로 적어요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(); const p = await c.newPage();
const short = u => { const x = new URL(u); return x.host + x.pathname; };
p.on('response', r => { if (r.request().isNavigationRequest()) {
  say('  ' + r.request().method(), 8, short(r.url()), 44, r.status());
  const to = r.headers().location; if (to && to.includes('?')) for (const [k, v] of new URL(to, r.url()).searchParams) say('', 10, k, 24, v.length > 44 ? v.slice(0, 20) + '…' : v); } });
const step = t => console.log(t);
step('정비소: 자전거 불러오기를 눌러요'); await p.goto('https://www.example.net/'); await p.click('a'); await p.waitForLoadState();
step('토큰 서버: 비밀번호를 넣어요'); await p.fill('[name=username]', 'mina'); await p.fill('[name=password]', 'mina-pw'); await p.click('button'); await p.waitForLoadState();
step('토큰 서버: 허락해요 (' + (await p.locator('input[type=checkbox]').evaluateAll(a => a.map(x => x.value))).join(', ') + ')');
await p.screenshot({ path: '/tmp/consent.png' });
await p.check('input[name=scope]'); await p.click('#submit-consent'); await p.waitForURL('**/bikes*'); await p.waitForLoadState();
step('정비소의 화면: ' + await p.innerText('body'));
await end();
