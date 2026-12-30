// 화면에 끼워 넣은 것이 어느 사이트냐에 따라 화면 프로세스가 몇 개 늘어나는지 세요
import { start, say } from '/lab/see.mjs'; import { execSync } from 'child_process';
const { b, c, end } = await start(), p = await c.newPage(), q = await c.newPage();
const count = async () => { await p.waitForTimeout(1500); return +execSync('pgrep -fc -- --type=renderer.*').toString() - 1; };
await p.goto('https://www.example.com/');
let n = await count();
for (const [name, url] of [['같은 사이트', 'https://img.example.com/'], ['다른 사이트', 'https://www.example.net/']]) {
  await p.evaluate(u => new Promise(ok => { const f = document.createElement('iframe'); f.onload = ok; f.src = u; document.body.append(f); }), url);
  const now = await count(); say(name + ' 화면을 끼우면', 28, '+' + (now - n)); n = now;
}
// 서버와 맺은 연결을 어느 프로세스가 쥐고 있나
const pid = execSync("ss -tnpH state established dst 172.28.70.20 | grep -o 'pid=[0-9]*' | sort -u").toString().match(/\d+/)[0];
say('연결을 쥔 프로세스', 28, execSync(`grep -aoP 'sub-type=\\K\\S+' /proc/${pid}/cmdline`).toString().trim());
await q.goto('https://www.example.net/'); q.on('crash', () => say('탭 하나를 죽이면', 28, '그 탭: 죽음'));
await q.goto('chrome://crash').catch(() => {}); await p.waitForTimeout(500);
say('', 28, '옆 탭: ' + await p.title().then(() => '살아 있음'));
await end();
