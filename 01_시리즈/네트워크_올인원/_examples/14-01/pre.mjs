// 미리 맺어 둔 연결을 글꼴(쿠키 없이 받는 요청)이 다시 쓰는지 봐요
import { start, say } from '/lab/see.mjs';
for (const mark of ['', 'crossorigin']) {
  const { c, end } = await start(), p = await c.newPage();
  await p.goto('https://www.example.net:8443/pre?' + mark);
  const made = await p.evaluate(async () => {
    await new Promise(r => setTimeout(r, 500));                       // 미리 맺을 시간을 줘요
    const url = 'https://api.example.com/font.woff2'; await fetch(url, { credentials: 'omit' }).then(r => r.text());
    const t = performance.getEntriesByName(url)[0]; return t.connectEnd > t.connectStart;
  });
  say(`<link rel=preconnect href=… ${mark}>`, 40, made ? '글꼴이 연결을 새로 맺음' : '미리 맺은 연결을 씀');
  await end();
}
