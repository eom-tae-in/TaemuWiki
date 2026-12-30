// see try.mjs cdn          두 화면이 CDN을 지나 같은 API를 차례로 불러요
// see try.mjs why          고장마다 크롬의 콘솔에 적히는 까닭을 보여 줘요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage(); let why = [];
p.on('console', m => why.push(m.text())); const A = 'https://api.example.com', I = 'https://img.example.com';
const ask = (u, o) => p.evaluate(([u, o]) => fetch(u, o).then(r => '됨 ' + r.status, e => '막힘 (' + e.message + ')'), [u, o]);
const short = t => t.replace(/^Access to fetch at '.*?' (\(redirected from '.*?'\) )?from origin '.*?' has been blocked by CORS policy: /, '');
if (process.argv[2] === 'cdn') for (const path of ['/bikes', '/good']) for (const from of ['https://www.example.com', 'https://example.com', 'https://www.example.com']) {
  const page = await (await c.browser().newContext()).newPage(); await page.goto(from); let no = ''; page.on('console', m => { if (/CORS/.test(m.text())) no = short(m.text()); });
  say(path, 9, from, 28, await page.evaluate(u => fetch(u).then(r => '됨 ' + r.status + ' ' + (r.headers.get('X-Cache') ?? ''), e => '막힘'), I + path)); await page.waitForTimeout(100); if (no) console.log('    ' + no);
}
else for (const [name, path, o] of [['허락이 없음', '/plain'], ['500인데 헤더 없음', '/error'], ['500에도 붙임', '/error2'], ['두 번 붙임', '/twice'], ['별표에 쿠키', '/star', { credentials: 'include' }],
  ['미리 물은 것에 401', '/login', { headers: { Authorization: 'Bearer x' } }], ['헤더를 허락 안 함', '/short', { headers: { 'X-Trace': '1' } }], ['메서드를 허락 안 함', '/short', { method: 'DELETE' }], ['다른 곳으로 돌려보냄', '/gone']]) {
  await p.goto('https://www.example.com'); why = []; const r = await ask(A + path, o); await p.waitForTimeout(100); say(name, 24, r); for (const w of why) console.log('    ' + short(w)); }
await end();
