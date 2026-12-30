// SockJS가 WebSocket이 되는 길과 막힌 길에서 무엇을 보내는지 봐요.  page 19-06/sock.mjs
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(); const lib = '/ex/19-06/web/node_modules/';
for (const [name, at] of [['앱에 직접', 'http://localhost:8080/'], ['Upgrade를 안 넘기는 nginx', 'http://localhost:8090/']]) {
  const p = await c.newPage(); const asked = [];
  p.on('request', r => { if (r.url().includes('/sock')) asked.push([r.method(), new URL(r.url()).pathname, r]); });
  p.on('websocket', w => asked.push(['WebSocket', new URL(w.url()).pathname]));
  await p.goto(at);
  await p.addScriptTag({ path: lib + '@stomp/stompjs/bundles/stomp.umd.min.js' }); await p.addScriptTag({ path: lib + 'sockjs-client/dist/sockjs.min.js' });
  const out = await p.evaluate(() => new Promise(done => {
    let sock, heard = 0; const t = performance.now();
    const client = new StompJs.Client({
      webSocketFactory: () => sock = new SockJS('/sock'), reconnectDelay: 0,
      onConnect: () => {
        const opened = Math.round(performance.now() - t);
        client.subscribe('/topic/rooms/7', m => { if (++heard === 5) { const how = sock.transport; client.deactivate(); done({ opened, how, last: m.body }); } });
        for (let i = 1; i <= 5; i++) setTimeout(() => client.publish({ destination: '/app/rooms/7', body: '글 ' + i }), i * 200);
      } });
    client.activate();
  }));
  console.log(`\n${name}: 고른 길 ${out.how}, ${out.opened}ms 만에 붙음, 마지막에 받은 것 ${out.last}`);
  const count = new Map();
  for (const [m, path] of asked) { const k = m + ' ' + path.replace(/\/\d{3}\/\w{8}\//, '/서버/세션/'); count.set(k, (count.get(k) ?? 0) + 1); }
  for (const [k, n] of count) say('  ' + k, 44, n + '번');
  await p.close();
}
await end(); process.exit();
