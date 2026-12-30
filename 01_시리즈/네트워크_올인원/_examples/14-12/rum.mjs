// 화면이 스스로 잰 시간을 서버로 보내는지 봐요
import { start } from '/lab/see.mjs'; import { readFileSync } from 'fs';
const { c, end } = await start(), p = await c.newPage(); await p.goto('https://www.example.com/');
p.on('request', r => { if (r.url().endsWith('/rum')) console.log('보낸 것', r.postData()); });
await p.addScriptTag({ content: readFileSync(new URL('./pages/rum.js', import.meta.url), 'utf8') });
for (const u of ['/api/bikes', '/api/bikes?wait=300', '/api/bikes?size=1000']) await p.evaluate(u => fetch(u).then(r => r.text()), u);
await p.waitForTimeout(800); await end();
