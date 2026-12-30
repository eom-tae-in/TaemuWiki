// 가게에 로그인한 뒤 고객센터를 열어요. 비밀번호를 몇 번 넣는지 봐요
import { start, say } from '/lab/see.mjs'; import tls from 'tls'; import { readFileSync } from 'fs';
tls.setDefaultCACertificates([...tls.getCACertificates(), readFileSync('/certs/root.crt', 'utf8')]);   // 연습용 인증 기관을 믿어요
const SHOP = 'https://www.example.com/', HELP = 'https://help.example.com/';
const { c, end } = await start(); const p = await c.newPage(); let steps = [];
p.on('response', r => { if (r.request().isNavigationRequest()) steps.push(new URL(r.url()).host.split('.')[0] + ' ' + r.status()); });
async function open(what, url) {                              // 화면을 열고, 비밀번호를 물으면 넣어요
  steps = []; const t = Date.now(); await p.goto(url); let asked = 0, ms = Date.now() - t;
  if (await p.locator('[name=password]').count()) { asked = 1; await p.fill('[name=username]', 'mina'); await p.fill('[name=password]', 'mina-pw'); await p.click('button'); await p.waitForURL(url + '*'); }
  say(what, 26, asked ? '비밀번호를 물음' : `안 묻고 들어감, ${ms}ms`, 26, await p.innerText('h1'));
  return steps;
}
await open('가게', SHOP);
const s = await open('고객센터', HELP); say('  옮겨 간 곳: ', s.join(' → '));
const t = await (await c.newPage()).goto(SHOP + 'tokens').then(r => r.json());
const claims = x => JSON.stringify(JSON.parse(Buffer.from(x.split('.')[1], 'base64url')));
if (process.argv[2] === 'tokens') {
  console.log('ID 토큰    ' + claims(t.id)); console.log('접근 토큰  ' + claims(t.access));
  for (const [name, k] of [['ID 토큰', t.id], ['접근 토큰', t.access]]) {
    const r = await fetch('https://api.example.com/me', { headers: { Authorization: 'Bearer ' + k } });
    say('API에 ' + name, 26, r.status, 6, r.headers.get('www-authenticate')?.match(/The \w+ claim is not valid/)?.[0] ?? '');
  }
} else {
  await p.goto(SHOP); await p.click('button'); await p.waitForTimeout(800); say('가게에서 로그아웃', 26, p.url());
  await open('가게를 다시', SHOP); await open('고객센터를 다시', HELP);
}
await end();
