// 진짜 크롬으로 자전거의 위치를 받아요.   node watch.mjs 방법 개수    방법: ws, stream, data
import { start } from '/lab/see.mjs'; import { readFileSync } from 'fs';
const [way, count] = [process.argv[2], Number(process.argv[3])], hash = readFileSync('/srv/hash', 'utf8');
const { c, end } = await start('--ignore-certificate-errors', '--enable-quic');
const page = await c.newPage(); await page.goto('https://bike.example.com/');
const r = await page.evaluate(async ({ way, count, hash }) => {
  const now = () => performance.timeOrigin + performance.now(), got = [], read = b => new TextDecoder().decode(b), t0 = now(); let opened;
  const take = text => { const [i, sent] = text.trim().split(' ').map(Number); got.push([i, now() - sent]); };
  if (way === 'ws') {
    const s = new WebSocket(`wss://${location.host}/ws?n=${count}`);
    await new Promise(ok => { s.onopen = () => opened = now() - t0; s.onmessage = e => take(e.data); s.onclose = ok; });
  } else {
    const t = new WebTransport(`https://${location.host}:443/wt?by=${way}&n=${count}`,
      { serverCertificateHashes: [{ algorithm: 'sha-256', value: Uint8Array.from(atob(hash), x => x.charCodeAt(0)) }] });
    await t.ready; opened = now() - t0;
    const work = way === 'data'
      ? (async () => { for await (const d of t.datagrams.readable) take(read(d)); })()
      : (async () => { for await (const one of t.incomingUnidirectionalStreams) new Response(one).arrayBuffer().then(b => take(read(b))); })();
    await Promise.race([Promise.allSettled([work]), t.closed.catch(() => {})]);
  }
  return { opened, got };
}, { way, count, hash });
await end();
const ms = r.got.map(x => x[1]).sort((a, b) => a - b), at = p => ms[Math.min(ms.length - 1, Math.floor(ms.length * p))]?.toFixed(0);
const last = r.got.reduce((k, x, i) => k + (i && x[0] < r.got[i - 1][0] ? 1 : 0), 0);
console.log(`${way.padEnd(6)} 연 시간 ${r.opened.toFixed(0)}ms   받음 ${ms.length}/${count}   걸린 시간 가운데 ${at(0.5)}ms, 가장 늦음 ${at(1)}ms   늦은 것(두 배 넘게) ${ms.filter(x => x > 2 * at(0.5)).length}개   차례가 바뀜 ${last}번`);
if (process.argv[4]) { const by = new Map(r.got); console.log(Array.from({ length: count }, (_, i) => by.has(i) ? Math.round(by.get(i)) : '-').join(' ')); }
