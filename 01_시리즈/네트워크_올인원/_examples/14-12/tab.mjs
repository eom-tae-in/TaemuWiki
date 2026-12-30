// Network 탭의 Timing과 같은 이름, 같은 계산으로 요청마다 어디에서 시간이 갔는지 적어요(단위 ms)
import { start, say } from '/lab/see.mjs';
export const W = 'https://www.example.com';
export async function open() {
  const { b, c, end } = await start(), p = await c.newPage(), all = new Map(), cdp = await c.newCDPSession(p);
  const add = (e, more) => all.has(e.requestId) && Object.assign(all.get(e.requestId), more);
  await cdp.send('Network.enable');
  cdp.on('Network.requestWillBeSent', e => all.set(e.requestId, { url: e.request.url, asked: e.timestamp }));
  cdp.on('Network.responseReceived', ({ timestamp, response: { timing: t }, requestId }) =>
    add({ requestId }, { t, got: t ? Math.min(timestamp, t.requestTime + t.receiveHeadersEnd / 1000) : timestamp }));
  cdp.on('Network.loadingFinished', e => add(e, { done: e.timestamp }));
  const read = async () => { await p.waitForTimeout(400); const list = [...all.values()].filter(r => r.t && r.done); all.clear();
    return list.map(({ url, asked, t, got, done }) => { const at = s => (s - t.requestTime) * 1000, gap = (a, b) => b >= 0 ? Math.max(0, Math.round(b - a)) : 0;
      const first = [t.dnsStart, t.connectStart, t.sendStart].find(v => v > 0) ?? 0;
      return { path: url.replace(/https:..[^/]+/, ''), asked, done, wait: gap(at(asked), first), dns: gap(t.dnsStart, t.dnsEnd), conn: gap(t.connectStart, t.connectEnd),
        server: gap(t.sendEnd, at(got)), body: gap(at(got), at(done)), all: gap(at(asked), at(done)) }; }); };
  const row = (name, r) => say(name, 26, r.wait, 7, r.dns, 6, r.conn, 7, r.server, 7, r.body, 7, r.all, 0);
  const ask = urls => p.evaluate(us => Promise.all(us.map(u => fetch(u).then(r => r.text()))), urls);
  await (await b.newContext()).request.get(W + '/api/warm', { ignoreHTTPSErrors: true }); await p.waitForTimeout(500);   // 서버를 데워 둬요
  return { p, cdp, read, row, ask, end };
}
export const head = () => say('요청', 26, '차례', 7, 'DNS', 6, '연결', 7, '서버', 7, '받기', 7, '모두', 0);
