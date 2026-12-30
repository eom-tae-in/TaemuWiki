// 글꼴이 오기 전(0.5초)과 온 뒤(2초)에 글자가 보이는지 화면을 찍어서 견줘요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start();
for (const name of ['font', 'swap']) {
  const p = await c.newPage(), cdp = await c.newCDPSession(p);
  const shot = async () => (await cdp.send('Page.captureScreenshot')).data.length;
  await p.goto('about:blank'); const empty = await shot();
  await p.goto(`https://www.example.com/${name}.html`, { waitUntil: 'commit' });
  await p.waitForTimeout(500); const early = await shot(); await p.waitForTimeout(1500); const late = await shot();
  say(name, 8, '0.5초: ' + (early === empty ? '빈 화면' : '글자가 보임'), 22, '2초: ' + (late === empty ? '빈 화면' : '글자가 보임'));
}
await end();
