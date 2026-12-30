// 새 판을 내보낼 때 손님의 브라우저가 무엇을 쓰는지 봐요.  plain: 이름이 그대로   hash [keep|clean]: 내용으로 지은 이름
import { start, say } from '/lab/see.mjs'; import { createHash } from 'crypto';
const { c, end } = await start(), [how, old] = process.argv.slice(2), W = 'https://www.example.com', up = 'http://web:8081';
const put = (name, body) => fetch(`${up}/${how}/${name}`, { method: 'PUT', body }), mark = s => createHash('sha256').update(s).digest('hex').slice(0, 8);
let before = [];
async function deploy(v) {                                             // 화면 하나, 처음 쓰는 코드 하나, 눌러야 받는 코드 하나
  const app = `window.app = '${v}';`, review = `export default '${v}';`, name = (n, s) => how === 'hash' ? `${n}.${mark(s)}.js` : `${n}.js`;
  const now = [[name('app', app), app], [name('review', review), review]];
  for (const [n, s] of now) await put(n, s);                          // 파일을 먼저, 화면을 나중에 올려요
  await put('index.html', `<!doctype html><link rel=icon href="data:,"><script>window.html='${v}'; window.review='./${now[1][0]}'</script><script src="./${now[0][0]}"></script>`);
  if (old === 'clean') for (const [n] of before) await fetch(`${up}/${how}/${n}`, { method: 'DELETE' });
  before = now;
}
const see = async (who, p) => say(who, 26, 'HTML ' + await p.evaluate('window.html'), 12, 'app.js ' + await p.evaluate('window.app ?? "없음"'));
const page = `${W}/${how}/index.html`;
await deploy('v1'); const p = await c.newPage(); await p.goto(page); await see('처음 연 화면', p);
await new Promise(ok => setTimeout(ok, 1100));                        // nginx의 지문은 고친 초와 크기라, 같은 초에 두 번 내면 못 알아봐요
await deploy('v2');
const q = await c.newPage(); await q.goto(page + (how === 'plain' ? '?new' : '')); await see('새 판을 낸 뒤 연 화면', q);
if (how === 'hash') say('열어 둔 옛 화면에서 후기', 26, await p.evaluate(() => import(new URL(window.review, location.href)).then(m => 'review.js ' + m.default, () => '실패: 파일이 없어요')));
await end();
