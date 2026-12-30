// 여럿이 한꺼번에 불러요.  crowd.mjs 주소 몇명
import tls from 'tls'; import { readFileSync } from 'fs'; import https from 'https'; import http from 'http';
tls.setDefaultCACertificates([...tls.getCACertificates(), readFileSync('/certs/root.crt', 'utf8')]);
const [url, n] = [process.argv[2], Number(process.argv[3] ?? 100)], lib = url.startsWith('https') ? https : http, agent = new lib.Agent({ keepAlive: true, maxSockets: n });
const one = u => new Promise(ok => { const t = performance.now(); lib.get(u, { agent }, r => { r.resume(); r.on('end', () => ok({ ms: performance.now() - t, how: r.headers['x-cache'] ?? r.statusCode })); }).on('error', e => ok({ ms: performance.now() - t, how: e.code })); });
await Promise.all(Array.from({ length: n }, () => one(new URL('/', url).href)));           // 연결을 미리 맺어 둬요
const all = await Promise.all(Array.from({ length: n }, () => one(url)));
const ms = all.map(a => a.ms).sort((a, b) => a - b), sec = x => (x / 1000).toFixed(2) + '초', count = {};
for (const a of all) count[a.how] = (count[a.how] ?? 0) + 1;
console.log(`${Object.entries(count).map(([k, v]) => `${k} ${v}`).join(', ')}   중간 ${sec(ms[n >> 1])}, 가장 느림 ${sec(ms.at(-1))}`); process.exit(0);
