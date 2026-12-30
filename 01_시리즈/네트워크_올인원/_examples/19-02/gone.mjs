// 앱이 죽었다 살아나는 동안 세 손님을 견줘요.  page 19-02/gone.mjs
import { start, say } from '/lab/see.mjs';
const { c, end } = await start();
const t0 = Date.now(), log = (who, what) => say(((Date.now() - t0) / 1000).toFixed(0) + '초', 6, who, 16, what);
for (const [who, site] of [['앱에 직접', 'http://localhost:8080'], ['nginx를 거쳐', 'http://localhost:8090'], ['스스로 다시 엶', 'http://localhost:8090']]) {
  const p = await c.newPage(); await p.goto(site + '/');
  await p.exposeFunction('note', what => log(who, what));
  if (who === '스스로 다시 엶') {
    await p.addScriptTag({ path: '/ex/19-02/news.js' });
    await p.evaluate(() => listen(e => note(`${e.lastEventId}번 ${e.data}`), note)); continue;
  }
  await p.evaluate(() => {
    let last; const say = what => { if (what !== last) note(last = what); };
    const es = new EventSource('/stream');
    es.onopen = () => say('붙음'); es.onerror = () => say(es.readyState === 0 ? '다시 붙으려는 중' : '포기함(CLOSED)');
  });
}
await new Promise(r => setTimeout(r, 20000)); await end();
