// 다른 사이트에 끼워진 www.example.com의 화면이 쿠키를 남기고 다시 받는지 봐요. 제3자 쿠키를 막은 크롬과도 견줘요
import { start } from '/lab/see.mjs';
for (const [name, ...flags] of [['그냥'], ['막음', '--test-third-party-cookie-phaseout']]) {
  const { c, end } = await start(...flags), p = await c.newPage();
  for (const visit of ['처음', '다시']) {
    await p.goto('https://www.example.net/');
    await p.evaluate(u => { document.body.innerHTML = `<iframe src="${u}">`; }, `https://www.example.com/embed?from=third-${name === '그냥' ? 'open' : 'blocked'}-${visit === '처음' ? 1 : 2}`);
    await p.waitForTimeout(500);
  }
  await p.goto('https://www.example.com/embed?from=third-' + (name === '그냥' ? 'open' : 'blocked') + '-direct');
  await end();
}
