// 한 브라우저의 탭 세 개가 갱신 토큰 하나를 나눠 써요. 서버는 쓸 때마다 바꾸고, 옛것이 다시 오면 계열을 닫아요(45장의 규칙을 메모리로 흉내 냈어요).
import { serve, chromium, fresh, row, done } from './kit.mjs';
const book = { live: null, used: new Set(), closed: false, asked: 0 };
const mint = () => (book.live = 'r-' + crypto.randomUUID());
const PAGE = `<!doctype html><meta charset=utf-8><script type=module>
// #region lock
/** 탭마다 따로. 만료를 본 탭이 저마다 갱신해요. */
async function alone() {
  const r = await swap(localStorage.refresh);
  return r.ok ? keep(await r.json()) : '로그인하러 감';
}
/** 한 탭씩. 자물쇠를 얻은 뒤 저장소를 다시 읽어요. */
async function together() {
  const seen = localStorage.refresh;
  return navigator.locks.request('refresh', async () => {
    if (localStorage.refresh !== seen) return '됨';       // 다른 탭이 벌써 바꿨어요
    return alone();
  });
}
// #endregion
// #region bye
/** 로그아웃을 다른 탭에도 알려요. */
const news = new BroadcastChannel('login');
news.onmessage = e => { if (e.data === 'out') leave(); };
function logout(tell) { if (tell) news.postMessage('out'); leave(); }
function leave() { document.querySelector('#who').textContent = ''; }
// #endregion
const swap = refresh => fetch('/token', { method: 'POST', body: refresh });
const keep = j => { localStorage.refresh = j.refresh; return '됨'; };
Object.assign(window, { alone, together, logout });
</script><p id=who>u1의 대여 B17</p>`;
const S = await serve(async (q, r) => {
  if (q.url !== '/token') { r.writeHead(200, { 'Content-Type': 'text/html;charset=utf-8' }); return r.end(PAGE); }
  let body = ''; for await (const d of q) body += d; book.asked++; await new Promise(f => setTimeout(f, 50));
  if (book.closed || body !== book.live) { if (book.used.has(body)) book.closed = true; r.writeHead(400); return r.end(); }
  book.used.add(body); r.writeHead(200, { 'Content-Type': 'application/json' }); r.end(JSON.stringify({ refresh: mint() }));
});
const b = await chromium(), c = await fresh(b), tabs = []; for (let i = 0; i < 3; i++) { const t = await c.newPage(); await t.goto(`https://web.example.test:${S}/`); tabs.push(t); }
const W = [28, 14, 24]; row(W, '탭 셋이 함께 갱신', '갱신 요청', '탭이 받은 것', '로그인');
for (const [name, how] of [['탭마다 따로', 'alone'], ['Web Locks로 한 탭씩', 'together']]) {
  Object.assign(book, { closed: false, asked: 0 }); book.used.clear(); const first = mint(); await tabs[0].evaluate(v => { localStorage.refresh = v; }, first);
  const got = await Promise.all(tabs.map(t => t.evaluate(h => window[h](), how))); const ok = got.filter(x => x === '됨').length;
  row(W, name, `${book.asked}번`, ok === 3 ? '됨 3' : `됨 ${ok}, 다시 로그인 ${3 - ok}`, book.closed ? '닫힘' : '살아 있음');
}
const seen = async () => (await Promise.all(tabs.slice(1).map(t => t.innerText('#who')))).filter(Boolean).length;
console.log(''); const V = [28, 8]; row(V, '한 탭에서 로그아웃', '이름이 보이는 다른 탭'); await tabs[0].evaluate(() => logout(false)); await tabs[1].waitForTimeout(200); row(V, '그 탭만 처리', `${await seen()}개`); await tabs[0].evaluate(() => logout(true)); await tabs[1].waitForTimeout(200); row(V, 'BroadcastChannel로 알림', `${await seen()}개`);
await done();
