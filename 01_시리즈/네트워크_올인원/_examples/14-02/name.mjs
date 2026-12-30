// 적은 주소를 브라우저가 어떻게 고쳐 읽는지 봐요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage();
for (const typed of ['HTTPS://WWW.Example.com:443/bikes/../bike.html', 'https://www.example.com/자전거?q=산악 자전거', 'https://www.example.com/#photo', 'https://www.example.com\\bike.html', 'https://예시.kr/', 'https://0x7f.1/'])
  say(typed, 52, await p.evaluate(t => new URL(t).href, typed));
await end();
