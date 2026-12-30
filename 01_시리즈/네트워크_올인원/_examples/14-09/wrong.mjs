// 믿을 수 없는 인증서를 내미는 서버를 열어요. HSTS를 기억한 이름이면 "계속하기"가 있는지 봐요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage();
const look = async name => { await p.goto('https://example.com:8443/').catch(() => {}); await p.waitForTimeout(500);
  const t = await p.evaluate(() => { document.querySelector('#details-button')?.click(); const go = document.querySelector('#proceed-link'); return [document.querySelector('#error-code')?.innerText, go && go.offsetParent ? '계속하기가 있음' : '계속하기가 없음', document.querySelector('#final-paragraph')?.innerText.slice(0, 160)]; });
  say(name, 14, t[0], 34, t[1]); if (t[2]) console.log('              ' + t[2]); };
await look('HSTS 없음'); await p.goto('https://example.com/remember'); await look('HSTS 있음'); await end();
