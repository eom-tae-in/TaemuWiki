// 연습용 은행에 로그인해 둔 채로, 여러 곳에서 송금을 시켜 봐요. 남은 돈이 줄었는지로 판단해요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), bank = await c.newPage(), BANK = 'https://www.example.com';
const money = () => bank.evaluate(() => fetch('/money').then(r => r.text()));
const form = async from => { const p = await c.newPage(); await p.goto(from); await Promise.all([p.waitForURL(BANK + '/send'),
  p.evaluate(u => { document.body.insertAdjacentHTML('beforeend', `<form method=post action="${u}">`); document.forms[0].submit(); }, BANK + '/send')]); await p.close(); };
const all = {
  '우리 화면의 버튼':     async () => { const p = await c.newPage(); await p.goto(BANK + '/'); await Promise.all([p.waitForURL(BANK + '/send'), p.click('button')]); await p.close(); },
  '다른 사이트의 폼':     () => form('https://www.example.net/'),
  '옆 서브도메인의 폼':   () => form('https://api.example.com/'),
  '다른 사이트의 링크':   async () => { const p = await c.newPage(); await p.goto('https://www.example.net/'); await Promise.all([p.waitForURL(BANK + '/**'),
    p.evaluate(u => { location.href = u; }, BANK + '/send-by-link')]); await p.close(); },
};
for (const [name, go] of Object.entries(all)) {
  await bank.goto(BANK + '/login'); await go(); const left = await money();
  say(name, 22, left === '' ? '막힘. 그런데 로그인이 풀림' : left === '100' ? '막힘' : `${100 - left}원 나감`);
}
await bank.goto(BANK + '/login'); await bank.goto('https://www.example.net/');                          // 결제사에 다녀와요
await Promise.all([bank.waitForURL(BANK + '/money'), bank.evaluate(u => { document.body.insertAdjacentHTML('beforeend', `<form method=post action="${u}">`); document.forms[0].submit(); }, BANK + '/paid')]);
say('결제하고 돌아오기', 22, (await bank.innerText('body')) === '100' ? '로그인 그대로' : '로그인이 풀림');
await end();
