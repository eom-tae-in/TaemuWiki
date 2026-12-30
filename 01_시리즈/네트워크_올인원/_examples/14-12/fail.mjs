// 답을 못 받았을 때 Status 칸에 적히는 이름을 봐요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage(), W = 'https://www.example.com'; let name = '';
p.on('requestfailed', r => { name = r.failure().errorText; });
for (const [what, url, stop] of [['이름이 없는 서버', 'https://no.example.org/'], ['아무도 안 듣는 포트', W + ':9999/'], ['답 없이 끊음', W + ':8443/empty'],
  ['답이 중간에 끊김', W + ':8443/api/bikes?size=1&cut=9'], ['같은 일, HTTP/2', W + '/api/bikes?size=1&cut=9'], ['0.1초 뒤에 화면이 그만둠', W + '/api/bikes?wait=2000', 100]]) {
  await p.goto(W + (url.includes(':8443') ? ':8443/' : '/')); await p.waitForTimeout(300); name = '';
  const told = await p.evaluate(([u, ms]) => fetch(u, ms && { signal: AbortSignal.timeout(ms) }).then(r => r.text()).then(() => '받음', e => e.name + ': ' + e.message), [url, stop]);
  await p.waitForTimeout(200); say(what, 28, name, 36, told); }
await end();
