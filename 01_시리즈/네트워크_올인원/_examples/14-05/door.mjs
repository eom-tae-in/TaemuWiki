// 다른 출처의 두 화면이 서로 허락하고 말을 주고받아요. 서버가 못 쓰게 한 화면과 그림도 써 봐요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage(), W = 'https://www.example.com';
await p.goto('https://www.example.net/');
say('postMessage의 답', 24, await p.evaluate(W => new Promise(ok => { const f = document.createElement('iframe');
  onmessage = e => ok(e.data + ', 보낸 곳 ' + e.origin); f.onload = () => f.contentWindow.postMessage('bike', W); f.src = W + '/talk'; document.body.append(f); }), W));
const errors = []; p.on('console', m => errors.push(m.text()));
await p.evaluate(u => { const f = document.createElement('iframe'); f.src = u; document.body.append(f); }, W + '/alone'); await p.waitForTimeout(500);
say('끼우지 못하게 한 화면', 24, errors[0] ?? '보임');
for (const from of ['https://api.example.com/', 'https://www.example.net/']) {
  await p.goto(from);
  say('same-site 그림, ' + from.slice(8, -1), 34, await p.evaluate(u => new Promise(ok => { const i = new Image(); i.onload = () => ok('보임'); i.onerror = () => ok('막힘'); i.src = u; }), W + '/mine.svg'));
}
await end();
