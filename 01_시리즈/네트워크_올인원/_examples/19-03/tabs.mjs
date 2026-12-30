// 크롬이 WebSocket을 어느 HTTP 위에서 여는지 봐요.  page 19-03/tabs.mjs
import { start, say } from '/lab/see.mjs'; import http2 from 'http2'; import fs from 'fs';
const { c, end } = await start('--ignore-certificate-errors');       // 연습용 인증서라서 이 실습에서만 써요
const talk = (p, url) => p.evaluate(url => new Promise(done => {
  const ws = new WebSocket(url), t = performance.now();
  ws.onopen = () => ws.send('hi'); ws.onmessage = e => { done(`"${e.data}" 돌아옴`); ws.close(); };
  ws.onclose = e => done(`실패 (${e.code})`);
}), url);

// HTTP/2 위의 WebSocket을 아는 작은 서버 (RFC 8441)
let lines = 0; const line = new Map(), nth = s => { if (!line.has(s)) line.set(s, ++lines); return line.get(s) + '번 연결'; };
const h2 = http2.createSecureServer({ cert: fs.readFileSync('/ex/14-01/certs/web.crt'), key: fs.readFileSync('/ex/14-01/certs/web.key'), settings: { enableConnectProtocol: true } });
h2.on('stream', (s, head) => {
  if (head[':path'] === '/') say('  서버가 받은 것', 18, `GET /  (${nth(s.session)})`);
  if (head[':method'] !== 'CONNECT') return s.respond({ ':status': 200, 'content-type': 'text/html' }), s.end('<title>h2</title>');
  say('  서버가 받은 것', 18, `CONNECT, :protocol ${head[':protocol']}, :path ${head[':path']}  (${nth(s.session)})`);
  s.respond({ ':status': 200 });
  s.on('data', d => { const n = d[1] & 127, k = d.subarray(2, 6); if ((d[0] & 15) === 1) s.write(Buffer.concat([Buffer.from([0x81, n]), d.subarray(6, 6 + n).map((b, i) => b ^ k[i % 4])])); });
  s.on('error', () => {});
});
await new Promise(r => h2.listen(9443, r));

for (const [name, page, ws] of [
  ['앱에 직접', 'http://localhost:8080/', 'ws://localhost:8080/chat'],
  ['nginx 기본값', 'http://localhost:8090/', 'ws://localhost:8090/chat'],
  ['nginx 설정함', 'http://localhost:8090/', 'ws://localhost:8090/ok/chat'],
  ['다른 출처에서', 'http://localhost:8090/', 'ws://localhost:8080/chat'],
  ['nginx의 HTTP/2', 'https://localhost:8443/', 'wss://localhost:8443/ok/chat'],
  ['RFC 8441 서버', 'https://localhost:9443/', 'wss://localhost:9443/chat']]) {
  const p = await c.newPage(); await p.goto(page); say(name, 18, await talk(p, ws)); await p.close();
}
await end(); process.exit();
