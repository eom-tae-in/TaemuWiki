// 우리 화면 안에서 도는 코드가 할 수 있는 일을 하나씩 해 봐요. 모두 실습망 안의 연습용 값이에요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage();
for (const path of ['/plain', '/connect']) {
  await p.goto('https://www.example.com' + path + '?way=text'); say(path, 0, '');
  const run = async (name, f) => say('  ' + name, 30, await p.evaluate(f).catch(e => '막힘: ' + e.message.split('\n')[0]));
  await run('HttpOnly 쿠키 읽기', () => document.cookie || '안 보임');
  await run('로그인한 채로 요청하기', () => fetch('/me').then(r => r.text()));
  await run('다른 곳으로 내보내기', () => fetch('https://www.example.net/report', { mode: 'no-cors', method: 'POST' }).then(() => '감'));
}
await end();
