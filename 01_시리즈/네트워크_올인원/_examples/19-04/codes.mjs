// 닫히는 까닭마다 브라우저가 받는 번호.  page 19-04/codes.mjs
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(); const nap = ms => new Promise(r => setTimeout(r, ms)), t0 = Date.now();
const open = async (what, then = () => {}) => {
  const p = await c.newPage(); await p.goto('http://localhost:8080/');
  await p.exposeFunction('note', code => say(((Date.now() - t0) / 1000).toFixed(0) + '초', 6, what, 26, code));
  await p.evaluate(() => new Promise(ok => { ws = new WebSocket('ws://localhost:8080/chat'); ws.onopen = ok; ws.onclose = e => note(e.code + (e.wasClean ? '' : ' (인사 없이)')); }));
  await then(p); return p;
};
if (process.argv[2] === 'frozen') {                  // 앱이 얼어붙은 뒤 close()를 부르면 언제 끝나나
  const p = await open('얼어붙은 앱에 close()'); console.log('준비'); await nap(8000); say(((Date.now() - t0) / 1000).toFixed(0) + '초', 6, 'close()를 부름');
  await p.evaluate(() => ws.close()); await nap(70000);
} else if (process.argv[2] === 'quiet') {            // 소리가 끊기면 새로 여는 손님
  const p = await c.newPage(); await p.goto('http://localhost:8080/');
  await p.exposeFunction('note', what => say(((Date.now() - t0) / 1000).toFixed(0) + '초', 6, what));
  await p.addScriptTag({ path: '/ex/19-04/client.js' });
  await p.evaluate(() => chat('ws://localhost:8080/chat', () => {}, { quiet: 5000, onState: note })); console.log('준비'); await nap(22000);
} else {
  await open('close(1000)', p => p.evaluate(() => ws.close(1000))); await open('close(4001)', p => p.evaluate(() => ws.close(4001, '로그아웃')));
  await open('close()', p => p.evaluate(() => ws.close())); await open('서버를 끔'); console.log('준비'); await nap(6000);
}
await end(); process.exit();
