// http로 적은 주소를 열어 봐요
import { start, say } from '/lab/see.mjs';
const { c, end } = await start(), p = await c.newPage();
await p.goto(process.argv[2]); say('주소창', 10, p.url()); await end();
