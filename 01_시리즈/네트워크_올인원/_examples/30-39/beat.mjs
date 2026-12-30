// 심장 소리가 30초 끊기면 내보내는 채팅 서버.  node beat.mjs    /js: 화면이 소리를 보내길 기다려요. /ping: 서버가 10초마다 WebSocket의 핑을 보내요
import { createServer } from 'node:http'; import { createHash } from 'node:crypto';
const t0 = Date.now(), log = s => console.log(`${((Date.now() - t0) / 1000).toFixed(0).padStart(4)}초  ${s}`);
createServer((q, r) => { r.setHeader('content-type', 'text/html; charset=utf-8'); r.end('<!doctype html><title>채팅</title>'); }).on('upgrade', (q, s) => {
  s.write('HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: ' +
    createHash('sha1').update(q.headers['sec-websocket-key'] + '258EAFA5-E914-47DA-95CA-C5AB0DC85B11').digest('base64') + '\r\n\r\n');
  let heard = Date.now(), n = 0; log(`${q.url} 들어옴`); s.on('error', () => {});
  s.on('data', d => { const op = d[0] & 15; heard = Date.now(); n++; if (op === 8) s.end(); });      // 글이든 퐁이든 들으면 시계를 되감아요
  const ping = q.url === '/ping' && setInterval(() => s.write(Buffer.from([0x89, 0])), 10_000);
  const watch = setInterval(() => { const quiet = (Date.now() - heard) / 1000;
    if (quiet > 30) { log(`${q.url} 내보냄. ${quiet.toFixed(0)}초 조용함, 그동안 들은 소리 ${n}번`); s.end(Buffer.from([0x88, 2, 0x0f, 0xa0])); clearInterval(watch); } }, 1000);      // 닫는 번호 4000
  s.on('close', () => { clearInterval(ping); clearInterval(watch); log(`${q.url} 끝남`); });
}).listen(8080, () => log('서버 켜짐'));
