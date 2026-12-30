// 서버가 두 번 끊기는 동안 mina가 40마디를 하고 jun이 봐요.  page 19-10/safe.mjs once|safe
import { start, say } from '/lab/see.mjs';
const how = process.argv[2], { c, end } = await start(), p = await c.newPage(); await p.goto('http://localhost:8080/hello');
await p.addScriptTag({ path: '/ex/19-10/safe.js' });
const seen = await p.evaluate(async how => {
  const rest = ms => new Promise(ok => setTimeout(ok, ms)), url = 'ws://localhost:8080/chat', opts = { ids: how !== 'once', fill: how !== 'once' };
  const got = []; const jun = safe(url, m => got.push(m.text), opts), mina = safe(url, () => {}, opts); await rest(500);
  for (let i = 1; i <= 40; i++) { mina.say('글 ' + i); await rest(50); }
  await rest(2500); return { all: got.length, kinds: new Set(got).size, left: mina.left() };
}, how);
const saved = await (await fetch('http://localhost:8080/saved')).text();
say('서버', 8, saved.trim()); say('jun', 8, `본 글 ${seen.kinds}가지, 겹쳐 본 글 ${seen.all - seen.kinds}개`); await end(); process.exit();
