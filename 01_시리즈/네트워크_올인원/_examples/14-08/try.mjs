// 나쁜 댓글이 섞인 화면을 열어 봐요.  see try.mjs /strict html
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage(), [path, way] = process.argv.slice(2);
const words = []; p.on('console', m => words.push(m.text())); p.on('pageerror', e => words.push(e.message));
await p.goto(`https://www.example.com${path}?way=${way}`); await p.evaluate(() => window.ready).catch(e => {}); await p.waitForTimeout(500);
say('화면에 보이는 글', 18, JSON.stringify(await p.innerText('#list')));
say('댓글의 코드', 18, (await p.title()) || '안 돎');
for (const w of words.filter(w => /Content Security|Trusted/.test(w))) say('콘솔', 18, w.slice(0, 230));
await end();
