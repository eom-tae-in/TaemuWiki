// 두 주소가 같은 출처인지, 같은 사이트인지 브라우저가 어떻게 보는지 서버 기록의 Sec-Fetch-Site로 봐요
import { start } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage(), to = 'https://www.example.com/me.json';
for (const from of ['https://www.example.com/', 'https://www.example.com:8443/', 'https://api.example.com/', 'https://example.com/', 'https://www.example.net/']) {
  await p.goto(from); await p.evaluate(u => fetch(u + '?' + location.host).catch(() => {}), to);
}
await end();
