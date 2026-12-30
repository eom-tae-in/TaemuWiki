// 한 창에서 SSE를 여섯 개 열고 /hello를 불러요.  page 19-02/six.mjs
import { start, say } from '/lab/see.mjs';
const { c, end } = await start('--ignore-certificate-errors');     // 연습용 인증서라서 이 실습에서만 써요
for (const [name, site] of [['HTTP/1.1', 'http://localhost:8090'], ['HTTP/2', 'https://localhost:8443']]) {
  const p = await c.newPage(); await p.goto(site + '/');
  for (const n of [5, 6]) say(name, 10, `SSE ${n}개`, 9, await p.evaluate(async n => {
    const all = Array.from({ length: n }, () => new EventSource('/stream'));
    await new Promise(r => setTimeout(r, 700));
    const t = performance.now();
    const done = await fetch('/hello', { signal: AbortSignal.timeout(3000) }).then(() => true, () => false);
    all.forEach(es => es.close());
    return done ? `/hello ${Math.round(performance.now() - t)}ms` : '/hello 3초 넘게 답 없음';
  }, n));
  await p.close();
}
await end();
