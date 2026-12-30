// 허락된 두 출처가 같은 주소를 차례로 불러요. 브라우저의 캐시에 남은 답을 다시 쓸 때 무슨 일이 생기는지 봐요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage();
for (const path of ['/no-vary', '/vary']) for (const from of ['https://www.example.com/', 'https://example.com/']) {
  await p.goto(from);
  say(path, 10, from, 28, await p.evaluate(u => fetch(u).then(r => r.status + ' ' + r.headers.get('Cache-Control'), () => '막힘'), 'https://img.example.com' + path));
}
await end();
