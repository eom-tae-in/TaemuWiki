// 서버가 준 쿠키 가운데 브라우저가 받아 준 것과, 자바스크립트에 보이는 것을 견줘요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage();
const r = await p.goto('https://www.example.com/odd'), kept = await c.cookies('https://www.example.com/');
for (const { name, value } of await r.headersArray()) if (name === 'set-cookie') {
  const k = kept.find(k => value.startsWith(k.name + '='));
  say(value, 58, k ? '받음' + (k.expires > 0 ? `, ${Math.round((k.expires - Date.now() / 1000) / 86400)}일 동안` : '') : '거절');
}
say('자바스크립트에 보이는 것', 58, await p.evaluate(() => document.cookie));
await end();
