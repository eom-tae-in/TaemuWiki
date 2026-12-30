// 헤더마다 크롬이 언제 다시 쓰고, 언제 묻고, 언제 새로 받는지 봐요
import { start, say } from '/lab/see.mjs';
const { b, c, end } = await start(), W = 'https://www.example.com', P = 'https://api.example.com';
const open = async (who = c) => { const p = await who.newPage(); await p.goto(W + '/'); const s = await who.newCDPSession(p); await s.send('Network.enable');
  let from = {}; s.on('Network.responseReceived', e => { from[e.requestId] = { ...from[e.requestId], url: e.response.url, disk: e.response.fromDiskCache }; });
  s.on('Network.responseReceivedExtraInfo', e => { from[e.requestId] = { ...from[e.requestId], code: e.statusCode }; });
  return { p, get: async url => { from = {}; const body = await p.evaluate(u => fetch(u).then(r => r.text()).catch(e => '실패'), url); await new Promise(ok => setTimeout(ok, 60));
    const r = Object.values(from).find(x => x.url === url); return [!r ? '실패' : r.code === 304 ? '물어봄(304)' : r.disk || r.code === undefined ? '그냥 씀' : '새로 받음', body.split('\n')[0]]; } }; };
const wait = s => new Promise(ok => setTimeout(ok, s * 1000));
const rows = [['max-age=60', 'cc=max-age=60&etag=1'], ['no-cache', 'cc=no-cache&etag=1'], ['no-store', 'cc=no-store&etag=1'], ['private, max-age=60', 'cc=private,max-age=60&etag=1'],
  ['헤더 없음', 'x=1'], ['헤더 없음, 열흘 전 수정', 'lm=864000'], ['max-age=0, s-maxage=60', 'cc=max-age=0,s-maxage=60&etag=1']];
if (process.argv[2] === 'again') {
  say('응답 헤더', 26, '1초 뒤 다시 열면');
  await Promise.all(rows.map(async ([name, q], i) => { const t = await open(), u = `${P}/a${i}?${q}`; await t.get(u); await wait(1); rows[i].push((await t.get(u))[0]); }));
  for (const [name, , r] of rows) say(name, 26, r);
}
if (process.argv[2] === 'twice') {                       // nginx와 브라우저가 저마다 4초씩 둬요
  const u = W + '/age?cc=max-age=4&n=' + Date.now(), jun = await open(), mina = await open(await b.newContext());
  const log = async (who, name, sec) => { const [how, body] = await who.get(u); say(sec + '초', 6, name, 6, how, 12, body); };
  await log(jun, 'jun', 0); await wait(3); await log(mina, 'mina', 3); await wait(3); await log(mina, 'mina', 6); await wait(2); await log(mina, 'mina', 8);
}
await end();
