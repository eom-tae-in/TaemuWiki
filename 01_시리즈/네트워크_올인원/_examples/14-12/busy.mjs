// 답은 왔는데 화면이 바쁘면 어떻게 보이는지 봐요
import { say } from '/lab/see.mjs'; import { open, W } from './tab.mjs';
const { p, read, end } = await open(); await p.goto(W + '/'); await read();
const seen = await p.evaluate(async () => { const t = performance.now();
  const wait = fetch('/api/bikes').then(r => r.json()); await new Promise(ok => setTimeout(ok));
  while (performance.now() - t < 500);                       // 500ms 동안 화면이 계산에 매달려요
  await wait; return Math.round(performance.now() - t); });
const [r] = await read(); say('Network 탭의 서버 대기', 26, r.server + 'ms'); say('Network 탭의 받기', 26, r.body + 'ms'); say('코드가 답을 받은 때', 26, seen + 'ms'); await end();
