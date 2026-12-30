// 탭마다 끝나지 않는 요청을 하나씩 걸어 두고, 다음 탭이 열리는지 봐요
import { start, say } from '/lab/see.mjs';
const { b, c, end } = await start();
for (let i = 1; i <= 7; i++) {
  const p = await c.newPage(), t = Date.now();
  const ok = await p.goto(`https://www.example.com:${process.argv[2]}/?${i}`, { timeout: 3000 }).then(() => Date.now() - t < 2000, () => false);
  say(i + '번째 탭', 14, ok ? '열림' : '3초를 기다려도 안 열림');
  if (ok) await p.evaluate(i => { fetch('/tail?' + i); }, i);
}
await end();
