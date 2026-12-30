// 어느 주소로 보낼 때 어느 쿠키가 실리는지, 자바스크립트에 보이는지 봐요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage();
await p.goto('https://www.example.com/scope');
for (const url of ['https://www.example.com/', 'https://www.example.com/admin/users', 'https://api.example.com/', 'http://www.example.com/'])
  say(url, 40, (await c.cookies(url)).map(k => k.name).join(' ') || '없음');
await end();
