// https://www.example.com의 화면에서 다른 출처를 불러요.  see ask.mjs 이름 …   결과와, 막혔으면 콘솔에 적힌 까닭을 보여 줘요
import { start, say } from '/lab/see.mjs';
const A = 'https://api.example.com', I = 'https://img.example.com', json = { 'Content-Type': 'application/json' };
const ME = { Authorization: 'Basic ' + btoa('kim:practice') };
const all = {
  get:     [A + '/open/bikes'],
  form:    [A + '/open/bikes', { method: 'POST', body: new URLSearchParams({ a: 1 }) }],
  text:    [A + '/open/bikes', { method: 'POST', body: '{"a":1}' }],
  json:    [A + '/open/bikes', { method: 'POST', body: '{"a":1}', headers: json }],
  put:     [A + '/open/bikes', { method: 'PUT' }],
  delete:  [A + '/open/bikes', { method: 'DELETE' }],
  patch:   [A + '/open/bikes', { method: 'PATCH' }],
  login:   [A + '/mine', { headers: ME }],
  nobody:  [A + '/mine'],
  star:    [I + '/star'],
  cookie:  [I + '/star', { credentials: 'include' }],
  twice:   [A + '/twice/bikes'],
  down:    [A + '/down/bikes'],
};
const { c, end } = await start(), p = await c.newPage(); let why = '';
p.on('console', m => { if (/CORS/.test(m.text())) why = m.text().replace(/^Access to fetch at '.*?' from origin '.*?' has been blocked by CORS policy: /, ''); });
await p.goto('https://www.example.com/');
for (const name of process.argv.slice(2)) {
  let [url, o = {}] = all[name]; why = '';
  if (o.body instanceof URLSearchParams) o = { ...o, body: '' + o.body, headers: { 'Content-Type': 'application/x-www-form-urlencoded' } };
  const r = await p.evaluate(([url, o]) => fetch(url, o).then(async r => r.status + ' ' + await r.text()
    + (r.headers.get('X-Total-Count') ? `, X-Total-Count ${r.headers.get('X-Total-Count')}, X-Trace ${r.headers.get('X-Trace')}` : ''), e => '막힘'), [url, o]);
  await p.waitForTimeout(100); say(name, 8, r); if (why) console.log('         ' + why);
}
await end();
