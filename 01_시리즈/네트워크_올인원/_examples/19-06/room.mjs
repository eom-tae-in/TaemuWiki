// 화면 둘이 7번 방에서 말하고, 앱을 다시 켠 뒤에도 이어지는지 봐요.  page 19-06/room.mjs
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(); const nap = ms => new Promise(r => setTimeout(r, ms)), t0 = Date.now();
const now = () => ((Date.now() - t0) / 1000).toFixed(1) + '초';
const open = async (who, token) => {
  const p = await c.newPage(); await p.goto('http://localhost:8080/');
  await p.exposeFunction('heard', m => say(now(), 8, who, 8, m.error ? '거절: ' + m.error : `${m.who}: ${m.text}`));
  await p.addScriptTag({ path: '/ex/19-06/web/node_modules/@stomp/stompjs/bundles/stomp.umd.min.js' }); await p.addScriptTag({ path: '/ex/19-06/room.js' });
  await p.evaluate(t => { talk = room(t, heard); }, token); return p;
};
const a = await open('mina', 'mina-token'), b = await open('손님', 'x'); await nap(800);
await a.evaluate(() => talk('안녕하세요')); await nap(500); console.log('준비');
if (process.argv[2]) { await nap(process.argv[2] * 1000); await a.evaluate(() => talk('다시 왔어요')).catch(e => console.log(e.message.split('\n')[0])); await nap(500); }
await end(); process.exit();
