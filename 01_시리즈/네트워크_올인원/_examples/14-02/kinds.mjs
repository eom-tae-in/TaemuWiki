// 답의 상태 코드와 이름표에 따라 화면이 어떻게 되는지 봐요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), WWW = 'https://www.example.com';
for (const path of ['/plain', '/unnamed', '/json', '/report', '/nothing']) {
  const p = await c.newPage(); await p.goto(WWW + '/'); let got = '';
  p.on('download', d => { got = '내려받음: ' + d.suggestedFilename(); });
  await p.goto(WWW + path).catch(() => {}); await p.waitForTimeout(300);
  say(path, 12, got || (p.url() === WWW + '/' ? '화면이 그대로' : (await p.$('h1') ? '제목으로 그림: ' : '글자 그대로: ') + await p.innerText('body')));
}
await end();
