// https 화면 안에 http로 적힌 것들이 어떻게 되는지 봐요.  see mixed.mjs /mixed
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage(), words = [];
p.on('console', m => { if (/Mixed/.test(m.text())) words.push(m.text()); });
await p.goto('https://www.example.com' + process.argv[2]); await p.waitForTimeout(800);
say('그림', 12, await p.evaluate(() => document.images[0].naturalWidth ? '보임' : '안 보임'));
say('스크립트', 12, await p.evaluate(() => window.fromLib ?? '안 돎'));
say('끼운 화면', 12, p.frames().length > 1 && /https/.test(p.frames()[1].url()) ? '보임' : '안 보임');
say('fetch', 12, await p.evaluate(() => window.asked));
for (const w of words) console.log('  ' + w.replace("Mixed Content: The page at 'https://www.example.com" + process.argv[2] + "' was loaded over HTTPS, but ", '').slice(0, 200));
await end();
