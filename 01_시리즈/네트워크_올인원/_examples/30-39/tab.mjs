// 뒤로 보낸 채팅 탭.  node tab.mjs 초 [크롬 깃발]   진짜 크롬에서 채팅 탭을 열고 곧바로 다른 탭을 앞으로 가져와요. 채팅 탭은 연결을 둘 열어요
//   /js: 화면의 코드가 10초마다 "살아 있어요"를 보내요     /ping: 서버의 핑에 브라우저가 알아서 답해요
import { spawn } from 'node:child_process'; import { chromium } from 'playwright';
const [secs, ...flags] = process.argv.slice(2), nap = ms => new Promise(r => setTimeout(r, ms));
const p = spawn(chromium.executablePath(), ['--headless=new', '--no-sandbox', '--remote-debugging-port=9222', '--user-data-dir=/tmp/u', '--disable-gpu', ...flags, 'about:blank'], { stdio: 'ignore' });
let v; while (!v) { await nap(200); v = await fetch('http://127.0.0.1:9222/json/version').then(r => r.json()).catch(() => 0); }
const ws = new WebSocket(v.webSocketDebuggerUrl); await new Promise(r => ws.onopen = r); let id = 0; const wait = {}, t0 = Date.now();
const say = s => console.log(`${((Date.now() - t0) / 1000).toFixed(0).padStart(4)}초  ${s}`);
ws.onmessage = e => { const m = JSON.parse(e.data); if (m.id) wait[m.id]?.(m.result); else if (m.method === 'Runtime.consoleAPICalled') say(m.params.args.map(x => x.value).join(' ')); };
const cdp = (method, params = {}, sessionId) => new Promise(r => { wait[++id] = r; ws.send(JSON.stringify({ id, method, params, sessionId })); });
const page = async url => { const { targetId } = await cdp('Target.createTarget', { url }); return { targetId, s: (await cdp('Target.attachToTarget', { targetId, flatten: true })).sessionId }; };
say(v.Browser);
const chat = await page('http://127.0.0.1:8080/'); await nap(500); await cdp('Runtime.enable', {}, chat.s);
await cdp('Runtime.evaluate', { expression: `
  document.onvisibilitychange = () => console.log('채팅 탭이', document.visibilityState === 'hidden' ? '뒤로 감' : '앞으로 옴');
  const js = new WebSocket('ws://127.0.0.1:8080/js'), ping = new WebSocket('ws://127.0.0.1:8080/ping');
  js.onopen = () => setInterval(() => { if (js.readyState === 1) { js.send('살아 있어요'); console.log('/js 소리 보냄'); } }, 10_000);
  js.onclose = e => console.log('/js 끊김', e.code); ping.onclose = e => console.log('/ping 끊김', e.code);` }, chat.s);
await nap(500); const other = await page('about:blank'); await cdp('Target.activateTarget', { targetId: other.targetId });
await nap(secs * 1000); await cdp('Target.activateTarget', { targetId: chat.targetId }); await nap(1500);
say('/ping은 ' + ((await cdp('Runtime.evaluate', { expression: 'ping.readyState' }, chat.s)).result.value === 1 ? '아직 연결됨' : '끊김')); p.kill(); process.exit();
