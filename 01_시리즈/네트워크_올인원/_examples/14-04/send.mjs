// www.example.com이 준 쿠키 넷이, 여러 자리에서 보낸 요청에 실려 가는지 서버의 기록으로 봐요
import { start } from '/lab/see.mjs';
const { b, c, end } = await start(), ME = 'https://www.example.com/me?from=', NET = 'https://www.example.net/';
const [only, wait] = [process.argv[2], +(process.argv[3] ?? 0)], p = await c.newPage();
await p.goto('https://www.example.com/login'); await p.waitForTimeout(wait * 1000);
const how = {
  same:   ['https://api.example.com/', u => fetch(u, { credentials: 'include' })],              // 같은 사이트의 다른 이름
  link:   [NET, u => { location.href = u; }],                                                  // 링크를 누름
  form:   [NET, u => { document.body.innerHTML = `<form method=post action="${u}">`; document.forms[0].submit(); }],
  back:   [NET, () => { document.body.innerHTML = '<form method=post action=https://www.example.com/back>'; document.forms[0].submit(); }],   // 303으로 옮겨 감
  fetch:  [NET, u => fetch(u, { credentials: 'include' })],
  img:    [NET, u => { new Image().src = u; }],
  iframe: [NET, u => { document.body.innerHTML = `<iframe src="${u}">`; }],
};
for (const name of only ? [only] : Object.keys(how)) {
  const q = await c.newPage(); await q.goto(how[name][0]);
  await q.evaluate(how[name][1], ME + name).catch(() => {}); await q.waitForTimeout(500);
  await q.close();
}
await end();
