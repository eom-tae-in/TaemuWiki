// 진짜 크롬에서 소켓을 열어요.  node talk.mjs origin | expire | ticket | logout
import { start, say } from '/lab/see.mjs';
const WS = 'wss://api.example.com/ws', what = process.argv[2];
const token = async (name, seconds) => (await fetch(`http://issuer:9000/token?sub=${name}&seconds=${seconds}`)).text();
const { c, end } = await start(), p = await c.newPage();

// 화면 안에서 소켓을 열고, 주고받은 것을 [초, 글]로 모아요. send는 [[초, 보낼 글], …]
const open = (url, { send = [], until = 3 } = {}) => p.evaluate(({ url, send, until }) => new Promise(ok => {
  const t0 = performance.now(), at = () => ((performance.now() - t0) / 1000).toFixed(1), got = [];
  const s = new WebSocket(url), done = () => { ok(got); s.close(); };
  s.onmessage = e => got.push([at(), e.data]);
  s.onclose = e => { got.push([at(), `닫힘 ${e.code}`]); ok(got); };
  s.onopen = () => send.forEach(([sec, text]) => setTimeout(() => s.readyState === 1 && s.send(text), sec * 1000));
  setTimeout(done, until * 1000);
}), { url, send, until });
const show = (title, got) => { say(title); let last;                         // 위치 알림은 첫 번째와 마지막만
  got.forEach(([sec, text], i) => { const place = text.startsWith('위치'), next = got[i + 1]?.[1].startsWith('위치');
    if (!place || !last || !next) say('  ' + sec + '초', 9, text); last = place; }); };

if (what === 'origin') {
  await p.goto('https://api.example.com/login?name=mina');
  say('화면', 20, '아무나 받는 소켓', 22, '우리 화면만 받는 소켓');
  for (const host of ['www.example.com', 'help.example.com', 'www.example.net']) {
    await p.goto(`https://${host}/`); const r = [];
    for (const path of ['any', 'ours']) r.push((await open(`${WS}/${path}`, { until: 0.8 }))[0]?.[1] ?? '없음');
    say(host, 20, r[0], 22, r[1]);
  }
}
await p.goto('https://www.example.com/');
if (what === 'expire') {
  const five = 'token ' + await token('mina', 5);
  const [a, b2, d, e] = await Promise.all([
    open(WS + '/forever', { send: [[0, five]], until: 9 }), open(WS + '/token', { send: [[0, five]], until: 9 }),
    open(WS + '/token', { send: [[0, five], [3, 'token ' + await token('mina', 60)]], until: 9 }), open(WS + '/token', { until: 9 })]);
  show('처음에만 확인', a); show('보낼 때마다 만료 확인', b2); show('3초에 새 토큰을 보냄', d); show('토큰을 안 보냄', e);
}
if (what === 'ticket') {
  const t = await token('mina', 300);
  const ticket = await (await fetch('http://172.28.70.30:8080/ticket', { method: 'POST', headers: { Authorization: 'Bearer ' + t } })).text();
  for (const [title, q] of [['토큰을 주소에', 'token=' + t], ['같은 토큰을 또', 'token=' + t], ['표를 주소에', 'ticket=' + ticket], ['같은 표를 또', 'ticket=' + ticket]])
    say(title, 16, (await open(`${WS}/query?${q}`, { until: 0.8 }))[0][1]);
}
if (what === 'logout') {
  await p.goto('https://api.example.com/login?name=mina'); await p.goto('https://www.example.com/');
  const talk = open(WS + '/ours', { until: 5 }); await new Promise(ok => setTimeout(ok, 2500));
  const other = await c.newPage(); await other.goto('https://api.example.com/logout'); say(await other.innerText('body'));
  show('열려 있던 소켓', await talk);
}
await end();
