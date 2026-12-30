// 한 화면에서 www.example.com의 것을 여러 방법으로 가져다 써 봐요. 인자는 화면의 주소
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage(), W = 'https://www.example.com';
await p.goto(process.argv[2]);
const run = async (name, f, arg) => say(name, 24, await p.evaluate(f, arg).catch(e => '막힘: ' + e.message.split('\n')[0].replace('page.evaluate: ', '')));
await run('fetch로 읽기', u => fetch(u).then(r => r.text()), W + '/me.json');
await run('그림으로 보여 주기', u => new Promise(ok => { const i = window.pic = new Image(); i.onload = () => ok('보임'); i.onerror = () => ok('막힘'); i.src = u; }), W + '/logo.svg');
await run('그림의 점을 읽기', () => { const x = document.createElement('canvas').getContext('2d'); x.drawImage(window.pic, 0, 0); return '초록 ' + x.getImageData(0, 0, 1, 1).data[1]; });
await run('스크립트로 실행하기', u => new Promise(ok => { const s = document.createElement('script'); s.onload = () => ok(window.fromLib); s.src = u; document.body.append(s); }), W + '/lib.js');
await run('화면으로 끼우기', u => new Promise(ok => { const f = window.box = document.createElement('iframe'); f.onload = () => ok('보임'); f.src = u; document.body.append(f); }), W + '/');
await run('끼운 화면의 글 읽기', () => window.box.contentWindow.document.body.innerText);
await run('폼으로 보내기', u => { document.body.insertAdjacentHTML('beforeend', `<form method=post target=_blank action="${u}">`); document.forms[0].submit(); return '보냄'; }, W + '/order');
await p.waitForTimeout(300); await end();
