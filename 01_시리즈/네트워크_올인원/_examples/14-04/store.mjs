// www의 한 탭에서 세 곳에 값을 적고, 다른 자리에서 읽히는지 봐요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), WWW = 'https://www.example.com/', p = await c.newPage(); await p.goto(WWW);
await p.evaluate(() => { localStorage.a = 1; sessionStorage.a = 1; document.cookie = 'a=1; Domain=example.com; Secure'; });
const read = p => p.evaluate(() => [document.cookie.includes('a=1'), !!localStorage.a, !!sessionStorage.a].map(v => v ? '읽힘' : '없음'));
say('', 20, '쿠키', 8, 'localStorage', 14, 'sessionStorage');
const show = async (name, p) => { const [k, l, s] = await read(p); say(name, 20, k, 8, l, 14, s); };
await p.reload(); await show('같은 탭 새로 고침', p);
const q = await c.newPage(); await q.goto(WWW); await show('www의 새 탭', q);
await q.goto('https://api.example.com/'); await show('api 화면', q);
await q.goto('https://www.example.net/'); await show('다른 사이트', q);
say('localStorage 한도', 20, await p.evaluate(() => { localStorage.clear(); let n = 0; const mb = 'x'.repeat(2 ** 20 / 4);
  try { for (;;) { localStorage['k' + n] = mb; n++; } } catch (e) { return `${n / 4}백만 글자쯤에서 ${e.name}`; } }));
await end();
