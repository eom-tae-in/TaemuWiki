// 같은 화면을 처음, 다시, 뒤로 가기로 열고 어디에서 시간이 가는지 재요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage(), WWW = 'https://www.example.com';
const show = async name => {
  const t = await p.evaluate(() => { const t = performance.getEntriesByType('navigation')[0].toJSON();
    t.files = performance.getEntriesByType('resource').map(r => r.name.split('/').pop() + (r.transferSize ? '' : '(캐시)')).join(' '); return t; });
  const gap = (a, b) => Math.round(t[b] - t[a]);
  say(name, 12, 'DNS ' + gap('domainLookupStart', 'domainLookupEnd'), 9, 'TCP ' + gap('connectStart', 'secureConnectionStart' in t && t.secureConnectionStart ? 'secureConnectionStart' : 'connectEnd'), 9,
    'TLS ' + (t.secureConnectionStart ? gap('secureConnectionStart', 'connectEnd') : 0), 9, '첫 바이트 ' + gap('requestStart', 'responseStart'), 16,
    '받기 ' + gap('responseStart', 'responseEnd'), 9, '모두 ' + gap('startTime', 'loadEventEnd') + 'ms', 14, t.files);
};
const go = async (name, url) => { await p.goto(url); await p.waitForTimeout(300); await show(name); };
await go('처음', WWW + '/'); await go('다른 화면', WWW + '/bike.html'); await go('다시', WWW + '/');
const n = await p.evaluate(() => { addEventListener('pageshow', e => { window.kept = e.persisted; }); window.mark = 42; }); 
await p.goto(WWW + '/bike.html'); await p.waitForTimeout(300); const t0 = Date.now(); await p.goBack({ waitUntil: 'commit' }); say('뒤로 가기', 12, `${Date.now() - t0}ms, 넣어 둔 값 ${await p.evaluate(() => window.mark)}, 화면째 보관 ${await p.evaluate(() => window.kept)}`);
await end();
