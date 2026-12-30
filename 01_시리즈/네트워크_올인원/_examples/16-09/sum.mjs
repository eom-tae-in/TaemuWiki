// 캐시마다 만료 직전에 다음 캐시가 옛 값을 가져가면, 얼마나 오래 옛 값이 보이는지 재요
import { start, say } from '/lab/see.mjs'; import tls from 'tls'; import { readFileSync } from 'fs';
tls.setDefaultCACertificates([...tls.getCACertificates(), readFileSync('/certs/root.crt', 'utf8')]);
const { c, end } = await start(), A = 'http://172.28.70.41:8080', O = 'http://172.28.70.30:8080', path = '/one/price/' + Date.now(), W = 'https://www.example.com';
const p = await c.newPage(); await p.goto(W + '/'); let zero = 0;
const at = async s => { await new Promise(ok => setTimeout(ok, Math.max(0, zero + s * 1000 - performance.now()))); };
const ask = async (who, f) => { const s = ((performance.now() - zero) / 1000).toFixed(1), t = (await f()).trim(); say(s + '초', 8, who, 28, t); };
const app = () => fetch(A + path).then(r => r.text()), chrome = () => p.evaluate(u => fetch(u).then(r => r.text()), W + path), nginx = () => fetch(W + path).then(r => r.text());
await fetch(O + '/__set?v=v1'); zero = performance.now(); await ask('앱이 처음 부름', app);
await fetch(O + '/__set?v=v2'); say('0.1초', 8, '데이터베이스를 v2로 고침');
await at(3.8); await ask('앱이 다시 부름', app);
await at(5.6); await ask('nginx가 앱을 부름', nginx);
await at(7.4); await ask('브라우저가 nginx를 부름', chrome);
await at(9.2); await ask('브라우저가 다시 봄', chrome);
await at(9.6); await ask('브라우저가 또 봄', chrome);
await end();
